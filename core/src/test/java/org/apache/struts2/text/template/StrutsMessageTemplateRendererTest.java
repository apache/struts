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
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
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
import static org.junit.Assume.assumeTrue;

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
        assertThatThrownBy(() -> render("{0,iso_local_time}", LocalDate.of(2026, 12, 24)))
                .isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void formatsJavaTimeValuesOnEveryJdk() {
        ZonedDateTime moment = ZonedDateTime.of(2026, 12, 24, 10, 15, 30, 0, ZoneId.of("Europe/Warsaw"));

        assertThat(render("{0,iso_local_date}", moment)).isEqualTo("2026-12-24");
        assertThat(render("{0,ISO_OFFSET_DATE_TIME}", moment)).isEqualTo("2026-12-24T10:15:30+01:00");
        assertThat(render("{0,basic_iso_date,any style}", moment.toLocalDate())).isEqualTo("20261224");
        assertThat(render("{0,dtf_date,yyyy/MM/dd}", moment)).isEqualTo("2026/12/24");
        assertThat(render("{0,dtf_time,HH.mm}", moment.toLocalTime())).isEqualTo("10.15");
        assertThat(render("{0,dtf_datetime,yyyy-MM-dd HH:mm}", moment)).isEqualTo("2026-12-24 10:15");
        assertThat(render("{0,dtf_date,short}", moment))
                .isEqualTo(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(Locale.US).format(moment));
    }

    @Test
    public void formatsCompactNumbersOnEveryJdk() {
        assertThat(render("{0,number,compact_short}", 12345)).isEqualTo("12K");
        assertThat(render("{0,number,compact_long}", 12345)).isEqualTo("12 thousand");
    }

    @Test
    public void formatsAListWhereTheJdkHasAListFormatter() {
        List<String> names = List.of("a", "b", "c");
        if (Runtime.version().feature() >= 22) {
            assertThat(render("{0,list}", names)).isEqualTo("a, b, and c");
            assertThat(render("{0,list,or}", names)).isEqualTo("a, b, or c");
        } else {
            assertThatThrownBy(() -> render("{0,list}", names))
                    .isInstanceOf(MessageTemplateException.class).hasMessageContaining("Java 22");
        }
        assertThatThrownBy(() -> render("{0,list,short}", names)).isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void rendersCompactNumbersOfOnePreparedMessageFromSeveralThreads() throws Exception {
        PreparedMessage prepared = renderer.prepare(parser.parse("{0,number,compact_short}"), Locale.US);
        NumberFormat expected = NumberFormat.getCompactNumberInstance(Locale.US, NumberFormat.Style.SHORT);
        ExecutorService threads = Executors.newFixedThreadPool(8);
        try {
            List<Future<String>> results = new ArrayList<>();
            for (int i = 0; i < 20_000; i++) {
                int amount = 1_000 + i * 37;
                results.add(threads.submit(() -> prepared.render(new Object[]{amount}, expression -> null)));
            }
            for (int i = 0; i < results.size(); i++) {
                assertThat(results.get(i).get()).isEqualTo(expected.format(1_000 + i * 37));
            }
        } finally {
            threads.shutdownNow();
        }
    }

    @Test(timeout = 5_000)
    public void showsABigDecimalOverTheFractionBoundAsItsOwnTextInACompactStyle() {
        BigDecimal tiny = new BigDecimal("1E-20000000");

        assertThat(render("{0,number,compact_short}", tiny)).isEqualTo(tiny.toString());
    }

    @Test
    public void showsAListElementOverTheBoundAsItsOwnText() {
        assumeTrue(Runtime.version().feature() >= 22);
        BigDecimal overTheBound = new BigDecimal("1E" + (BigDecimalBounds.MAX_INTEGER_DIGITS + 10));

        assertThat(render("{0,list}", List.of(overTheBound, "b"))).isEqualTo(overTheBound + " and b");
        assertThat(render("{0,list}", (Object) new Object[]{overTheBound, "b"})).isEqualTo(overTheBound + " and b");
    }

    @Test
    public void usesTheMessageLocaleForNamedStyles() {
        ZonedDateTime moment = ZonedDateTime.of(2026, 12, 24, 10, 15, 30, 0, ZoneId.of("Europe/Warsaw"));
        MessageTemplate template = parser.parse("{0,dtf_date,long} | {1,number,compact_long}");

        assertThat(renderer.prepare(template, Locale.FRANCE).render(new Object[]{moment, 12345}, expression -> null))
                .isEqualTo(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.FRANCE).format(moment)
                        + " | " + NumberFormat.getCompactNumberInstance(Locale.FRANCE, NumberFormat.Style.LONG).format(12345))
                .contains("d\u00e9cembre");
    }

    @Test
    public void usesTheMessageLocaleForAList() {
        assumeTrue(Runtime.version().feature() >= 22);
        MessageTemplate template = parser.parse("{0,list}");

        assertThat(renderer.prepare(template, Locale.GERMANY).render(new Object[]{List.of("a", "b", "c")}, expression -> null))
                .isEqualTo("a, b und c");
    }

    @Test
    public void leavesAJavaTimePatternOnTheDefaultLocaleAsMessageFormatDoes() {
        ZonedDateTime moment = ZonedDateTime.of(2026, 12, 24, 10, 15, 30, 0, ZoneId.of("Europe/Warsaw"));
        MessageTemplate template = parser.parse("{0,dtf_date,MMMM}");
        Locale defaultLocale = Locale.getDefault();
        try {
            Locale.setDefault(Locale.US);

            assertThat(renderer.prepare(template, Locale.FRANCE).render(new Object[]{moment}, expression -> null))
                    .isEqualTo("December");
        } finally {
            Locale.setDefault(defaultLocale);
        }
    }

    @Test
    public void tellsThePredefinedJavaTimeTypesApart() {
        LocalDateTime local = LocalDateTime.of(2026, 12, 24, 10, 15, 30);

        assertThat(render("{0,iso_date}", local.toLocalDate())).isEqualTo("2026-12-24");
        assertThatThrownBy(() -> render("{0,iso_offset_date}", local.toLocalDate()))
                .isInstanceOf(MessageTemplateException.class);
        assertThat(render("{0,iso_date_time}", local)).isEqualTo("2026-12-24T10:15:30");
        assertThatThrownBy(() -> render("{0,iso_zoned_date_time}", local)).isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void rejectsAJavaTimePatternTheJdkCannotBuild() {
        LocalTime time = LocalTime.of(10, 15);

        assertThatThrownBy(() -> render("{0,dtf_time,ppHmm}", time)).isInstanceOf(MessageTemplateException.class);
        assertThat(render("{1,choice,0#none|1#at {0,dtf_time,ppHmm}}", time, 0)).isEqualTo("none");
        values.put("style", "ppHmm");
        assertThatThrownBy(() -> render("{0,dtf_time,${style}}", time)).isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void foldsTheCaseOfTypesAndStylesAsMessageFormatDoes() {
        assertThat(render("{0,number,\u0131nteger}", 12.7)).isEqualTo("13");
        assertThat(render("{0,\u0131so_local_date}", LocalDate.of(2026, 12, 24))).isEqualTo("2026-12-24");
        assertThatThrownBy(() -> render("{0,iso_wee\u212A_date}", LocalDate.of(2026, 12, 24)))
                .isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void dropsTheSpacesBeforeAFormatTypeAndRejectsATypeOfOtherBlanks() {
        assertThat(render("{0, }", 3)).isEqualTo("3");
        assertThatThrownBy(() -> render("{0,\t}", 3)).isInstanceOf(MessageTemplateException.class);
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
        assertThatThrownBy(() -> renderer.prepare(parser.parse("{0,bogus}"), Locale.US))
                .isInstanceOf(MessageTemplateException.class);
        assertThatThrownBy(() -> renderer.prepare(parser.parse("{0,number,#.#.#}"), Locale.US))
                .isInstanceOf(MessageTemplateException.class);
        assertThatThrownBy(() -> renderer.prepare(parser.parse("{0,bogus,${style}}"), Locale.US))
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
