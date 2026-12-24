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
import org.apache.struts2.text.template.TokenizedMessage.NodeList;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Cuts the expressions out first and keeps them opaque to every later step, so the quoting and element
 * rules of {@link java.text.MessageFormat} and {@link java.text.ChoiceFormat} apply to the message's own
 * characters only.
 *
 * @since 7.6.0
 */
public class StrutsMessageTemplateParser implements MessageTemplateParser {

    private static final String CHOICE_TYPE = "choice";
    private static final char QUOTE = '\'';
    private static final char LESS_THAN_OR_EQUAL = '\u2264';
    private static final String INFINITY = "\u221E";

    private final char[] openChars;

    public StrutsMessageTemplateParser(char... openChars) {
        this.openChars = openChars.clone();
    }

    @Override
    public MessageTemplate parse(String text) {
        TokenizedMessage message = new TokenizedMessage(text, openChars);
        return new MessageTemplate(new Run(message).patternNodes(message.tokens()));
    }

    private static final class Run {

        private final TokenizedMessage message;

        Run(TokenizedMessage message) {
            this.message = message;
        }

        List<TemplateNode> patternNodes(TokenBuffer tokens) {
            NodeList nodes = message.newNodeList();
            boolean inQuote = false;
            for (int position = 0; position < tokens.size(); position++) {
                int token = tokens.get(position);
                if (token == QUOTE) {
                    if (tokens.isChar(position + 1, QUOTE)) {
                        nodes.append(QUOTE);
                        position++;
                    } else {
                        inQuote = !inQuote;
                    }
                } else if (token == '{' && !inQuote) {
                    position = element(tokens, position + 1, nodes);
                } else {
                    nodes.append(token);
                }
            }
            return nodes.build();
        }

        private int element(TokenBuffer tokens, int from, NodeList nodes) {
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
                    return position;
                } else {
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

        private TemplateNode elementNode(TokenBuffer indexTokens, TokenBuffer typeTokens, TokenBuffer style) {
            int index = argumentIndex(indexTokens);
            if (typeTokens.hasExpression()) {
                throw new MessageTemplateException("The format type of argument " + index + " cannot be an expression");
            }
            String type = typeTokens.ownText().trim().toLowerCase(Locale.ROOT);
            if (type.isEmpty()) {
                return new Argument(index, type, List.of());
            }
            if (CHOICE_TYPE.equals(type)) {
                return new Choice(index, branches(style));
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
            if (index < 0) {
                throw new MessageTemplateException("Negative argument number: " + text);
            }
            return index;
        }

        private List<Branch> branches(TokenBuffer style) {
            List<Branch> branches = new ArrayList<>();
            TokenBuffer limitTokens = new TokenBuffer();
            TokenBuffer textTokens = new TokenBuffer();
            TokenBuffer current = limitTokens;
            boolean inQuote = false;
            double limit = 0;
            double previousLimit = Double.NaN;
            for (int position = 0; position < style.size(); position++) {
                int token = style.get(position);
                if (token == QUOTE) {
                    if (style.isChar(position + 1, QUOTE)) {
                        current.append(QUOTE);
                        position++;
                    } else {
                        inQuote = !inQuote;
                    }
                } else if (inQuote || TokenBuffer.isExpression(token)) {
                    current.append(token);
                } else if (token == '<' || token == '#' || token == LESS_THAN_OR_EQUAL) {
                    limit = limit(limitTokens, token == '<');
                    if (limit <= previousLimit) {
                        throw new MessageTemplateException("Choice limits must be in ascending order");
                    }
                    limitTokens.clear();
                    current = textTokens;
                } else if (token == '|') {
                    branches.add(new Branch(limit, branchText(textTokens)));
                    previousLimit = limit;
                    textTokens.clear();
                    current = limitTokens;
                } else {
                    current.append(token);
                }
            }
            if (current == textTokens) {
                branches.add(new Branch(limit, branchText(textTokens)));
            }
            return branches;
        }

        private double limit(TokenBuffer limitTokens, boolean exclusive) {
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
                double limit = Double.parseDouble(text);
                return exclusive ? Math.nextUp(limit) : limit;
            } catch (NumberFormatException e) {
                throw new MessageTemplateException("Can't parse choice limit: " + text, e);
            }
        }

        private MessageTemplate branchText(TokenBuffer textTokens) {
            TokenBuffer tokens = textTokens.copy();
            return new MessageTemplate(tokens.contains('{') ? patternNodes(tokens) : message.plainNodes(tokens));
        }
    }
}
