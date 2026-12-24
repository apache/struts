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

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import java.text.MessageFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

@RunWith(Parameterized.class)
public class MessageFormatParityTest {

    private static final String REJECTED = "<rejected>";
    private static final Object[] ARGUMENTS = {3, "x'{0}", 1234.5, new Date(0), null};

    private final String pattern;

    public MessageFormatParityTest(String pattern) {
        this.pattern = pattern;
    }

    @Parameters(name = "{0}")
    public static List<String> patterns() {
        return List.of(
                "",
                "plain",
                "{0}",
                "a {0} b {1}",
                "{1}{1}",
                "{4}",
                "{5}",
                "it''s",
                "it's {0} here",
                "'{0}'",
                "'{'0}",
                "''{0}''",
                "a 'quoted {0} text",
                "'",
                "}",
                "a } b",
                "{0,number}",
                "{0,number,}",
                "{0,,x}",
                "{0, number}",
                "{0,NUMBER }",
                "{2,number,#.##}",
                "{2,number,#,##0.00}",
                "{2,number,integer}",
                "{2, number , currency}",
                "{2,number,'#'#}",
                "{2,number,#'}'}",
                "{2,number,{#}}",
                "{4,number}",
                "{3,date}",
                "{3,date,short}",
                "{3,date,yyyy-MM-dd}",
                "{3,time,HH:mm}",
                "{0,choice,0#none|1#one|1<many}",
                "{0,choice,0#none|3#three|3<many}",
                "{0,choice,0#none|1#one {1}|1<{0} many}",
                "{0,choice,0#none|1#one {1}|1<{0,number,#.0} many}",
                "{0,choice,0#no ''q''|3#has ''V''}",
                "{0,choice,0#a|3#it''s {1}}",
                "{0,choice,0#a|3#it''''s {1}}",
                "{0,choice,0#a|3#'|' and '#'}",
                "{0,choice,0#a|3#'{'x'}'}",
                "{0,choice,0#a|3# spaced }",
                "{0,choice,-\u221E<neg|0\u2264zero|3<big}",
                "{0,choice,5#five}",
                "{0,choice,0#a|3#}",
                "{4,choice,0#a|3#b}",
                "{5,choice,0#a|3#b}",
                "{1,choice,0#a|3#b}",
                "{2,choice,0#a|1234.5<above|1234.5#equal}",
                "{0,choice,0#a|3#b {0,choice,0#x|3#y}}",
                "{",
                "{x}",
                "{0",
                "{0,number",
                "{-1}",
                "{ 0}",
                "{0 }",
                "{0,foo}",
                "{2,number,#'}",
                "{0,choice,1#a|0#b}",
                "{0,choice,1#a|1#b}",
                "{0,choice,#a}",
                "{0,choice,x#a}",
                "{0,choice,0#a#b}",
                "{0,choice,0#a|3#{x}}",
                "{0,choice,0#a|3#b|5#{x}}",
                "{0,choice,0#a|3#b|5#{0,list}}",
                "{0,choice,0#a|3#b|5#'{'x}",
                "{0,choice,0#a|3#{0,list}}",
                "{4,choice,0#{x}}",
                "{9999}",
                "{10000}",
                "{2147483647}",
                "{0,choice,-Infinity#a|-Infinity<b}",
                "{0,choice,-\u221E<a|3<b}"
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
