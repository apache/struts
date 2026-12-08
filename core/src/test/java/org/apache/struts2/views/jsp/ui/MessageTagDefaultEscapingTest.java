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
 * With the default escaper the message tags render exactly as before WW-5877, which escaped them with FreeMarker's
 * HTML output format: {@code < > & " '} are escaped, other characters are written as they are.
 */
public class MessageTagDefaultEscapingTest extends AbstractUITagTest {

    private static final String MESSAGE = "it's <b>\"x\"</b> & café";
    private static final String ESCAPED = "it&#39;s &lt;b&gt;&quot;x&quot;&lt;/b&gt; &amp; café";

    public void testActionMessage() throws Exception {
        ((TestAction) action).addActionMessage(MESSAGE);
        ActionMessageTag tag = new ActionMessageTag();
        tag.setPageContext(pageContext);
        tag.doStartTag();
        tag.doEndTag();

        assertThat(writer.toString()).contains("<span>" + ESCAPED + "</span>");
    }

    public void testActionError() throws Exception {
        ((TestAction) action).addActionError(MESSAGE);
        ActionErrorTag tag = new ActionErrorTag();
        tag.setPageContext(pageContext);
        tag.setTheme("html5");
        tag.doStartTag();
        tag.doEndTag();

        assertThat(writer.toString()).contains("<span>" + ESCAPED + "</span>");
    }

    public void testFieldError() throws Exception {
        ((TestAction) action).addFieldError("foo", MESSAGE);
        FieldErrorTag tag = new FieldErrorTag();
        tag.setPageContext(pageContext);
        tag.doStartTag();
        tag.doEndTag();

        assertThat(writer.toString()).contains("<span>" + ESCAPED + "</span>");
    }

    public void testInlineFieldError() throws Exception {
        ((TestAction) action).addFieldError("foo", MESSAGE);
        TextFieldTag tag = new TextFieldTag();
        tag.setPageContext(pageContext);
        tag.setTheme("xhtml");
        tag.setName("foo");
        tag.doStartTag();
        tag.doEndTag();

        assertThat(writer.toString()).contains("<span class=\"errorMessage\">" + ESCAPED + "</span>");
    }
}
