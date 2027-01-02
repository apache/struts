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
package org.apache.struts2.components;

import org.apache.struts2.ActionContext;
import org.apache.struts2.StrutsInternalTestCase;
import org.apache.struts2.TestAction;
import org.apache.struts2.components.escape.EscapeConfig;
import org.apache.struts2.components.escape.EscapeTarget;
import org.apache.struts2.components.escape.TagEscaper;
import org.apache.struts2.components.escape.TagOrigin;

import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

public class TextTest extends StrutsInternalTestCase {

    public void testCustomTagEscaperReceivesTextConfig() {
        Text text = newText("unknown.text.key");
        PropertyTest.RecordingTagEscaper escaper = new PropertyTest.RecordingTagEscaper();
        text.setTagEscaper(escaper);
        text.setEscapeXml(true);

        assertEquals("[escaped]", render(text, ""));
        assertEquals(EscapeConfig.builder(TagOrigin.TEXT).xml(true).build(), escaper.config);
        assertEquals("unknown.text.key", escaper.value);
    }

    public void testTextXmlSupersedesHtml() {
        ActionContext.getContext().getValueStack().push(new TestAction());
        Text text = newText("foo.escape.html");
        text.setEscapeHtml(true);
        text.setEscapeXml(true);

        assertEquals("1 &lt; 2", render(text, ""));
    }

    public void testParamsNotEscapedByDefault() {
        Text text = newParamsText("<i>x</i>", 5);

        assertEquals("<b><i>x</i></b> 5", render(text, ""));
    }

    public void testEscapeHtmlParamsEscapesTextParamsOnly() {
        Text text = newParamsText("<i>x</i>", 5);
        text.setEscapeHtmlParams(true);

        assertEquals("<b>&lt;i&gt;x&lt;/i&gt;</b> 5", render(text, ""));
    }

    public void testEscapeHtmlParamsEscapesStringBuilder() {
        Text text = newParamsText(new StringBuilder("<i>"), 5);
        text.setEscapeHtmlParams(true);

        assertEquals("<b>&lt;i&gt;</b> 5", render(text, ""));
    }

    public void testEscapeHtmlParamsEscapesObjectToString() {
        Object user = new Object() {
            @Override
            public String toString() {
                return "<i>";
            }
        };
        Text text = newParamsText(user, 5);
        text.setEscapeHtmlParams(true);

        assertEquals("<b>&lt;i&gt;</b> 5", render(text, ""));
    }

    public void testEscapeHtmlParamsEscapesCollection() {
        Text text = newParamsText(List.of("<i>"), 5);
        text.setEscapeHtmlParams(true);

        assertEquals("<b>[&lt;i&gt;]</b> 5", render(text, ""));
    }

    public void testEscapeHtmlParamsKeepsDateFormatting() {
        ActionContext.getContext().getValueStack().push(new TestAction());
        java.util.Date date = new java.util.Date(0);
        Text text = newText("messageFormatKey");
        text.addParameter(12);
        text.addParameter(date);
        text.addParameter("<i>");
        text.setEscapeHtmlParams(true);

        String expected = new java.text.MessageFormat("Params are {0} {1} {2}", ActionContext.getContext().getLocale())
                .format(new Object[]{12, date, "&lt;i&gt;"});
        assertEquals(expected, render(text, ""));
    }

    public void testEscapeHtmlParamsKeepsNullParam() {
        Text text = newParamsText(null, 5);
        text.setEscapeHtmlParams(true);

        assertEquals("<b>null</b> 5", render(text, ""));
    }

    public void testEscapeHtmlParamsSkippedWhenEscapeHtml() {
        Text text = newParamsText("<i>", 5);
        text.setEscapeHtmlParams(true);
        text.setEscapeHtml(true);

        assertEquals("&lt;b&gt;&lt;i&gt;&lt;/b&gt; 5", render(text, ""));
    }

    public void testEscapeHtmlParamsSkippedWhenEscapeXml() {
        Text text = newParamsText("<i>", 5);
        text.setEscapeHtmlParams(true);
        text.setEscapeXml(true);

        assertEquals("&lt;b&gt;&lt;i&gt;&lt;/b&gt; 5", render(text, ""));
    }

