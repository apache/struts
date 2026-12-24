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
import org.apache.struts2.text.template.TemplateNode.Literal;
import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class StrutsMessageTemplateParserTest {

    private final MessageTemplateParserFactory factory = new StrutsMessageTemplateParserFactory();
    private final Map<String, Object> values = new HashMap<>();

    @Test
    public void cutsTheMessageAtItsExpressions() {
        assertThat(parse("Wrong value ${currentValue} for %{fieldName}.").nodes()).containsExactly(
                new Literal("Wrong value "),
                new Expression('$', "currentValue"),
                new Literal(" for "),
                new Expression('%', "fieldName"),
                new Literal("."));
    }

    @Test
    public void keepsArgumentsAndExpressionsApart() {
        assertThat(parse("${currentValue} does not match {0}").nodes()).containsExactly(
                new Expression('$', "currentValue"),
                new Literal(" does not match "),
                new Argument(0, "", List.of()));
    }

    @Test
    public void readsAnExpressionWithNestedBracesAsOne() {
        assertThat(parse("${ {1, 2}.size() } and ${${inner}}").nodes()).containsExactly(
                new Expression('$', " {1, 2}.size() "),
                new Literal(" and "),
                new Expression('$', "${inner}"));
    }

    @Test
    public void leavesApostrophesInsideAnExpressionToTheExpression() {
        assertThat(parse("${getText('other')} {0}").nodes()).containsExactly(
                new Expression('$', "getText('other')"),
                new Literal(" "),
                new Argument(0, "", List.of()));
    }

    @Test
    public void readsOnlyTheConfiguredOpenChars() {
        assertThat(factory.expressionParser('%').parse("${a} %{b}").nodes()).containsExactly(
                new Literal("${a} "),
                new Expression('%', "b"));
    }

    @Test
    public void readsNoFormatSyntaxWhenOnlyExpressionsAreAsked() {
        assertThat(factory.expressionParser('$', '%').parse("it's {0} and { ${a}").nodes()).containsExactly(
                new Literal("it's {0} and { "),
                new Expression('$', "a"));
    }

    @Test
    public void keepsAnExpressionInsideANumberStyle() {
        assertThat(parse("{0,number,${style}}").nodes()).containsExactly(
                new Argument(0, "number", List.of(new Expression('$', "style"))));
    }

    @Test
    public void parsesAChoiceBranchIntoItsOwnTemplate() {
        MessageTemplate one = new MessageTemplate(List.of(new Literal("one "), new Expression('$', "name")));
        MessageTemplate many = new MessageTemplate(List.of(new Argument(0, "", List.of()), new Literal(" of "),
                new Expression('$', "name")));

        assertThat(parse("{0,choice,1#one ${name}|1<{0} of ${name}}").nodes()).containsExactly(
                new Choice(0, List.of(new Branch(1, one), new Branch(Math.nextUp(1d), many))));
    }

    @Test
    public void treatsAnUnclosedExpressionAsOwnText() {
        assertThat(factory.expressionParser('$', '%').parse("${open").nodes()).containsExactly(new Literal("${open"));
        assertThatThrownBy(() -> parse("${open")).isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void rejectsAnExpressionWhereTheStructureIsDecided() {
        assertThatThrownBy(() -> parse("{${index}}")).isInstanceOf(MessageTemplateException.class);
        assertThatThrownBy(() -> parse("{0,${type}}")).isInstanceOf(MessageTemplateException.class);
        assertThatThrownBy(() -> parse("{0,choice,${limit}#a}")).isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void showsAValueWithPatternSyntaxAsTyped() {
        for (String typed : List.of("{", "{x}", "{0}", "{0,number,#}", "}", "O'Brien", "'", "a|b#c", "${1+1}", "%{1+1}")) {
            values.put("currentValue", typed);

            assertThat(render("Wrong value ${currentValue}", "argument")).isEqualTo("Wrong value " + typed);
            assertThat(render("Wrong value '${currentValue}'", "argument")).isEqualTo("Wrong value " + typed);
            assertThat(render("{0,choice,0#none|1#Wrong value ${currentValue}}", 1)).isEqualTo("Wrong value " + typed);
            assertThat(render("{0,choice,0#none|1#{0} wrong: ${currentValue}}", 1)).isEqualTo("1 wrong: " + typed);
        }
    }

    @Test
    public void doesNotRepeatAnArgumentForAValue() {
        values.put("currentValue", "{0}".repeat(16_000));

        assertThat(render("${currentValue} does not match {0}", "x".repeat(1_000))).hasSize(48_000 + 16 + 1_000);
    }

    @Test
    public void evaluatesTheExpressionAfterAnEmptyValue() {
        values.put("empty", "");
        values.put("next", "shown");

        assertThat(render("${empty}${next}")).isEqualTo("shown");
        assertThat(render("%{next} ${empty}")).isEqualTo("shown ");
        assertThat(render("%{next}-${next}")).isEqualTo("shown-shown");
    }

    @Test
    public void letsAValueChooseANumberStyle() {
        values.put("style", "#,##0.00");

        assertThat(render("{0,number,${style}}", 1234.5)).isEqualTo("1,234.50");
    }

    private MessageTemplate parse(String message) {
        return factory.messageParser('$', '%').parse(message);
    }

    private String render(String message, Object... arguments) {
        return new StrutsMessageTemplateRenderer().prepare(parse(message), Locale.US)
                .render(arguments, expression -> values.get(expression.expression()));
    }
}
