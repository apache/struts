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
package org.apache.struts2.util;

import org.apache.struts2.inject.Inject;
import org.apache.struts2.text.template.MessageTemplateParserFactory;
import org.apache.struts2.text.template.TemplateNode;
import org.apache.struts2.text.template.TemplateNode.Expression;
import org.apache.struts2.text.template.TemplateNode.Literal;

import java.util.List;
import java.util.Optional;

/**
 * OGNL implementation of {@link TextParser}. The text is cut at its expressions once; each expression is
 * evaluated once and its value is never read again, so a value cannot bring in a further expression.
 */
public class OgnlTextParser implements TextParser {

    private MessageTemplateParserFactory messageTemplateParserFactory;

    /**
     * @since 7.6.0
     */
    @Inject
    public void setMessageTemplateParserFactory(MessageTemplateParserFactory messageTemplateParserFactory) {
        this.messageTemplateParserFactory = messageTemplateParserFactory;
    }

    /**
     * @param maxLoopCount below one, nothing is evaluated; any other value has no effect, because a value
     *                     is never evaluated a second time
     * @return the value of the expression when the text is one expression and nothing else, otherwise the
     * text with every expression replaced by its value
     */
    @Override
    public Object evaluate(char[] openChars, String expression, TextParseUtil.ParsedValueEvaluator evaluator, int maxLoopCount) {
        if (maxLoopCount < 1) {
            return expression == null ? "" : expression;
        }
        List<TemplateNode> nodes = messageTemplateParserFactory.expressionParser(openChars).parse(expression).nodes();
        Optional<Expression> wholeText = singleExpression(nodes);
        if (wholeText.isPresent()) {
            Object value = evaluator.evaluate(wholeText.get().expression());
            return value == null ? "" : value;
        }
        return joined(nodes, evaluator);
    }

    private static Optional<Expression> singleExpression(List<TemplateNode> nodes) {
        if (nodes.size() == 1 && nodes.get(0) instanceof Expression only) {
            return Optional.of(only);
        }
        return Optional.empty();
    }

    private static String joined(List<TemplateNode> nodes, TextParseUtil.ParsedValueEvaluator evaluator) {
        StringBuilder text = new StringBuilder();
        for (TemplateNode node : nodes) {
            if (node instanceof Literal literal) {
                text.append(literal.text());
            } else if (node instanceof Expression part) {
                Object value = evaluator.evaluate(part.expression());
                if (value != null) {
                    text.append(value);
                }
            } else {
                throw new IllegalStateException("An expression parser returned a part that is neither text nor an expression: " + node);
            }
        }
        return text.toString();
    }
}
