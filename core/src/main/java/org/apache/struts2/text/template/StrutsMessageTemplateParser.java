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
import org.apache.struts2.text.template.TemplateNode.Invalid;
import org.apache.struts2.text.template.TokenizedMessage.NodeList;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Cuts the expressions out first and keeps them opaque to every later step, so the quoting and element
 * rules of {@link java.text.MessageFormat} and {@link java.text.ChoiceFormat} apply to the message's own
 * characters only. A message is read the same way on every JDK, by the rules of JDK 25. In a choice a
 * relation character is plain text inside a branch, and a {@code |} that does not end a branch is dropped;
 * JDK 17 and 21 reject the first, and read the second as an empty branch or reject the pattern. The spaces
 * in front of a format type are dropped, and a type that then consists of other blanks only, such as a tab,
 * is rejected, where JDK 17 and 21 read it as no type.
 *
 * @since 7.6.0
 */
public class StrutsMessageTemplateParser implements MessageTemplateParser {

    private static final String CHOICE_TYPE = "choice";
    private static final char QUOTE = '\'';
    private static final char LESS_THAN_OR_EQUAL = '\u2264';
    private static final String INFINITY = "\u221E";
    private static final int ARGUMENT_INDEX_LIMIT = 10_000;

    private final char[] openChars;

    public StrutsMessageTemplateParser(char... openChars) {
        this.openChars = openChars.clone();
    }

    @Override
    public MessageTemplate parse(String text) {
        TokenizedMessage message = new TokenizedMessage(text, openChars);
        return new MessageTemplate(new Run(message).patternNodes(message.tokens()));
    }

    private static boolean isDoubledQuote(TokenBuffer tokens, int position) {
        return tokens.isChar(position, QUOTE) && tokens.isChar(position + 1, QUOTE);
    }

    private static final class Run {

        private final TokenizedMessage message;

        Run(TokenizedMessage message) {
            this.message = message;
        }

        List<TemplateNode> patternNodes(TokenBuffer tokens) {
            NodeList nodes = message.newNodeList();
            boolean inQuote = false;
            int position = 0;
            while (position < tokens.size()) {
                int token = tokens.get(position);
                if (isDoubledQuote(tokens, position)) {
                    nodes.append(QUOTE);
                    position += 2;
                } else if (token == '{' && !inQuote) {
                    position = afterElement(tokens, position + 1, nodes);
                } else {
                    if (token == QUOTE) {
                        inQuote = !inQuote;
                    } else {
                        nodes.append(token);
                    }
                    position++;
                }
            }
            return nodes.build();
        }

        private int afterElement(TokenBuffer tokens, int from, NodeList nodes) {
            TokenBuffer[] segments = {new TokenBuffer(), new TokenBuffer(), new TokenBuffer()};
            int segment = 0;
            int depth = 0;
            boolean inQuote = false;
            for (int position = from; position < tokens.size(); position++) {
                int token = tokens.get(position);
                if (inQuote) {
                    segments[segment].append(token);
                    inQuote = token != QUOTE;
                } else if (token == ',' && segment < 2) {
                    segment++;
                } else if (token == '}' && depth == 0) {
                    nodes.add(elementNode(segments[0], segments[1], segments[2]));
                    return position + 1;
                } else if (!isLeadingTypeSpace(token, segment, segments[1])) {
                    if (token == '{') {
                        depth++;
                    } else if (token == '}') {
                        depth--;
                    } else if (token == QUOTE) {
                        inQuote = true;
                    }
                    segments[segment].append(token);
                }
            }
            throw new MessageTemplateException("Unmatched braces in the pattern");
        }

        private static boolean isLeadingTypeSpace(int token, int segment, TokenBuffer typeTokens) {
            return token == ' ' && segment == 1 && typeTokens.size() == 0;
        }

        /**
         * Folds the letter case of a format type as {@link java.text.MessageFormat} does, through upper case.
         */
        private static String canonicalType(String typeText) {
            String upperCase = typeText.trim().toUpperCase(Locale.ROOT);
            boolean ascii = upperCase.chars().allMatch(letter -> letter < 0x80);
            return ascii ? upperCase.toLowerCase(Locale.ROOT) : upperCase;
        }

