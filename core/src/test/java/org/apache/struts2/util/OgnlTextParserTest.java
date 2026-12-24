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

import org.apache.struts2.text.template.MessageTemplate;
import org.apache.struts2.text.template.MessageTemplateParser;
import org.apache.struts2.text.template.MessageTemplateParserFactory;
import org.apache.struts2.text.template.StrutsMessageTemplateParserFactory;
import org.apache.struts2.text.template.TemplateNode.Argument;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class OgnlTextParserTest {

    private static final char[] BOTH = {'$', '%'};

    private final OgnlTextParser parser = new OgnlTextParser();
    private final List<String> evaluated = new ArrayList<>();

    @Before
    public void setUp() {
        parser.setMessageTemplateParserFactory(new StrutsMessageTemplateParserFactory());
    }

    @Test
    public void evaluatesEachExpressionOnceFromLeftToRight() {
        Object result = parser.evaluate(BOTH, "%{a} and ${b} and %{a}", this::upperCase, TextParser.DEFAULT_LOOP_COUNT);

        assertThat(result).isEqualTo("A and B and A");
        assertThat(evaluated).containsExactly("a", "b", "a");
    }

    @Test
    public void doesNotEvaluateAValueThatLooksLikeAnExpression() {
        Object result = parser.evaluate(BOTH, "x${a}{b}", expression -> {
            evaluated.add(expression);
            return "$";
        }, 2);

        assertThat(result).isEqualTo("x${b}");
        assertThat(evaluated).containsExactly("a");
    }

    @Test
    public void returnsTheValueItselfForATextThatIsOneExpression() {
        List<Integer> value = List.of(1, 2);

        assertThat(parser.evaluate(BOTH, "${a}", expression -> value, TextParser.DEFAULT_LOOP_COUNT)).isSameAs(value);
        assertThat(parser.evaluate(BOTH, " ${a}", expression -> value, TextParser.DEFAULT_LOOP_COUNT)).isEqualTo(" [1, 2]");
        assertThat(parser.evaluate(BOTH, "${a}", expression -> null, TextParser.DEFAULT_LOOP_COUNT)).isEqualTo("");
    }

    @Test
    public void readsNoTextAsEmptyText() {
        assertThat(parser.evaluate(BOTH, null, this::upperCase, TextParser.DEFAULT_LOOP_COUNT)).isEqualTo("");
        assertThat(parser.evaluate(BOTH, null, this::upperCase, 0)).isEqualTo("");
    }

    @Test
    public void rejectsAPartThatIsNeitherTextNorAnExpression() {
        MessageTemplateParser withAnArgument = text -> new MessageTemplate(List.of(new Argument(0, "", List.of())));
        parser.setMessageTemplateParserFactory(new MessageTemplateParserFactory() {
            @Override
            public MessageTemplateParser expressionParser(char... openChars) {
                return withAnArgument;
            }

            @Override
            public MessageTemplateParser messageParser(char... openChars) {
                return withAnArgument;
            }
        });

        assertThatThrownBy(() -> parser.evaluate(BOTH, "any", this::upperCase, TextParser.DEFAULT_LOOP_COUNT))
                .isInstanceOf(IllegalStateException.class);
    }

    private Object upperCase(String expression) {
        evaluated.add(expression);
        return expression.toUpperCase();
    }
}
