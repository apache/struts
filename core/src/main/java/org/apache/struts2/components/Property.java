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

import org.apache.struts2.util.ValueStack;
import org.apache.struts2.components.escape.EscapeConfig;
import org.apache.struts2.components.escape.EscapeMode;
import org.apache.struts2.components.escape.TagEscaper;
import org.apache.struts2.components.escape.TagOrigin;
import org.apache.struts2.inject.Inject;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.views.annotations.StrutsTag;
import org.apache.struts2.views.annotations.StrutsTagAttribute;

import java.io.IOException;
import java.io.Writer;

/**
 * <!-- START SNIPPET: javadoc -->
 * <p>
 * Used to get the property of a <i>value</i>, which will default to the top of
 * the stack if none is specified.
 * </p>
 * <!-- END SNIPPET: javadoc -->
 *
 * <!-- START SNIPPET: params -->
 *
 * <ul>
 *      <li>default (String) - The default value to be used if <u>value</u> attribute is null</li>
 *      <li>escapeCsv (Boolean) - Escape CSV. Defaults to false</li>
 *      <li>escapeHtml (Boolean) - Escape HTML. Defaults to true. When false the value is emitted as raw HTML, an XSS risk unless the value is trusted</li>
 *      <li>escapeJavaScript (Boolean) - Escape for a JavaScript string literal, applied after HTML escaping and before XML escaping when those are set (escapeXml replaces HTML escaping). Escapes / as \/, so &lt;/b&gt; becomes &lt;\/b&gt;. Defaults to false</li>
 *      <li>escapeXml (Boolean) - Escape XML, replacing HTML escaping. Defaults to false</li>
 *      <li>escapeMode (String) - Ordered, comma-separated chain of escapers to apply from left to right: html, js, xml, csv. Replaces the other escape attributes of the value. For a value inside JavaScript in a double-quoted HTML attribute use js,html. A chain without html or xml emits HTML markup unescaped, an XSS risk outside a script. The value is not evaluated as an expression</li>
 *      <li>value (Object) - value to be displayed</li>
 * </ul>
 *
 * <!-- END SNIPPET: params -->
 *
 *
 * <pre>
 * <!-- START SNIPPET: example -->
 *
 * &lt;s:push value="myBean"&gt;
 *     <!-- Example 1: -->
 *     &lt;s:property value="myBeanProperty" /&gt;
 *
 *     <!-- Example 2: -->TextUtils
 *     &lt;s:property value="myBeanProperty" default="a default value" /&gt;
 * &lt;/s:push&gt;
 *
 * <!-- END SNIPPET: example -->
 * </pre>
 *
 * <pre>
 * <!-- START SNIPPET: exampledescription -->
 * Example 1 prints the result of myBean's getMyBeanProperty() method.
 * Example 2 prints the result of myBean's getMyBeanProperty() method and if it is null, print 'a default value' instead.
 * <!-- END SNIPPET: exampledescription -->
 * </pre>
 *
 *
 * <pre>
 * <!-- START SNIPPET: i18nExample -->
 *
 * &lt;s:property value="getText('some.key')" /&gt;
 *
 * <!-- END SNIPPET: i18nExample -->
 * </pre>
 *
 */
@StrutsTag(name="property", tldBodyContent="empty", tldTagClass="org.apache.struts2.views.jsp.PropertyTag",
    description="Print out expression which evaluates against the stack")
public class Property extends Component {
    private static final Logger LOG = LogManager.getLogger(Property.class);

    public Property(ValueStack stack) {
        super(stack);
    }

    private String defaultValue;
    private String value;
    private boolean escapeHtml = true;
    private boolean escapeJavaScript = false;
    private boolean escapeXml = false;
    private boolean escapeCsv = false;
    private String escapeMode;

    private TagEscaper tagEscaper;

    @StrutsTagAttribute(description="The default value to be used if <u>value</u> attribute is null")
    public void setDefault(String defaultValue) {
        this.defaultValue = defaultValue;
    }

    @StrutsTagAttribute(description="Whether to escape HTML. When false the value is emitted as raw HTML, an XSS risk unless the value is trusted", type="Boolean", defaultValue="true")
    public void setEscapeHtml(boolean escape) {
        this.escapeHtml = escape;
    }

    @StrutsTagAttribute(description="Whether to escape for a JavaScript string literal, applied after HTML escaping and before XML escaping when those are set (escapeXml replaces HTML escaping). Escapes / as \\/, which breaks HTML markup in the value", type="Boolean", defaultValue="false")
    public void setEscapeJavaScript(boolean escapeJavaScript) {
        this.escapeJavaScript = escapeJavaScript;
    }

    @StrutsTagAttribute(description="Value to be displayed", type="Object", defaultValue="&lt;top of stack&gt;")
    public void setValue(String value) {
        this.value = value;
    }

    public void setDefaultValue(String defaultValue) {
        this.defaultValue = defaultValue;
    }

    @StrutsTagAttribute(description="Whether to escape CSV (useful to escape a value for a column)", type="Boolean", defaultValue="false")
    public void setEscapeCsv(boolean escapeCsv) {
        this.escapeCsv = escapeCsv;
    }

    @StrutsTagAttribute(description="Whether to escape XML, replacing HTML escaping", type="Boolean", defaultValue="false")
    public void setEscapeXml(boolean escapeXml) {
        this.escapeXml = escapeXml;
    }

    /**
     * @since 7.6.0
     */
    @StrutsTagAttribute(description="Ordered, comma-separated chain of escapers to apply from left to right: html, js, xml, csv. Replaces the other escape attributes of the value. For a value inside JavaScript in a double-quoted HTML attribute use js,html. A chain without html or xml emits HTML markup unescaped, an XSS risk outside a script. The value is not evaluated as an expression")
    public void setEscapeMode(String escapeMode) {
        this.escapeMode = escapeMode;
    }

    public boolean start(Writer writer) {
        boolean result = super.start(writer);

        String actualValue;

        if (value == null) {
            value = "top";
        }
        else {
        	value = stripExpression(value);
        }

        // exception: don't call findString(), since we don't want the
        //            expression parsed in this one case. it really
        //            doesn't make sense, in fact.
        actualValue = (String) getStack().findValue(value, String.class, throwExceptionOnELFailure);

        try {
            if (actualValue != null) {
                writer.write(prepare(actualValue));
            } else if (defaultValue != null) {
                writer.write(prepare(defaultValue));
            }
        } catch (IOException e) {
            LOG.info("Could not print out value '{}'", value, e);
        }

        return result;
    }

    /**
     * An instance of {@link TagEscaper}, selected with {@link org.apache.struts2.StrutsConstants#STRUTS_TAG_ESCAPER}
     */
    @Inject
    public void setTagEscaper(TagEscaper tagEscaper) {
        this.tagEscaper = tagEscaper;
    }

    private String prepare(String value) {
        if (devMode && StringUtils.isNotBlank(escapeMode) && (!escapeHtml || escapeJavaScript || escapeXml || escapeCsv)) {
            LOG.warn("The property tag has escapeMode [{}], its other escape attributes are ignored", escapeMode);
        }
        EscapeConfig config = EscapeConfig.builder(TagOrigin.PROPERTY)
                .html(escapeHtml)
                .javaScript(escapeJavaScript)
                .xml(escapeXml)
                .csv(escapeCsv)
                .modes(EscapeMode.parseChain(escapeMode))
                .build();
        return tagEscaper.escape(config, value);
    }
}
