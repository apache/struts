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

import java.text.DateFormat;
import java.text.Format;
import java.text.NumberFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Formats arguments as {@link java.text.MessageFormat} of JDK 25 does, on every JDK, with the bounds of
 * {@link org.apache.struts2.util.BigDecimalBounds} applied: a {@link java.math.BigDecimal} over the
 * integer-digit bound is shown as its own text, also as an element of a list, and so is one over the
 * fraction-digit bound where a compact number style is asked for. The {@code list} format type needs Java 22
 * or later, as the JDK has no list formatter before. The formatters themselves are the running JDK's, so
 * where JDK versions format a value differently, as JDK 17 does when a compact number rounds up to the
 * next unit, the output differs with them.
 *
 * @since 7.6.0
 */
@SuppressWarnings("java:S2143") // deliberate: a java.util.Date argument is formatted as MessageFormat formats it
public class StrutsMessageTemplateRenderer implements MessageTemplateRenderer {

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
        if (argument.type().isEmpty() || formats.containsKey(argument)) {
            return;
        }
        ArgumentFormats.requireKnownType(argument.type());
        if (hasOwnStyle(argument)) {
            Format format = ArgumentFormats.create(argument.type(), ownText(argument.style()), locale);
            if (ArgumentFormats.isSafeToCopy(format)) {
                formats.put(argument, format);
            }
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
                if (value == null || ArgumentFormats.exceedsBounds(format, value)) {
                    output.append(value);
                } else if (format != null) {
                    output.append(formatted(format, ArgumentFormats.withBoundedElements(argument.type(), value)));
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
                return ArgumentFormats.create(argument.type(), style.toString(), locale);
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
