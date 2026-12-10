/*
 * $Id$
 *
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
package org.apache.struts2.views.java.simple;

import org.apache.struts2.components.FieldError;
import org.apache.struts2.components.UIBean;
import org.apache.struts2.components.escape.StrutsTagEscaper;
import org.apache.struts2.components.template.TemplateRenderingContext;
import org.apache.struts2.interceptor.csp.CspNonceSource;
import org.apache.struts2.interceptor.csp.StrutsCspNonceReader;

import java.util.*;

public class FieldErrorTest extends AbstractTest {
    private FieldError tag;
    private Map<String, List<String>> errors;
    private List<String> fieldNames;

    public void testRenderFieldError() {
        tag.setCssClass("class");
        tag.setCssStyle("style");

        tag.evaluateParams();
        map.putAll(tag.getAttributes());
        theme.renderTag(getTagName(), context);
        String output = writer.getBuffer().toString();
        String expected = s("<ul style='style' class='class'><li><span>not good</span></li><li><span>bad</span></li><li><span>bad to the bone</span></li></ul>");
        assertEquals(expected, output);
    }

    public void testRenderFieldErrorWithoutCssClass() {
        tag.setCssStyle("style");

        tag.evaluateParams();
        map.putAll(tag.getAttributes());
        theme.renderTag(getTagName(), context);
        String output = writer.getBuffer().toString();
        String expected = s("<ul style='style' class='errorMessage'><li><span>not good</span></li><li><span>bad</span></li><li><span>bad to the bone</span></li></ul>");
        assertEquals(expected, output);
    }

    public void testRenderFieldErrorWithoutFieldName() {
        this.fieldNames.clear();

        tag.evaluateParams();
        map.putAll(tag.getAttributes());
        theme.renderTag(getTagName(), context);
        String output = writer.getBuffer().toString();
        String expected = s("<ul class='errorMessage'><li><span>not good</span></li><li><span>bad</span></li><li><span>bad to the bone</span></li></ul>");
        assertEquals(expected, output);
    }

    public void testRenderFieldErrorWithoutOneFieldName() {
        tag.setFieldName("field1");
        tag.evaluateParams();
        map.putAll(tag.getAttributes());
        theme.renderTag(getTagName(), context);
        String output = writer.getBuffer().toString();
        String expected = s("<ul class='errorMessage'><li><span>not good</span></li><li><span>bad</span></li></ul>");
        assertEquals(expected, output);
    }

    public void testRenderActionErrorNoErrors() {
        this.errors.clear();
        this.fieldNames.clear();

        tag.evaluateParams();
        map.putAll(tag.getAttributes());
        theme.renderTag(getTagName(), context);
        String output = writer.getBuffer().toString();
        assertEquals("", output);
    }

    public void testRenderFieldErrorWithRegex() {
        this.errors.put("field10", Arrays.asList("too long"));
        tag.setRegex(true);
        tag.setFieldName("field1.*");
        tag.setFieldName("field1");

        tag.evaluateParams();
        map.putAll(tag.getAttributes());
        theme.renderTag(getTagName(), context);
        String output = writer.getBuffer().toString();
        String expected = s("<ul class='errorMessage'><li><span>not good</span></li><li><span>bad</span></li><li><span>too long</span></li></ul>");
        assertEquals(expected, output);
    }

    public void testRenderFieldErrorWithRegexWithoutMatch() {
        tag.setRegex(true);
        tag.setFieldName("field");

        tag.evaluateParams();
        map.putAll(tag.getAttributes());
        theme.renderTag(getTagName(), context);
        String output = writer.getBuffer().toString();
        assertEquals(s("<ul class='errorMessage'></ul>"), output);
    }

    public void testRenderFieldErrorWithoutRegexMatchesLiterally() {
        tag.setFieldName("field.");

        tag.evaluateParams();
        map.putAll(tag.getAttributes());
        theme.renderTag(getTagName(), context);
        String output = writer.getBuffer().toString();
        assertEquals(s("<ul class='errorMessage'></ul>"), output);
    }

    public void testEscapesThroughTheConfiguredTagEscaper() {
        tag.setTagEscaper((config, value) -> "[" + config.origin() + (config.html() ? "|html" : "") + "]" + value);
        this.fieldNames.clear();

        assertEquals(s("<ul class='errorMessage'><li><span>[FIELD_ERROR|html]not good</span></li><li><span>[FIELD_ERROR|html]bad</span></li><li><span>[FIELD_ERROR|html]bad to the bone</span></li></ul>"), render());
    }

    public void testDefaultEscaperEscapesTheFiveMarkupCharacters() {
        this.errors.clear();
        this.errors.put("field1", List.of("it's <b>\"x\"</b> & café"));

        assertEquals(s("<ul class='errorMessage'><li><span>it&#39;s &lt;b&gt;&quot;x&quot;&lt;/b&gt; &amp; café</span></li></ul>"), render());
    }

    public void testEscapeFalseBypassesTheTagEscaper() {
        tag.setTagEscaper((config, value) -> "[escaped]" + value);
        tag.setEscape(false);
        this.errors.clear();
        this.errors.put("field1", List.of("<b>raw</b>"));

        assertEquals(s("<ul class='errorMessage'><li><span><b>raw</b></span></li></ul>"), render());
    }

    private String render() {
        tag.evaluateParams();
        map.putAll(tag.getAttributes());
        theme.renderTag(getTagName(), context);
        return writer.getBuffer().toString();
    }

    @Override
    protected void setUp() throws Exception {
        this.errors = new LinkedHashMap<String, List<String>>() {
            {
                put("field1", Arrays.asList("not good", "bad"));
                put("field2", Arrays.asList("bad to the bone"));
            }
        };
        this.fieldNames = new ArrayList<String>();
        this.fieldNames.add("field1");
        this.fieldNames.add("field2");

        //errors are needed to setup stack
        super.setUp();
        this.tag = new FieldError(stack, request, response);
        this.tag.setCspNonceReader(new StrutsCspNonceReader(CspNonceSource.SESSION.name()));
        this.tag.setScopedConstantProvider(name -> null);
        this.tag.setTagEscaper(new StrutsTagEscaper());
        context = new TemplateRenderingContext(template, writer, stack, map, tag);
    }

    @Override
    protected void setUpStack() {
        super.setUpStack();
        expectFind("fieldErrorFieldNames", this.fieldNames);
        expectFind("fieldErrors", this.errors);
    }

    @Override
    protected UIBean getUIBean() {
        return tag;
    }

    @Override
    protected String getTagName() {
        return "fielderror";
    }
}
