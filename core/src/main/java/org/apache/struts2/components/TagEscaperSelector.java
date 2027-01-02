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

import org.apache.struts2.components.escape.TagEscaper;
import org.apache.struts2.util.ValueStack;

/**
 * Resolves the local name after the container has injected the application default.
 *
 * @since 7.6.0
 */
final class TagEscaperSelector {

    private TagEscaperSelector() {
    }

    static TagEscaper resolve(Component tag, TagEscaper defaultEscaper, String name) {
        if (name == null) {
            return defaultEscaper;
        }
        try {
            return lookup(tag.getStack(), name);
        } catch (RuntimeException e) {
            // Rendering stops before Component.end() can release this tag.
            tag.popComponentStack();
            throw e;
        }
    }

    private static TagEscaper lookup(ValueStack stack, String name) {
        if (name.isBlank() || name.contains("%{") || name.contains("${")) {
            throw new IllegalArgumentException("The escaper attribute requires a literal bean name");
        }
        TagEscaper selected = stack.getActionContext().getContainer().getInstance(TagEscaper.class, name);
        if (selected == null) {
            throw new IllegalArgumentException("No TagEscaper is registered for the supplied escaper name");
        }
        return selected;
    }
}
