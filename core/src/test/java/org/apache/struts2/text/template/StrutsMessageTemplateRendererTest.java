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

import org.apache.struts2.util.BigDecimalBounds;
import org.junit.Test;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class StrutsMessageTemplateRendererTest {

    private final MessageTemplateParser parser = new StrutsMessageTemplateParserFactory().messageParser('$', '%');
    private final MessageTemplateRenderer renderer = new StrutsMessageTemplateRenderer();
    private final Map<String, Object> values = new HashMap<>();
    private final List<String> evaluated = new ArrayList<>();

    @Test
    public void evaluatesEachExpressionOnce() {
        values.put("name", "${other}");
        values.put("other", "never shown");

        assertThat(render("${name} and %{name}")).isEqualTo("${other} and ${other}");
        assertThat(evaluated).containsExactly("name", "name");
    }

    @Test
    public void showsNothingForAnExpressionWithoutValue() {
        assertThat(render("a${missing}b")).isEqualTo("ab");
    }

    @Test
    public void doesNotReadAnArgumentAsMessageSyntax() {
        assertThat(render("{0} and {1}", "{1}", "${name}")).isEqualTo("{1} and ${name}");
        assertThat(evaluated).isEmpty();
    }

    @Test
    public void evaluatesOnlyTheExpressionsOfTheSelectedBranch() {
        values.put("one", "single");
        values.put("many", "several");

        assertThat(render("{0,choice,1#${one}|1<${many}}", 5)).isEqualTo("several");
        assertThat(evaluated).containsExactly("many");
    }

    @Test
    public void showsABigDecimalOverTheBoundAsItsOwnText() {
        BigDecimal overTheBound = new BigDecimal("1E" + (BigDecimalBounds.MAX_INTEGER_DIGITS + 10));

        assertThat(render("{0}", overTheBound)).isEqualTo(overTheBound.toString());
        assertThat(render("{0,number,#,##0.00}", overTheBound)).isEqualTo(overTheBound.toString());
        assertThat(render("{0,choice,0#{0,number,integer}}", overTheBound)).isEqualTo(overTheBound.toString());
    }

    @Test
    public void formatsABigDecimalWithinTheBound() {
        assertThat(render("{0,number,#,##0.00}", new BigDecimal("1234.5"))).isEqualTo("1,234.50");
    }

    @Test
    public void rejectsWhatCannotBeFormatted() {
        assertThatThrownBy(() -> render("{0,number}", "text")).isInstanceOf(MessageTemplateException.class);
        assertThatThrownBy(() -> render("{0,choice,0#a}", "text")).isInstanceOf(MessageTemplateException.class);
        assertThatThrownBy(() -> render("{0,list}", 1)).isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void rejectsAStyleFromAValueThatIsNotAStyle() {
        values.put("style", "#.#.#");

        assertThatThrownBy(() -> render("{0,number,${style}}", 1)).isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void showsAValueWithPatternSyntaxAsTyped() {
        for (String typed : List.of("{", "{x}", "{0}", "{0,number,#}", "}", "O'Brien", "'", "a|b#c", "${name}", "%{name}")) {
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

    @Test
    public void readsAChoiceTheSameOnEveryJdk() {
        assertThat(render("{0,choice,0#none|1#one|1<{0,number,#.0} many}", 3)).isEqualTo("3.0 many");
        assertThat(render("{0,choice,0#a#b<c}", 3)).isEqualTo("a#b<c");
        assertThat(render("{0,choice,0#a||5#b}", 3)).isEqualTo("a");
        assertThat(render("{0,choice,|0#a|5#b}", 3)).isEqualTo("a");
        assertThatThrownBy(() -> render("{0,choice,0#a|x|5#b}", 3)).isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void failsOnAnUnparsableChoiceBranchOnlyWhenItIsSelected() {
        assertThat(render("{0,choice,0#fine|1#{bad}}", 0)).isEqualTo("fine");
        assertThat(render("{0,choice,0#fine|1#{0,list}}", 0)).isEqualTo("fine");
        assertThatThrownBy(() -> render("{0,choice,0#fine|1#{bad}}", 1)).isInstanceOf(MessageTemplateException.class);
        assertThatThrownBy(() -> render("{0,choice,0#fine|1#{0,list}}", 1)).isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void rejectsAnUnknownTypeOrStyleWhenPreparing() {
        assertThatThrownBy(() -> renderer.prepare(parser.parse("{0,list}"), Locale.US))
                .isInstanceOf(MessageTemplateException.class);
        assertThatThrownBy(() -> renderer.prepare(parser.parse("{0,number,#.#.#}"), Locale.US))
                .isInstanceOf(MessageTemplateException.class);
        assertThatThrownBy(() -> renderer.prepare(parser.parse("{0,list,${style}}"), Locale.US))
                .isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void rendersOnePreparedMessageFromSeveralThreads() throws Exception {
        PreparedMessage prepared = renderer.prepare(parser.parse("{0,number,#,##0.00} on {1,date,yyyy-MM-dd}"), Locale.US);
        ExecutorService threads = Executors.newFixedThreadPool(8);
        try {
            List<Future<String>> results = new ArrayList<>();
            for (int i = 0; i < 2_000; i++) {
                double amount = 1000 + i;
                results.add(threads.submit(() -> prepared.render(new Object[]{amount, new Date(0)}, expression -> null)));
            }
            String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(0));
            for (int i = 0; i < results.size(); i++) {
                assertThat(results.get(i).get()).isEqualTo(String.format(Locale.US, "%,.2f on %s", 1000d + i, date));
            }
        } finally {
            threads.shutdownNow();
        }
    }

    private String render(String message, Object... arguments) {
        return renderer.prepare(parser.parse(message), Locale.US).render(arguments, expression -> {
            evaluated.add(expression.expression());
            return values.get(expression.expression());
        });
    }
}
