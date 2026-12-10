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

/**
 * The tag asking a {@link TagEscaper} to escape a value.
 */
public enum TagOrigin {
    PROPERTY,
    TEXT,
    /**
     * A message written by {@code <s:actionmessage>}.
     *
     * @since 7.6.0
     */
    ACTION_MESSAGE,
    /**
     * An error written by {@code <s:actionerror>}.
     *
     * @since 7.6.0
     */
    ACTION_ERROR,
    /**
     * A field error, written by {@code <s:fielderror>} or next to a form field by the {@code xhtml} and
     * {@code css_xhtml} themes.
     *
     * @since 7.6.0
     */
    FIELD_ERROR
}
