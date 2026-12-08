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
import org.apache.struts2.views.jsp.PropertyTag;

import static org.assertj.core.api.Assertions.assertThat;

public class TagEscaperIsolationTest extends AbstractUITagTest {

    @Override
    protected Class<?>[] allowlistedFixtureClasses() {
        return new Class<?>[]{TestAction.class};
    }

    private static final String MARKER = "MARKER";

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        initDispatcherWithConfigs("struts-default.xml, struts-tag-escaper-marker.xml");
        createMocks();
        ((TestAction) action).setFoo("it's <b>");
    }

    public void testPropertyTagUsesTheConfiguredEscaper() throws Exception {
        PropertyTag tag = new PropertyTag();
        tag.setPageContext(pageContext);
        tag.setValue("foo");
        tag.doStartTag();
        tag.doEndTag();

        assertThat(writer.toString()).isEqualTo(MARKER);
    }

    public void testSimpleTextareaValueBypassesTheEscaper() throws Exception {
        renderTextarea("simple");

        assertThat(writer.toString()).contains(">it&#39;s &lt;b&gt;</textarea>").doesNotContain(MARKER);
    }

    public void testHtml5TextareaValueBypassesTheEscaper() throws Exception {
        renderTextarea("html5");

        assertThat(writer.toString()).contains("> it&#39;s &lt;b&gt;</textarea>").doesNotContain(MARKER);
    }

    public void testSimpleHiddenValueBypassesTheEscaper() throws Exception {
        renderHidden("simple");

        assertThat(writer.toString()).contains("value=\"it&#39;s &lt;b&gt;\"").doesNotContain(MARKER);
    }

    public void testHtml5HiddenValueBypassesTheEscaper() throws Exception {
        renderHidden("html5");

        assertThat(writer.toString()).contains("value=\"it&#39;s &lt;b&gt;\"").doesNotContain(MARKER);
    }

    private void renderTextarea(String theme) throws Exception {
        TextareaTag tag = new TextareaTag();
        tag.setPageContext(pageContext);
        tag.setTheme(theme);
        tag.setName("myname");
        tag.setValue("%{foo}");
        tag.doStartTag();
        tag.doEndTag();
    }

    private void renderHidden(String theme) throws Exception {
        HiddenTag tag = new HiddenTag();
        tag.setPageContext(pageContext);
        tag.setTheme(theme);
        tag.setName("myname");
        tag.setValue("%{foo}");
        tag.doStartTag();
        tag.doEndTag();
    }

    public static class MarkerTagEscaper implements TagEscaper {
        @Override
        public String escape(EscapeConfig config, String value) {
            return MARKER;
        }
    }
}
