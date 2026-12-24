/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.struts2.text.template;

import org.apache.struts2.text.template.TemplateNode.Argument;
import org.apache.struts2.text.template.TemplateNode.Branch;
import org.apache.struts2.text.template.TemplateNode.Choice;
import org.apache.struts2.text.template.TemplateNode.Expression;
import org.apache.struts2.text.template.TemplateNode.Invalid;
import org.apache.struts2.text.template.TemplateNode.Literal;
import org.apache.struts2.util.BigDecimalBounds;

import java.text.DateFormat;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Format;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Formats arguments as {@link java.text.MessageFormat} does, with the {@link BigDecimalBounds} integer-digit
 * bound applied to every argument.
 *
 * @since 7.6.0
 */
public class StrutsMessageTemplateRenderer implements MessageTemplateRenderer {

    private static final String NUMBER_TYPE = "number";
    private static final String DATE_TYPE = "date";
    private static final String TIME_TYPE = "time";
    private static final Set<String> KNOWN_TYPES = Set.of(NUMBER_TYPE, DATE_TYPE, TIME_TYPE);
    private static final Map<String, Integer> DATE_TIME_STYLES = Map.of(
            "", DateFormat.DEFAULT,
            "short", DateFormat.SHORT,
            "medium", DateFormat.MEDIUM,
            "long", DateFormat.LONG,
            "full", DateFormat.FULL);

    @Override
    public PreparedMessage prepare(MessageTemplate template, Locale locale) {
        Map<Argument, Format> formats = new HashMap<>();
        for (TemplateNode node : template.nodes()) {
            if (node instanceof Argument argument) {
                prepareFormat(argument, locale, formats);
            } else if (node instanceof Choice choice) {
                prepareBranchFormats(choice, locale, formats);
            }
        }
        return new Prepared(template, locale, formats);
    }

    private static void prepareBranchFormats(Choice choice, Locale locale, Map<Argument, Format> formats) {
        for (Branch branch : choice.branches()) {
            for (TemplateNode node : branch.text().nodes()) {
                if (node instanceof Argument argument) {
                    try {
                        prepareFormat(argument, locale, formats);
                    } catch (MessageTemplateException e) {
                        // as with MessageFormat, a branch fails only when it is the one to render
                    }
                } else if (node instanceof Choice nested) {
                    prepareBranchFormats(nested, locale, formats);
                }
            }
        }
    }

    private static void prepareFormat(Argument argument, Locale locale, Map<Argument, Format> formats) {
        if (argument.type().isEmpty()) {
            return;
        }
        if (hasOwnStyle(argument)) {
            formats.computeIfAbsent(argument, typed -> newFormat(typed, ownText(typed.style()), locale));
        } else if (!KNOWN_TYPES.contains(argument.type())) {
            throw unknownType(argument);
        }
    }

    private static boolean hasOwnStyle(Argument argument) {
        return argument.style().stream().allMatch(Literal.class::isInstance);
    }

    private static String ownText(List<TemplateNode> style) {
        StringBuilder text = new StringBuilder();
        for (TemplateNode node : style) {
            text.append(((Literal) node).text());
        }
        return text.toString();
    }

    private static Format newFormat(Argument argument, String style, Locale locale) {
        return switch (argument.type()) {
            case NUMBER_TYPE -> numberFormat(style, locale);
            case DATE_TYPE -> dateFormat(style, locale);
            case TIME_TYPE -> timeFormat(style, locale);
            default -> throw unknownType(argument);
        };
    }

    private static MessageTemplateException unknownType(Argument argument) {
        return new MessageTemplateException("Unknown format type: " + argument.type());
    }

    private static Format numberFormat(String style, Locale locale) {
        return switch (keyword(style)) {
            case "" -> NumberFormat.getInstance(locale);
            case "currency" -> NumberFormat.getCurrencyInstance(locale);
            case "percent" -> NumberFormat.getPercentInstance(locale);
            case "integer" -> NumberFormat.getIntegerInstance(locale);
            default -> decimalFormat(style, locale);
        };
    }

    private static Format decimalFormat(String style, Locale locale) {
        try {
            return new DecimalFormat(style, DecimalFormatSymbols.getInstance(locale));
        } catch (IllegalArgumentException e) {
            throw new MessageTemplateException("Not a number style: " + style, e);
        }
    }

    private static Format dateFormat(String style, Locale locale) {
        return namedOrPatternFormat(style, locale, DateFormat::getDateInstance);
    }

