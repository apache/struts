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
package org.apache.struts2.components.escape;

import org.apache.commons.text.StringEscapeUtils;
import org.apache.logging.log4j.Level;
import org.apache.struts2.test.LogCapture;
import org.junit.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class StrutsTagEscaperTest {

    private static final String VALUE = "\"x' & <b></b>";

    private final StrutsTagEscaper escaper = new StrutsTagEscaper();

    private static EscapeConfig.Builder config() {
        return EscapeConfig.builder(TagOrigin.PROPERTY);
    }

    private static EscapeConfig allFlags() {
        return config().html(true).javaScript(true).xml(true).csv(true).build();
    }

    @Test
    public void messageOriginsEscapeOnlyTheFiveMarkupCharacters() {
        for (TagOrigin origin : new TagOrigin[]{TagOrigin.ACTION_MESSAGE, TagOrigin.ACTION_ERROR, TagOrigin.FIELD_ERROR}) {
            assertThat(escaper.escape(EscapeConfig.builder(origin).html(true).build(), "<a href=\"x\">it's</a> & café"))
                    .as(origin.name())
                    .isEqualTo("&lt;a href=&quot;x&quot;&gt;it&#39;s&lt;/a&gt; &amp; café");
        }
    }

    @Test
    public void messageOriginsKeepNull() {
        assertThat(escaper.escape(EscapeConfig.builder(TagOrigin.ACTION_MESSAGE).html(true).build(), null)).isNull();
    }

    @Test
    public void propertyAndTextOriginsStillEscapeHtml4() {
        for (TagOrigin origin : new TagOrigin[]{TagOrigin.PROPERTY, TagOrigin.TEXT}) {
            assertThat(escaper.escape(EscapeConfig.builder(origin).html(true).build(), "<b>café</b>"))
                    .as(origin.name())
                    .isEqualTo("&lt;b&gt;caf&eacute;&lt;/b&gt;");
        }
    }

    @Test
    public void noFlagsReturnsValueUnchanged() {
        assertThat(escaper.escape(config().build(), VALUE)).isEqualTo(VALUE);
    }

    @Test
    public void htmlOnly() {
        assertThat(escaper.escape(config().html(true).build(), VALUE))
                .isEqualTo("&quot;x' &amp; &lt;b&gt;&lt;/b&gt;");
    }

    @Test
    public void javaScriptOnly() {
        assertThat(escaper.escape(config().javaScript(true).build(), VALUE))
                .isEqualTo("\\\"x\\' & <b><\\/b>");
    }

    @Test
    public void htmlThenJavaScript() {
        assertThat(escaper.escape(config().html(true).javaScript(true).build(), VALUE))
                .isEqualTo("&quot;x\\' &amp; &lt;b&gt;&lt;\\/b&gt;");
    }

    @Test
    public void xmlSupersedesHtml() {
        assertThat(escaper.escape(config().html(true).xml(true).build(), VALUE))
                .isEqualTo("&quot;x&apos; &amp; &lt;b&gt;&lt;/b&gt;");
    }

    @Test
    public void xmlSupersedesHtmlAndStillChainsCsv() {
        assertThat(escaper.escape(config().html(true).xml(true).csv(true).build(), VALUE))
                .isEqualTo(StringEscapeUtils.escapeCsv(StringEscapeUtils.escapeXml10(VALUE)));
    }

    @Test
    public void xmlSupersedingHtmlLogsNoWarning() {
        try (LogCapture log = new LogCapture(StrutsTagEscaper.class)) {
            escaper.escape(config().html(true).xml(true).build(), VALUE);

            assertThat(log.messages(Level.WARN)).isEmpty();
        }
    }

    @Test
    public void htmlThenCsv() {
        assertThat(escaper.escape(config().html(true).csv(true).build(), VALUE))
                .isEqualTo("&quot;x' &amp; &lt;b&gt;&lt;/b&gt;");
    }

    @Test
    public void csvOnly() {
        assertThat(escaper.escape(config().csv(true).build(), VALUE))
                .isEqualTo("\"\"\"x' & <b></b>\"");
    }

    @Test
    public void nullValueReturnsNull() {
        assertThat(escaper.escape(allFlags(), null)).isNull();
    }

    @Test
    public void emptyValueReturnsEmpty() {
        assertThat(escaper.escape(allFlags(), "")).isEmpty();
    }

    @Test
    public void subclassCanReplaceHtmlStep() {
        StrutsTagEscaper custom = new StrutsTagEscaper() {
            @Override
            protected String escapeHtml(EscapeConfig config, String value) {
                return "<html:" + value + ">";
            }
        };

        assertThat(custom.escape(config().html(true).javaScript(true).build(), VALUE))
                .isEqualTo(StringEscapeUtils.escapeEcmaScript("<html:" + VALUE + ">"));
    }

    @Test
    public void everyStepReceivesTheConfig() {
        EscapeConfig textConfig = EscapeConfig.builder(TagOrigin.TEXT).html(true).javaScript(true).csv(true).build();
        EscapeConfig xmlConfig = EscapeConfig.builder(TagOrigin.TEXT).xml(true).build();
        StrutsTagEscaper custom = new StrutsTagEscaper() {
            @Override
            protected String escapeHtml(EscapeConfig config, String value) {
                return value + "|html:" + config.origin();
            }

            @Override
            protected String escapeJavaScript(EscapeConfig config, String value) {
                return value + "|js:" + config.origin();
            }

            @Override
            protected String escapeXml(EscapeConfig config, String value) {
                return value + "|xml:" + config.origin();
            }

            @Override
            protected String escapeCsv(EscapeConfig config, String value) {
                return value + "|csv:" + config.origin();
            }
        };

        assertThat(custom.escape(textConfig, "v")).isEqualTo("v|html:TEXT|js:TEXT|csv:TEXT");
        assertThat(custom.escape(xmlConfig, "v")).isEqualTo("v|xml:TEXT");
    }

    @Test
    public void explicitModesApplyLeftToRight() {
        assertThat(escaper.escape(config().modes(List.of(EscapeMode.JAVASCRIPT, EscapeMode.HTML)).build(), "a\"b"))
                .isEqualTo("a\\&quot;b");
        assertThat(escaper.escape(config().modes(List.of(EscapeMode.HTML, EscapeMode.JAVASCRIPT)).build(), "a\"b"))
                .isEqualTo("a&quot;b");
    }

    @Test
    public void explicitModesApplyBothHtmlAndXml() {
        assertThat(escaper.escape(config().modes(List.of(EscapeMode.HTML, EscapeMode.XML)).build(), "<"))
                .isEqualTo("&amp;lt;");
    }
}
