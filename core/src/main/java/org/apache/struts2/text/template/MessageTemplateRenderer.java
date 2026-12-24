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

import java.util.Locale;

/**
 * Prepares a parsed message for a locale. Preparing checks the format types and the styles the message
 * spells out, and keeps their formatters for every rendering, except compact number formatters, which
 * are created for each rendering. Inside a choice branch they are checked when the branch
 * is rendered, as {@link java.text.MessageFormat} does.
 *
 * @since 7.6.0
 */
public interface MessageTemplateRenderer {

    /**
     * @throws MessageTemplateException when the message asks, outside a choice branch, for a format type or
     *                                  style that does not exist
     */
    PreparedMessage prepare(MessageTemplate template, Locale locale);
}