    private static Format timeFormat(String style, Locale locale) {
        return namedOrPatternFormat(style, locale, DateFormat::getTimeInstance);
    }

    private static Format namedOrPatternFormat(String style, Locale locale, BiFunction<Integer, Locale, Format> named) {
        Integer namedStyle = DATE_TIME_STYLES.get(keyword(style));
        return namedStyle != null ? named.apply(namedStyle, locale) : simpleDateFormat(style, locale);
    }

    private static Format simpleDateFormat(String style, Locale locale) {
        try {
            return new SimpleDateFormat(style, locale);
        } catch (IllegalArgumentException e) {
            throw new MessageTemplateException("Not a date or time style: " + style, e);
        }
    }

    private static String keyword(String style) {
        return style.trim().toLowerCase(Locale.ROOT);
    }

    private static final class Prepared implements PreparedMessage {

        private final MessageTemplate template;
        private final Locale locale;
        private final Map<Argument, Format> formats;

        Prepared(MessageTemplate template, Locale locale, Map<Argument, Format> formats) {
            this.template = template;
            this.locale = locale;
            this.formats = Map.copyOf(formats);
        }

        @Override
        public String render(Object[] arguments, ExpressionEvaluator evaluator) {
            StringBuilder output = new StringBuilder();
            new Rendering(arguments, evaluator).append(template.nodes(), output);
            return output.toString();
        }

        private final class Rendering {

            private final Object[] arguments;
            private final ExpressionEvaluator evaluator;

            Rendering(Object[] arguments, ExpressionEvaluator evaluator) {
                this.arguments = arguments;
                this.evaluator = evaluator;
            }

            void append(List<TemplateNode> nodes, StringBuilder output) {
                for (TemplateNode node : nodes) {
                    if (node instanceof Literal literal) {
                        output.append(literal.text());
                    } else if (node instanceof Expression expression) {
                        Object value = evaluator.evaluate(expression);
                        if (value != null) {
                            output.append(value);
                        }
                    } else if (node instanceof Argument argument) {
                        append(argument, output);
                    } else if (node instanceof Choice choice) {
                        append(choice, output);
                    } else if (node instanceof Invalid invalid) {
                        throw new MessageTemplateException(invalid.reason());
                    }
                }
            }

            private void append(Argument argument, StringBuilder output) {
                Format format = format(argument);
                if (isMissing(argument.index())) {
                    appendPlaceholder(argument.index(), output);
                    return;
                }
                Object value = arguments[argument.index()];
                if (value == null || BigDecimalBounds.exceedsMaxIntegerDigits(value)) {
                    output.append(value);
                } else if (format != null) {
                    output.append(formatted(format, value));
                } else if (value instanceof Number) {
                    output.append(NumberFormat.getInstance(locale).format(value));
                } else if (value instanceof Date) {
                    output.append(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale).format(value));
                } else {
                    output.append(value);
                }
            }

            private Format format(Argument argument) {
                if (argument.type().isEmpty()) {
                    return null;
                }
                Format prepared = formats.get(argument);
                if (prepared != null) {
                    return (Format) prepared.clone();
                }
                StringBuilder style = new StringBuilder();
                append(argument.style(), style);
                return newFormat(argument, style.toString(), locale);
            }

            private String formatted(Format format, Object value) {
                try {
                    return format.format(value);
                } catch (IllegalArgumentException e) {
                    throw new MessageTemplateException("Cannot format an argument as the message asks: " + e.getMessage(), e);
                }
            }

            private void append(Choice choice, StringBuilder output) {
                if (isMissing(choice.index())) {
                    appendPlaceholder(choice.index(), output);
                    return;
                }
                Object value = arguments[choice.index()];
                if (value == null) {
                    output.append(value);
                    return;
                }
                if (!(value instanceof Number number)) {
                    throw new MessageTemplateException("A choice needs a number, argument " + choice.index() + " is not one");
                }
                List<Branch> branches = choice.branches();
                if (branches.isEmpty()) {
                    throw new MessageTemplateException("A choice without branches");
                }
                int selected = 0;
                while (selected < branches.size() && number.doubleValue() >= branches.get(selected).limit()) {
                    selected++;
                }
                append(branches.get(Math.max(selected - 1, 0)).text().nodes(), output);
            }

            private void appendPlaceholder(int index, StringBuilder output) {
                output.append('{').append(index).append('}');
            }

            private boolean isMissing(int index) {
                return arguments == null || index >= arguments.length;
            }
        }
    }
}
