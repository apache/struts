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
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.Assume.assumeTrue;

public class StrutsMessageTemplateRendererTest {

    private static final ZonedDateTime MOMENT =
            ZonedDateTime.of(2026, 12, 24, 10, 15, 30, 0, ZoneId.of("Europe/Warsaw"));
    private static final BigDecimal OVER_THE_BOUND = new BigDecimal("1E" + (BigDecimalBounds.MAX_INTEGER_DIGITS + 10));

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

        assertThat(render("{0}", OVER_THE_BOUND)).isEqualTo(OVER_THE_BOUND.toString());
        assertThat(render("{0,number,#,##0.00}", OVER_THE_BOUND)).isEqualTo(OVER_THE_BOUND.toString());
        assertThat(render("{0,choice,0#{0,number,integer}}", OVER_THE_BOUND)).isEqualTo(OVER_THE_BOUND.toString());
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
        LocalDate date = MOMENT.toLocalDate();
        assertThatThrownBy(() -> render("{0,iso_local_time}", date)).isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void formatsJavaTimeValuesOnEveryJdk() {

        assertThat(render("{0,iso_local_date}", MOMENT)).isEqualTo("2026-12-24");
        assertThat(render("{0,ISO_OFFSET_DATE_TIME}", MOMENT)).isEqualTo("2026-12-24T10:15:30+01:00");
        assertThat(render("{0,basic_iso_date,any style}", MOMENT.toLocalDate())).isEqualTo("20261224");
        assertThat(render("{0,dtf_date,yyyy/MM/dd}", MOMENT)).isEqualTo("2026/12/24");
        assertThat(render("{0,dtf_time,HH.mm}", MOMENT.toLocalTime())).isEqualTo("10.15");
        assertThat(render("{0,dtf_datetime,yyyy-MM-dd HH:mm}", MOMENT)).isEqualTo("2026-12-24 10:15");
        assertThat(render("{0,dtf_date,short}", MOMENT))
                .isEqualTo(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(Locale.US).format(MOMENT));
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

        assertRenderedFromSeveralThreads(prepared, 20_000,
                call -> new Object[]{1_000 + call * 37},
                call -> expected.format(1_000 + call * 37));
    }

    @Test(timeout = 5_000)
    public void showsABigDecimalOverTheFractionBoundAsItsOwnTextInACompactStyle() {
        BigDecimal tiny = new BigDecimal("1E-20000000");

        assertThat(render("{0,number,compact_short}", tiny)).isEqualTo(tiny.toString());
    }

    @Test
    public void showsAListElementOverTheBoundAsItsOwnText() {
        assumeTrue(Runtime.version().feature() >= 22);

        assertThat(render("{0,list}", List.of(OVER_THE_BOUND, "b"))).isEqualTo(OVER_THE_BOUND + " and b");
        assertThat(render("{0,list}", (Object) new Object[]{OVER_THE_BOUND, "b"})).isEqualTo(OVER_THE_BOUND + " and b");
    }

    @Test
    public void usesTheMessageLocaleForNamedStyles() {
        MessageTemplate template = parser.parse("{0,dtf_date,long} | {1,number,compact_long}");

        assertThat(renderer.prepare(template, Locale.FRANCE).render(new Object[]{MOMENT, 12345}, expression -> null))
                .isEqualTo(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.FRANCE).format(MOMENT)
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
        MessageTemplate template = parser.parse("{0,dtf_date,MMMM}");
        Locale defaultLocale = Locale.getDefault();
        try {
            Locale.setDefault(Locale.US);

            assertThat(renderer.prepare(template, Locale.FRANCE).render(new Object[]{MOMENT}, expression -> null))
                    .isEqualTo("December");
        } finally {
            Locale.setDefault(defaultLocale);
        }
    }

    @Test
    public void tellsThePredefinedJavaTimeTypesApart() {
        LocalDateTime local = LocalDateTime.of(2026, 12, 24, 10, 15, 30);
        LocalDate date = local.toLocalDate();
        LocalTime time = local.toLocalTime();

        assertThat(render("{0,iso_date}", date)).isEqualTo("2026-12-24");
        assertThatThrownBy(() -> render("{0,iso_offset_date}", date)).isInstanceOf(MessageTemplateException.class);
        assertThat(render("{0,iso_time}", time)).isEqualTo("10:15:30");
        assertThatThrownBy(() -> render("{0,iso_offset_time}", time)).isInstanceOf(MessageTemplateException.class);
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
        LocalDate date = MOMENT.toLocalDate();
        assertThat(render("{0,\u0131so_local_date}", date)).isEqualTo("2026-12-24");
        assertThatThrownBy(() -> render("{0,iso_wee\u212A_date}", date)).isInstanceOf(MessageTemplateException.class);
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
        MessageTemplate unknownType = parser.parse("{0,bogus}");
        MessageTemplate unknownStyle = parser.parse("{0,number,#.#.#}");
        MessageTemplate unknownTypeWithStyleFromAValue = parser.parse("{0,bogus,${style}}");

        assertThatThrownBy(() -> renderer.prepare(unknownType, Locale.US)).isInstanceOf(MessageTemplateException.class);
        assertThatThrownBy(() -> renderer.prepare(unknownStyle, Locale.US)).isInstanceOf(MessageTemplateException.class);
        assertThatThrownBy(() -> renderer.prepare(unknownTypeWithStyleFromAValue, Locale.US))
                .isInstanceOf(MessageTemplateException.class);
    }

    @Test
    public void rendersOnePreparedMessageFromSeveralThreads() throws Exception {
        PreparedMessage prepared = renderer.prepare(parser.parse("{0,number,#,##0.00} on {1,date,yyyy-MM-dd}"), Locale.US);
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(0));

        assertRenderedFromSeveralThreads(prepared, 2_000,
                call -> new Object[]{1000d + call, new Date(0)},
                call -> String.format(Locale.US, "%,.2f on %s", 1000d + call, date));
    }

    private void assertRenderedFromSeveralThreads(PreparedMessage prepared, int calls, IntFunction<Object[]> arguments,
                                                  IntFunction<String> expected) throws Exception {
        ExecutorService threads = Executors.newFixedThreadPool(8);
        try {
            List<Future<String>> results = new ArrayList<>();
            for (int call = 0; call < calls; call++) {
                Object[] callArguments = arguments.apply(call);
                results.add(threads.submit(() -> prepared.render(callArguments, expression -> null)));
            }
            for (int call = 0; call < calls; call++) {
                assertThat(results.get(call).get()).isEqualTo(expected.apply(call));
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
