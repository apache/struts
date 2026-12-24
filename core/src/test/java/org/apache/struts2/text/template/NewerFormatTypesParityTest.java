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

import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import java.text.MessageFormat;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assume.assumeTrue;

/**
 * Compares the format types and styles that {@link MessageFormat} has from JDK 25 on. The renderer has them
 * on every JDK, so on an older JDK there is nothing to compare with and the class is skipped.
 */
@RunWith(Parameterized.class)
public class NewerFormatTypesParityTest {

    private static final String REJECTED = "<rejected>";
    private static final ZonedDateTime MOMENT =
            ZonedDateTime.of(2026, 12, 24, 10, 15, 30, 0, ZoneId.of("Europe/Warsaw"));
    private static final Object[] ARGUMENTS = {12345, MOMENT, List.of("a", "b", "c"), MOMENT.toLocalDate(), "text", null};

    private final String pattern;

    public NewerFormatTypesParityTest(String pattern) {
        this.pattern = pattern;
    }

    @BeforeClass
    public static void needsTheNewerMessageFormat() {
        assumeTrue(Runtime.version().feature() >= 25);
    }

    @Parameters(name = "{0}")
    public static List<String> patterns() {
        return List.of(
                "{0,number,compact_short}",
                "{0,number,compact_long}",
                "{0,number, Compact_Short }",
                "{1,dtf_date}",
                "{1,dtf_date,short}",
                "{1,dtf_date,medium}",
                "{1,dtf_date,long}",
                "{1,dtf_date,full}",
                "{1,dtf_date,yyyy-MM-dd}",
                "{1,dtf_time}",
                "{1,dtf_time,short}",
                "{1,dtf_time,HH:mm}",
                "{1,dtf_datetime}",
                "{1,dtf_datetime,short}",
                "{1,dtf_datetime,yyyy-MM-dd HH:mm}",
                "{1,DTF_DATE}",
                "{3,dtf_date}",
                "{3,dtf_time}",
                "{1,basic_iso_date}",
                "{1,iso_local_date}",
                "{1,iso_offset_date}",
                "{1,iso_date}",
                "{1,iso_local_time}",
                "{1,iso_offset_time}",
                "{1,iso_time}",
                "{1,iso_local_date_time}",
                "{1,iso_offset_date_time}",
                "{1,iso_zoned_date_time}",
                "{1,iso_date_time}",
                "{1,iso_ordinal_date}",
                "{1,iso_week_date}",
                "{1,iso_instant}",
                "{1,rfc_1123_date_time}",
                "{1,iso_local_date,ignored style}",
                "{3,iso_local_date}",
                "{3,iso_local_time}",
                "{2,list}",
                "{2,list,or}",
                "{2,list,unit}",
                "{2,list, OR }",
                "{2,list,short}",
                "{0,list}",
                "{4,dtf_date}",
                "{5,dtf_date}",
                "{9,list}",
                "{1,dtf_date,not a pattern {}",
                "{1,dtf_date,bbbbbbbbbb}",
                "{0,choice,0#none|1#{1,dtf_date,short} and {2,list}}",
                "{0,\t}",
                "{0, }",
                "{0, ,x}"
        );
    }

    @Test
    public void rendersAsMessageFormatDoes() {
        assertThat(renderedByTemplate()).isEqualTo(renderedByJdk());
    }

    private String renderedByJdk() {
        try {
            return new MessageFormat(pattern, Locale.US).format(ARGUMENTS);
        } catch (IllegalArgumentException e) {
            return REJECTED;
        }
    }

    private String renderedByTemplate() {
        try {
            MessageTemplate template = new StrutsMessageTemplateParserFactory().messageParser('$', '%').parse(pattern);
            return new StrutsMessageTemplateRenderer().prepare(template, Locale.US).render(ARGUMENTS, expression -> null);
        } catch (IllegalArgumentException e) {
            return REJECTED;
        }
    }
}