    public void testEscapeHtmlParamsThenJavaScript() {
        Text text = newParamsText("<i>", 5);
        text.setEscapeHtmlParams(true);
        text.setEscapeJavaScript(true);

        assertEquals("<b>&lt;i&gt;<\\/b> 5", render(text, ""));
    }

    public void testEscapeHtmlParamsAppliesToVar() {
        Text text = newParamsText("<i>", 5);
        text.setEscapeHtmlParams(true);
        text.setVar("msg");

        assertEquals("", render(text, ""));
        assertEquals("<b>&lt;i&gt;</b> 5", ActionContext.getContext().getValueStack().findValue("#msg"));
    }

    public void testCustomTagEscaperReceivesParamTarget() {
        Text text = newParamsText("<i>", 5);
        ListRecordingTagEscaper escaper = new ListRecordingTagEscaper();
        text.setTagEscaper(escaper);
        text.setEscapeHtmlParams(true);

        render(text, "");

        assertEquals(2, escaper.configs.size());
        assertEquals(EscapeConfig.builder(TagOrigin.TEXT).target(EscapeTarget.PARAM).html(true).build(),
                escaper.configs.get(0));
        assertEquals("<i>", escaper.values.get(0));
        assertEquals(EscapeTarget.VALUE, escaper.configs.get(1).target());
    }

    public void testInjectedDefaultEnablesParamEscaping() {
        Text text = newParamsText("<i>", 5);
        text.setDefaultEscapeHtmlParams("true");

        assertEquals("<b>&lt;i&gt;</b> 5", render(text, ""));
    }

    public void testAttributeOverridesInjectedDefault() {
        Text text = newParamsText("<i>", 5);
        text.setDefaultEscapeHtmlParams("true");
        text.setEscapeHtmlParams(false);

        assertEquals("<b><i></b> 5", render(text, ""));
    }

    public void testNamedEscaperHandlesParamsBeforeStoringVar() {
        Text text = newParamsText("<i>", 5);
        text.setTagEscaper(new PropertyTest.RecordingTagEscaper());
        text.setEscapeHtmlParams(true);
        text.setEscaper("struts");
        text.setVar("namedMessage");

        assertEquals("", render(text, ""));
        assertEquals("<b>&lt;i&gt;</b> 5", ActionContext.getContext().getValueStack().findValue("#namedMessage"));
    }

    public void testUnknownNameDoesNotUseDefaultForText() {
        Component parent = new Component(ActionContext.getContext().getValueStack());
        int depth = parent.getComponentStack().size();
        Text text = newText("unknown.text.key");
        text.setEscaper("unregistered-escaper");
        StringWriter out = new StringWriter();
        text.start(out);
        try {
            text.end(out, "message");
            fail("Expected an unknown escaper to be rejected");
        } catch (IllegalArgumentException expected) {
            assertEquals("", out.toString());
        }
        assertEquals(depth, parent.getComponentStack().size());
        assertSame(parent, parent.getComponentStack().peek());
        parent.end(out, "");
    }

    public void testNamedEscaperHandlesMessage() {
        ActionContext.getContext().getValueStack().push(new TestAction());
        Text text = newText("foo.escape.html");
        text.setTagEscaper(new PropertyTest.RecordingTagEscaper());
        text.setEscaper("struts");
        text.setEscapeHtml(true);

        assertEquals("1 &lt; 2", render(text, ""));
    }

    private Text newParamsText(Object first, Object second) {
        ActionContext.getContext().getValueStack().push(new TestAction());
        Text text = newText("foo.escape.params");
        text.addParameter(first);
        text.addParameter(second);
        return text;
    }

    private Text newText(String name) {
        Text text = new Text(ActionContext.getContext().getValueStack());
        container.inject(text);
        text.setName(name);
        return text;
    }

    private static String render(Text text, String body) {
        StringWriter out = new StringWriter();
        text.start(out);
        text.end(out, body);
        return out.toString();
    }

    private static final class ListRecordingTagEscaper implements TagEscaper {
        final List<EscapeConfig> configs = new ArrayList<>();
        final List<String> values = new ArrayList<>();

        @Override
        public String escape(EscapeConfig config, String value) {
            configs.add(config);
            values.add(value);
            return value;
        }
    }
}
