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

import java.util.List;

/**
 * One part of a parsed message.
 *
 * @since 7.6.0
 */
public sealed interface TemplateNode {

    record Literal(String text) implements TemplateNode {
    }

    record Expression(char open, String expression) implements TemplateNode {
    }

    record Argument(int index, String type, List<TemplateNode> style) implements TemplateNode {
        public Argument {
            style = List.copyOf(style);
        }
    }

    record Choice(int index, List<Branch> branches) implements TemplateNode {
        public Choice {
            branches = List.copyOf(branches);
        }
    }

    record Branch(double limit, MessageTemplate text) {
    }

    /**
     * Text of a choice branch that cannot be parsed. As with {@link java.text.MessageFormat}, the message
     * fails only when this branch is the one to render.
     */
    record Invalid(String reason) implements TemplateNode {
    }
}
