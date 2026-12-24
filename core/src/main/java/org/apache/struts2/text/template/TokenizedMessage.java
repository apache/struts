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

import org.apache.struts2.text.template.TemplateNode.Expression;
import org.apache.struts2.text.template.TemplateNode.Literal;

import java.util.ArrayList;
import java.util.List;

/**
 * One message with its expressions cut out: the tokens, and the expressions the tokens refer to.
 */
final class TokenizedMessage {

    private final char[] openChars;
    private final List<Expression> expressions = new ArrayList<>();
    private final TokenBuffer tokens = new TokenBuffer();

    TokenizedMessage(String text, char[] openChars) {
        this.openChars = openChars;
        int position = 0;
        while (position < text.length()) {
            char current = text.charAt(position);
            int end = isExpressionStart(text, position) ? closingBrace(text, position + 2) : -1;
            if (end == -1) {
                tokens.append(current);
                position++;
            } else {
                tokens.append(TokenBuffer.expressionToken(expressions.size()));
                expressions.add(new Expression(current, text.substring(position + 2, end)));
                position = end + 1;
            }
        }
    }

    TokenBuffer tokens() {
        return tokens;
    }

    List<TemplateNode> plainNodes(TokenBuffer buffer) {
        NodeList nodes = new NodeList();
        for (int position = 0; position < buffer.size(); position++) {
            nodes.append(buffer.get(position));
        }
        return nodes.build();
    }

    NodeList newNodeList() {
        return new NodeList();
    }

    private boolean isExpressionStart(String text, int position) {
        if (position + 1 >= text.length() || text.charAt(position + 1) != '{') {
            return false;
        }
        for (char open : openChars) {
            if (open == text.charAt(position)) {
                return true;
            }
        }
        return false;
    }

    private int closingBrace(String text, int from) {
        int depth = 1;
        for (int position = from; position < text.length(); position++) {
            char current = text.charAt(position);
            if (current == '{') {
                depth++;
            } else if (current == '}' && --depth == 0) {
                return position;
            }
        }
        return -1;
    }

    final class NodeList {

        private final List<TemplateNode> nodes = new ArrayList<>();
        private final StringBuilder literal = new StringBuilder();

        void append(int token) {
            if (TokenBuffer.isExpression(token)) {
                add(expressions.get(TokenBuffer.expressionIndex(token)));
            } else {
                literal.append((char) token);
            }
        }

        void add(TemplateNode node) {
            flushLiteral();
            nodes.add(node);
        }

        List<TemplateNode> build() {
            flushLiteral();
            return nodes;
        }

        private void flushLiteral() {
            if (!literal.isEmpty()) {
                nodes.add(new Literal(literal.toString()));
                literal.setLength(0);
            }
        }
    }
}
