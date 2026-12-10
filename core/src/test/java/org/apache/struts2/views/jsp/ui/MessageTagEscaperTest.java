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
package org.apache.struts2.views.jsp.ui;

import org.apache.struts2.TestAction;
import org.apache.struts2.components.escape.EscapeConfig;
import org.apache.struts2.components.escape.TagEscaper;
import org.apache.struts2.views.jsp.AbstractUITagTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The action message, action error and field error tags, and the field errors the xhtml and css_xhtml themes write
 * next to a form field, escape through the configured {@link TagEscaper}, which is told the origin of each message.
 */
public class MessageTagEscaperTest extends AbstractUITagTest {

    private static final String MESSAGE = "it's <b>bold</b>";

    private TestAction testAction;

    @Override
    protected Class<?>[] allowlistedFixtureClasses() {
        return new Class<?>[]{TestAction.class};
    }

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        initDispatcherWithConfigs("struts-default.xml, struts-tag-escaper-origin.xml");
        createMocks();
        testAction = (TestAction) action;
    }

    public void testActionMessage() throws Exception {
        testAction.addActionMessage(MESSAGE);
        for (String theme : new String[]{"simple", "html5"}) {
            assertThat(render(new ActionMessageTag(), theme)).as(theme).contains("<span>[ACTION_MESSAGE|html]" + MESSAGE + "</span>");
        }
    }

    public void testActionError() throws Exception {
        testAction.addActionError(MESSAGE);
        for (String theme : new String[]{"simple", "html5"}) {
            assertThat(render(new ActionErrorTag(), theme)).as(theme).contains("<span>[ACTION_ERROR|html]" + MESSAGE + "</span>");
        }
    }

    public void testFieldError() throws Exception {
        testAction.addFieldError("foo", MESSAGE);
        for (String theme : new String[]{"simple", "html5"}) {
            assertThat(render(new FieldErrorTag(), theme)).as(theme).contains("<span>[FIELD_ERROR|html]" + MESSAGE + "</span>");
        }
    }

    public void testEscapeFalseStillWritesTheMessageRaw() throws Exception {
        testAction.addActionError(MESSAGE);
        ActionErrorTag tag = new ActionErrorTag();
        tag.setEscape(false);

        assertThat(render(tag, null)).contains("<span>" + MESSAGE + "</span>").doesNotContain("[ACTION_ERROR");
    }

    public void testInlineFieldErrorsOfTheXhtmlThemes() throws Exception {
        testAction.addFieldError("foo", MESSAGE);
        for (String theme : new String[]{"xhtml", "css_xhtml"}) {
            for (String position : new String[]{"top", "bottom"}) {
                TextFieldTag tag = new TextFieldTag();
                tag.setName("foo");
                tag.setErrorPosition(position);

                assertThat(render(tag, theme)).as(theme + " " + position)
                        .contains("[FIELD_ERROR|html]" + MESSAGE).doesNotContain("&lt;b&gt;");
            }
            CheckboxTag checkbox = new CheckboxTag();
            checkbox.setName("foo");

            assertThat(render(checkbox, theme)).as(theme + " checkbox").contains("[FIELD_ERROR|html]" + MESSAGE);
        }
    }

    private String render(AbstractUITag tag, String theme) throws Exception {
        writer.getBuffer().setLength(0);
        tag.setPageContext(pageContext);
        if (theme != null) {
            tag.setTheme(theme);
        }
        tag.doStartTag();
        tag.doEndTag();
        return writer.toString();
    }

    /**
     * Writes the origin and the requested escaping in front of the unchanged value.
     */
    public static class OriginTagEscaper implements TagEscaper {
        @Override
        public String escape(EscapeConfig config, String value) {
            return "[" + config.origin() + (config.html() ? "|html" : "") + "]" + value;
        }
    }
}
