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
import org.apache.struts2.views.jsp.AbstractUITagTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * With the default escaper the message tags escape exactly what FreeMarker's HTML output format escapes:
 * {@code < > & " '} are escaped, other characters are written as they are.
 */
public class MessageTagDefaultEscapingTest extends AbstractUITagTest {

    private static final String MESSAGE = "it's <b>\"x\"</b> & café";
    private static final String ESCAPED = "it&#39;s &lt;b&gt;&quot;x&quot;&lt;/b&gt; &amp; café";

    public void testActionMessage() throws Exception {
        ((TestAction) action).addActionMessage(MESSAGE);
        assertThat(render(new ActionMessageTag(), null)).contains("<span>" + ESCAPED + "</span>");
    }

    public void testActionError() throws Exception {
        ((TestAction) action).addActionError(MESSAGE);
        assertThat(render(new ActionErrorTag(), "html5")).contains("<span>" + ESCAPED + "</span>");
    }

    public void testFieldError() throws Exception {
        ((TestAction) action).addFieldError("foo", MESSAGE);
        assertThat(render(new FieldErrorTag(), null)).contains("<span>" + ESCAPED + "</span>");
    }

    public void testInlineFieldError() throws Exception {
        ((TestAction) action).addFieldError("foo", MESSAGE);
        TextFieldTag tag = new TextFieldTag();
        tag.setName("foo");

        assertThat(render(tag, "xhtml")).contains("<span class=\"errorMessage\">" + ESCAPED + "</span>");
    }

    private String render(AbstractUITag tag, String theme) throws Exception {
        tag.setPageContext(pageContext);
        if (theme != null) {
            tag.setTheme(theme);
        }
        tag.doStartTag();
        tag.doEndTag();
        return writer.toString();
    }
}
