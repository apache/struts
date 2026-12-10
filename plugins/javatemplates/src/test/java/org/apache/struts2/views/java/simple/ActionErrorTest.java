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

import org.apache.struts2.components.ActionError;
import org.apache.struts2.components.Anchor;
import org.apache.struts2.components.UIBean;
import org.apache.struts2.components.escape.StrutsTagEscaper;
import org.apache.struts2.components.template.TemplateRenderingContext;
import org.apache.struts2.interceptor.csp.CspNonceSource;
import org.apache.struts2.interceptor.csp.StrutsCspNonceReader;

import java.util.ArrayList;
import java.util.List;

public class ActionErrorTest extends AbstractTest {
    private ActionError tag;
    private List<String> errors;

    public void testRenderActionError() {
        tag.setCssClass("class");
        tag.setCssStyle("style");

        tag.evaluateParams();
        map.putAll(tag.getAttributes());
        theme.renderTag(getTagName(), context);
        String output = writer.getBuffer().toString();
        String expected = s("<ul style='style' class='class'><li><span>this clas is bad</span></li><li><span>baaaaad</span></li></ul>");
        assertEquals(expected, output);
    }

    public void testRenderActionErrorWithoutCssClass() {
        tag.setCssStyle("style");

        tag.evaluateParams();
        map.putAll(tag.getAttributes());
        theme.renderTag(getTagName(), context);
        String output = writer.getBuffer().toString();
        String expected = s("<ul style='style' class='errorMessage'><li><span>this clas is bad</span></li><li><span>baaaaad</span></li></ul>");
        assertEquals(expected, output);
    }

    public void testRenderActionErrorNoErrors() {
        this.errors.clear();
        tag.evaluateParams();
        map.putAll(tag.getAttributes());
        theme.renderTag(getTagName(), context);
        String output = writer.getBuffer().toString();
        assertEquals("", output);
    }

    public void testEscapesThroughTheConfiguredTagEscaper() {
        tag.setTagEscaper((config, value) -> "[" + config.origin() + (config.html() ? "|html" : "") + "]" + value);

        assertEquals(s("<ul class='errorMessage'><li><span>[ACTION_ERROR|html]this clas is bad</span></li><li><span>[ACTION_ERROR|html]baaaaad</span></li></ul>"), render());
    }

    public void testDefaultEscaperEscapesTheFiveMarkupCharacters() {
        this.errors.clear();
        this.errors.add("it's <b>\"x\"</b> & café");

        assertEquals(s("<ul class='errorMessage'><li><span>it&#39;s &lt;b&gt;&quot;x&quot;&lt;/b&gt; &amp; café</span></li></ul>"), render());
    }

    public void testEscapeFalseBypassesTheTagEscaper() {
        tag.setTagEscaper((config, value) -> "[escaped]" + value);
        tag.setEscape(false);
        this.errors.clear();
        this.errors.add("<b>raw</b>");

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
        this.errors = new ArrayList<String>();
        this.errors.add("this clas is bad");
        this.errors.add("baaaaad");

        //errors are needed to setup stack
        super.setUp();
        this.tag = new ActionError(stack, request, response);
        this.tag.setCspNonceReader(new StrutsCspNonceReader(CspNonceSource.SESSION.name()));
        this.tag.setScopedConstantProvider(name -> null);
        this.tag.setTagEscaper(new StrutsTagEscaper());
        context = new TemplateRenderingContext(template, writer, stack, map, tag);
    }

    @Override
    protected void setUpStack() {
        super.setUpStack();
        expectFind("actionErrors", this.errors);
    }

    @Override
    protected UIBean getUIBean() {
        return new Anchor(stack, request, response);
    }

    @Override
    protected String getTagName() {
        return "actionerror";
    }
}
