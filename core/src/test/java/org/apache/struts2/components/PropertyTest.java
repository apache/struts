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

import java.io.StringWriter;
import java.util.Map;

import org.apache.logging.log4j.Level;
import org.apache.struts2.StrutsInternalTestCase;
import org.apache.struts2.components.escape.EscapeConfig;
import org.apache.struts2.components.escape.StrutsTagEscaper;
import org.apache.struts2.components.escape.TagEscaper;
import org.apache.struts2.components.escape.TagOrigin;
import org.apache.struts2.test.LogCapture;
import org.apache.struts2.util.StrutsTypeConverter;

import org.apache.struts2.ActionContext;
import org.apache.struts2.conversion.impl.XWorkConverter;
import org.apache.struts2.util.ValueStack;

/**
 *
 */
public class PropertyTest extends StrutsInternalTestCase {
    private XWorkConverter converter;

    public void setUp() throws Exception {
        super.setUp();
        converter = container.getInstance(XWorkConverter.class);
    }

    public void tearDown() throws Exception {
        super.tearDown();
        converter = null;
    }
    public void testNormalBehaviour() {
        final ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new FooBar("foo-value", "bar-value"));
        final Property property = newProperty(stack);
        property.setDefault("default");
        property.setValue("foo");
        assertPropertyOutput("foo-value", property);
    }

    public void testDefaultShouldBeOutputIfBeanNotAvailable() {
        final ValueStack stack = ActionContext.getContext().getValueStack();
        final Property property = newProperty(stack);
        property.setDefault("default");
        property.setValue("foo");
        assertPropertyOutput("default", property);
    }

    public void testDefaultShouldBeOutputIfPropertyIsNull() {
        final ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new FooBar(null, "bar-value"));
        final Property property = newProperty(stack);
        property.setDefault("default");
        property.setValue("foo");
        assertPropertyOutput("default", property);
    }

    public void testTopValueShouldReturnTopOfValueStack() {
        final ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new FooBar("foo-value", "bar-value"));
        final Property property = newProperty(stack);
        property.setDefault("default");
        property.setValue("top");
        assertPropertyOutput("foo-value/bar-value", property);
    }

    public void testTypeConverterShouldBeUsed() {
        final ValueStack stack = ActionContext.getContext().getValueStack();
        converter.registerConverter("org.apache.struts2.components.PropertyTest$FooBar", new FooBarConverter());
        stack.push(new FooBar("foo-value", "bar-value"));
        final Property property = newProperty(stack);
        property.setDefault("default");
        property.setValue("top");
        assertPropertyOutput("*foo-value + bar-value*", property);
    }

    public void testTypeConverterReturningNullShouldLeadToDisplayOfDefaultValue() {
        final ValueStack stack = ActionContext.getContext().getValueStack();
        converter.registerConverter("org.apache.struts2.components.PropertyTest$FooBar", new FooBarConverter());
        stack.push(new FooBar("foo-value", null));
        final Property property = newProperty(stack);
        property.setDefault("default");
        property.setValue("top");
        assertPropertyOutput("default", property);
    }

    public void testDefaultTagEscaperIsStrutsTagEscaper() {
        assertTrue(container.getInstance(TagEscaper.class) instanceof StrutsTagEscaper);
    }

    public void testCustomTagEscaperReceivesPropertyConfig() {
        final ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new FooBar("foo-value", "bar-value"));
        final Property property = newProperty(stack);
        RecordingTagEscaper escaper = new RecordingTagEscaper();
        property.setTagEscaper(escaper);
        property.setEscapeJavaScript(true);
        property.setValue("foo");

        assertPropertyOutput("[escaped]", property);
        assertEquals(EscapeConfig.builder(TagOrigin.PROPERTY).html(true).javaScript(true).build(), escaper.config);
        assertEquals("foo-value", escaper.value);
    }

    public void testEscapeXmlReplacesDefaultHtmlEscaping() {
        final ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new FooBar("1 < 2 & 3", "bar-value"));
        final Property property = newProperty(stack);
        property.setEscapeXml(true);
        property.setValue("foo");

        assertPropertyOutput("1 &lt; 2 &amp; 3", property);
    }

    public void testDefaultHtmlAndJavaScriptStillChain() {
        final ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new FooBar("x'; alert(1); //\\ <b>", "bar-value"));
        final Property property = newProperty(stack);
        property.setEscapeJavaScript(true);
        property.setValue("foo");

        assertPropertyOutput("x\\'; alert(1); \\/\\/\\\\ &lt;b&gt;", property);
    }

    public void testEscapeModeAppliesInTheGivenOrder() {
        Property property = newPropertyWithFoo("\");alert(1);(\"");
        property.setEscapeMode("js,html");

        assertPropertyOutput("\\&quot;);alert(1);(\\&quot;", property);
    }

    public void testEscapeModeWinsOverFlags() {
        Property property = newPropertyWithFoo("<b>");
        property.setEscapeXml(true);
        property.setEscapeMode("js");

        assertPropertyOutput("<b>", property);
    }

    public void testBlankEscapeModeKeepsHtmlEscaping() {
        Property property = newPropertyWithFoo("<b>");
        property.setEscapeMode(" ");

        assertPropertyOutput("&lt;b&gt;", property);
    }

    public void testUnknownEscapeModeFailsAtRender() {
        Property property = newPropertyWithFoo("<b>");
        property.setEscapeMode("js,htm");

        StringWriter out = new StringWriter();
        try {
            property.start(out);
            fail("Unknown escaper should fail");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("[htm]"));
        }
        assertEquals("", out.toString());
    }

    public void testEscapeModeIsNotEvaluated() {
        Property property = newPropertyWithFoo("html");
        property.setEscapeMode("%{foo}");

        try {
            property.start(new StringWriter());
            fail("An expression is not an escaper name");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("[%{foo}]"));
        }
    }

    public void testIgnoredFlagsAreReportedInDevModeOnly() {
        assertEquals(1, warningsWithIgnoredFlag("true"));
        assertEquals(0, warningsWithIgnoredFlag("false"));
    }

    private int warningsWithIgnoredFlag(String devMode) {
        Property property = newPropertyWithFoo("x");
        property.setDevMode(devMode);
        property.setEscapeJavaScript(true);
        property.setEscapeMode("js,html");
        try (LogCapture log = new LogCapture(Property.class)) {
            property.start(new StringWriter());
            return log.messages(Level.WARN).size();
        }
    }

    public void testNoReportInDevModeWithoutIgnoredFlags() {
        Property property = newPropertyWithFoo("x");
        property.setDevMode("true");
        property.setEscapeMode("js,html");
        try (LogCapture log = new LogCapture(Property.class)) {
            property.start(new StringWriter());
            assertTrue(log.messages(Level.WARN).isEmpty());
        }
    }

    private Property newPropertyWithFoo(String foo) {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new FooBar(foo, "bar-value"));
        Property property = newProperty(stack);
        property.setValue("foo");
        return property;
    }

    private Property newProperty(ValueStack stack) {
        Property property = new Property(stack);
        container.inject(property);
        return property;
    }

    static final class RecordingTagEscaper implements TagEscaper {
        EscapeConfig config;
        String value;

        @Override
        public String escape(EscapeConfig config, String value) {
            this.config = config;
            this.value = value;
            return "[escaped]";
        }
    }

    private static void assertPropertyOutput(String expectedOutput, Property property) {
        final StringWriter out = new StringWriter();
        assertTrue(property.start(out));
        assertEquals(expectedOutput, out.getBuffer().toString());
    }

    private final class FooBar {
        private String foo;
        private String bar;

        public FooBar(String foo, String bar) {
            this.foo = foo;
            this.bar = bar;
        }

        public String getFoo() {
            return foo;
        }

        public String getBar() {
            return bar;
        }

        public String toString() {
            return foo + "/" + bar;
        }
    }

    private final class FooBarConverter extends StrutsTypeConverter {
        public Object convertFromString(Map context, String[] values, Class toClass) {
            return null;
        }

        public String convertToString(Map context, Object o) {
            FooBar fooBar = (FooBar) o;
            if (fooBar.getBar() == null) {
                return null;
            } else {
                return "*" + fooBar.getFoo() + " + " + fooBar.getBar() + "*";
            }
        }
    }
}
