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
package org.apache.struts2.components.escape;

import org.apache.commons.text.StringEscapeUtils;

/**
 * Default {@link TagEscaper}: applies the selected escapers in the order HTML, JavaScript, XML, CSV. XML escaping
 * replaces HTML escaping, as it already covers the HTML-sensitive characters.
 * <p>
 * Each step is a protected hook receiving the {@link EscapeConfig}, so an application needing different handling for
 * one context (e.g. letting a safelist of HTML markup through, per {@link TagOrigin}) can extend this class and
 * override that hook only.
 */
public class StrutsTagEscaper implements TagEscaper {

    @Override
    public String escape(EscapeConfig config, String value) {
        String result = value;
        if (config.html() && !config.xml()) {
            result = escapeHtml(config, result);
        }
        if (config.javaScript()) {
            result = escapeJavaScript(config, result);
        }
        if (config.xml()) {
            result = escapeXml(config, result);
        }
        if (config.csv()) {
            result = escapeCsv(config, result);
        }
        return result;
    }

    protected String escapeHtml(EscapeConfig config, String value) {
        if (isMessage(config.origin())) {
            return escapeMarkup(value);
        }
        return StringEscapeUtils.escapeHtml4(value);
    }

    /**
     * Escapes the five characters that FreeMarker's HTML output format escapes ({@code < > & " '}), so that the
     * action message, action error and field error tags render exactly as they did before they used a
     * {@link TagEscaper}.
     *
     * @param value the message, may be {@code null}
     * @return the escaped message, or {@code null} for a {@code null} value
     * @since 7.6.0
     */
    protected String escapeMarkup(String value) {
        if (value == null) {
            return null;
        }
        StringBuilder escaped = null;
        for (int i = 0; i < value.length(); i++) {
            String replacement = switch (value.charAt(i)) {
                case '<' -> "&lt;";
                case '>' -> "&gt;";
                case '&' -> "&amp;";
                case '"' -> "&quot;";
                case '\'' -> "&#39;";
                default -> null;
            };
            if (replacement != null && escaped == null) {
                escaped = new StringBuilder(value.length() + 16).append(value, 0, i);
            }
            if (escaped != null) {
                if (replacement != null) {
                    escaped.append(replacement);
                } else {
                    escaped.append(value.charAt(i));
                }
            }
        }
        return escaped == null ? value : escaped.toString();
    }

    private static boolean isMessage(TagOrigin origin) {
        return origin == TagOrigin.ACTION_MESSAGE || origin == TagOrigin.ACTION_ERROR || origin == TagOrigin.FIELD_ERROR;
    }

    protected String escapeJavaScript(EscapeConfig config, String value) {
        return StringEscapeUtils.escapeEcmaScript(value);
    }

    protected String escapeXml(EscapeConfig config, String value) {
        return StringEscapeUtils.escapeXml10(value);
    }

    protected String escapeCsv(EscapeConfig config, String value) {
        return StringEscapeUtils.escapeCsv(value);
    }
}
