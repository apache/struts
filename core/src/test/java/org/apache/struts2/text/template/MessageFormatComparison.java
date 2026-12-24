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
package org.apache.struts2.text.template;

import java.text.MessageFormat;
import java.util.Locale;

/**
 * Renders one pattern with {@link MessageFormat} and with the template layer, so a test can compare the two.
 */
final class MessageFormatComparison {

    private static final String REJECTED = "<rejected>";

    private MessageFormatComparison() {
    }

    static String renderedByJdk(String pattern, Object[] arguments) {
        try {
            return new MessageFormat(pattern, Locale.US).format(arguments);
        } catch (IllegalArgumentException e) {
            return REJECTED;
        }
    }

    static String renderedByTemplate(String pattern, Object[] arguments) {
        try {
            MessageTemplate template = new StrutsMessageTemplateParserFactory().messageParser('$', '%').parse(pattern);
            return new StrutsMessageTemplateRenderer().prepare(template, Locale.US).render(arguments, expression -> null);
        } catch (IllegalArgumentException e) {
            return REJECTED;
        }
    }
}
