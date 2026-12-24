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

/**
 * Creates the parsers for the two kinds of text the framework formats. An expression starts with one of
 * the given open characters followed by a brace, as in <code>${name}</code> or <code>%{name}</code>.
 *
 * @since 7.6.0
 */
public interface MessageTemplateParserFactory {

    /**
     * A parser that reads expressions only: every other character, braces and apostrophes included, is
     * literal text.
     */
    MessageTemplateParser expressionParser(char... openChars);

    /**
     * A parser that reads expressions and the format elements of {@link java.text.MessageFormat}.
     */
    MessageTemplateParser messageParser(char... openChars);
}
