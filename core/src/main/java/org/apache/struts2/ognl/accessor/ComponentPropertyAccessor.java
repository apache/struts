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
package org.apache.struts2.ognl.accessor;

import ognl.OgnlContext;
import ognl.OgnlException;

import java.util.Collections;
import java.util.Map;

/**
 * Reads properties of a {@link org.apache.struts2.components.Component} and hands any {@link Map} it reads to the
 * expression as an unmodifiable view, so an expression can read a tag's attributes but not change them.
 *
 * @since 7.6.0
 */
public class ComponentPropertyAccessor extends ObjectAccessor {

    @Override
    public Object getProperty(OgnlContext context, Object target, Object name) throws OgnlException {
        Object value = super.getProperty(context, target, name);
        if (value instanceof Map<?, ?> map) {
            return Collections.unmodifiableMap(map);
        }
        return value;
    }
}