        private TemplateNode elementNode(TokenBuffer indexTokens, TokenBuffer typeTokens, TokenBuffer style) {
            int index = argumentIndex(indexTokens);
            if (typeTokens.hasExpression()) {
                throw new MessageTemplateException("The format type of argument " + index + " cannot be an expression");
            }
            String typeText = typeTokens.ownText();
            if (typeText.isEmpty()) {
                return new Argument(index, typeText, List.of());
            }
            String type = canonicalType(typeText);
            if (type.isEmpty()) {
                throw new MessageTemplateException("The format type of argument " + index + " is blank");
            }
            if (CHOICE_TYPE.equals(type)) {
                return new Choice(index, new ChoiceParsing(this).branches(style));
            }
            return new Argument(index, type, message.plainNodes(style));
        }

        private int argumentIndex(TokenBuffer indexTokens) {
            if (indexTokens.hasExpression()) {
                throw new MessageTemplateException("An argument number cannot be an expression");
            }
            String text = indexTokens.ownText();
            int index;
            try {
                index = Integer.parseInt(text);
            } catch (NumberFormatException e) {
                throw new MessageTemplateException("Can't parse argument number: " + text, e);
            }
            if (index < 0 || index >= ARGUMENT_INDEX_LIMIT) {
                throw new MessageTemplateException("Argument number out of range: " + text);
            }
            return index;
        }

        MessageTemplate branchText(TokenBuffer textTokens) {
            if (!textTokens.contains('{')) {
                return new MessageTemplate(message.plainNodes(textTokens));
            }
            try {
                return new MessageTemplate(patternNodes(textTokens));
            } catch (MessageTemplateException e) {
                return new MessageTemplate(List.of(new Invalid(e.getMessage())));
            }
        }
    }

    private static final class ChoiceParsing {

        private final Run run;
        private final List<Branch> branches = new ArrayList<>();
        private final TokenBuffer limitTokens = new TokenBuffer();
        private final TokenBuffer textTokens = new TokenBuffer();
        private TokenBuffer current = limitTokens;
        private double limit;
        private double previousLimit = Double.NaN;

        ChoiceParsing(Run run) {
            this.run = run;
        }

        List<Branch> branches(TokenBuffer style) {
            boolean inQuote = false;
            int position = 0;
            while (position < style.size()) {
                int token = style.get(position);
                if (isDoubledQuote(style, position)) {
                    current.append(QUOTE);
                    position++;
                } else if (token == QUOTE) {
                    inQuote = !inQuote;
                } else if (inQuote || TokenBuffer.isExpression(token)) {
                    current.append(token);
                } else {
                    readUnquoted(token);
                }
                position++;
            }
            if (current == textTokens) {
                endBranch();
            } else if (limitTokens.hasExpression()) {
                throw new MessageTemplateException("The limits and branches of a choice cannot come from an expression");
            }
            return branches;
        }

        private void readUnquoted(int token) {
            boolean readingLimit = current == limitTokens;
            if (token == '|') {
                if (!readingLimit) {
                    endBranch();
                }
            } else if (readingLimit && token == '<') {
                startText(nextAbove(parsedLimit()));
            } else if (readingLimit && (token == '#' || token == LESS_THAN_OR_EQUAL)) {
                startText(parsedLimit());
            } else {
                current.append(token);
            }
        }

        private void startText(double branchLimit) {
            if (branchLimit <= previousLimit) {
                throw new MessageTemplateException("Choice limits must be in ascending order");
            }
            limit = branchLimit;
            limitTokens.clear();
            current = textTokens;
        }

        private void endBranch() {
            branches.add(new Branch(limit, run.branchText(textTokens)));
            previousLimit = limit;
            textTokens.clear();
            current = limitTokens;
        }

        private double parsedLimit() {
            if (limitTokens.hasExpression()) {
                throw new MessageTemplateException("A choice limit cannot be an expression");
            }
            String text = limitTokens.ownText();
            if (INFINITY.equals(text)) {
                return Double.POSITIVE_INFINITY;
            }
            if (("-" + INFINITY).equals(text)) {
                return Double.NEGATIVE_INFINITY;
            }
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException e) {
                throw new MessageTemplateException("Can't parse choice limit: " + text, e);
            }
        }

        private double nextAbove(double branchLimit) {
            return Double.isInfinite(branchLimit) ? branchLimit : Math.nextUp(branchLimit);
        }
    }
}
