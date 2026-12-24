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
package org.apache.struts2.views.jsp;

import org.apache.struts2.util.ValueStack;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.struts2.components.Component;
import org.apache.struts2.components.Text;

import java.io.Serial;

/**
 * @see Text
 */
public class TextTag extends ContextBeanTag {

    @Serial
    private static final long serialVersionUID = -3075088084198264581L;

    protected String name;
    private boolean escapeHtml = false;
    private boolean escapeJavaScript = false;
    private boolean escapeXml = false;
    private boolean escapeCsv = false;
    private String escapeMode;
    protected Boolean escapeHtmlParams;

    @Override
    public Component getBean(ValueStack stack, HttpServletRequest req, HttpServletResponse res) {
        return new Text(stack);
    }

    @Override
    protected void populateParams() {
        super.populateParams();

        Text text = (Text) component;
        text.setName(name);
        text.setEscapeHtml(escapeHtml);
        text.setEscapeJavaScript(escapeJavaScript);
        text.setEscapeXml(escapeXml);
        text.setEscapeCsv(escapeCsv);
        text.setEscapeMode(escapeMode);
        if (escapeHtmlParams != null) {
            text.setEscapeHtmlParams(escapeHtmlParams);
        }
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setEscapeHtml(boolean escapeHtml) {
        this.escapeHtml = escapeHtml;
    }

    public void setEscapeJavaScript(boolean escapeJavaScript) {
        this.escapeJavaScript = escapeJavaScript;
    }

    public void setEscapeXml(boolean escapeXml) {
        this.escapeXml = escapeXml;
    }

    public void setEscapeCsv(boolean escapeCsv) {
        this.escapeCsv = escapeCsv;
    }

    /**
     * @since 7.6.0
     */
    public void setEscapeMode(String escapeMode) {
        this.escapeMode = escapeMode;
    }

    /**
     * @since 7.6.0
     */
    public void setEscapeHtmlParams(boolean escapeHtmlParams) {
        this.escapeHtmlParams = escapeHtmlParams;
    }

    /**
     * Must declare the setter at the descendant Tag class level in order for the tag handler to locate the method.
     */
    @Override
    public void setPerformClearTagStateForTagPoolingServers(boolean performClearTagStateForTagPoolingServers) {
        super.setPerformClearTagStateForTagPoolingServers(performClearTagStateForTagPoolingServers);
    }

    @Override
    protected void clearTagStateForTagPoolingServers() {
       if (!getPerformClearTagStateForTagPoolingServers()) {
            return;  // If flag is false (default setting), do not perform any state clearing.
        }
        super.clearTagStateForTagPoolingServers();
        this.name = null;
        this.escapeHtml = false;
        this.escapeJavaScript = false;
        this.escapeXml = false;
        this.escapeCsv = false;
        this.escapeMode = null;
        this.escapeHtmlParams = null;
     }

}
