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

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.text.Format;
import java.util.Locale;
import java.util.Map;

/**
 * Creates the list formatter of the JDK, which exists from Java 22 on. It is looked up by name because the
 * framework compiles for Java 17.
 *
 * @since 7.6.0
 */
final class ListFormats {

    private static final String LIST_FORMAT = "java.text.ListFormat";
    private static final Map<String, String> TYPES = Map.of("", "STANDARD", "or", "OR", "unit", "UNIT");

    private ListFormats() {
    }

    static Format forStyle(String style, Locale locale) {
        String type = TYPES.get(style.trim().toLowerCase(Locale.ROOT));
        if (type == null) {
            throw new MessageTemplateException("Not a list style: " + style);
        }
        try {
            Class<?> typeClass = Class.forName(LIST_FORMAT + "$Type");
            Class<?> styleClass = Class.forName(LIST_FORMAT + "$Style");
            Method getInstance = Class.forName(LIST_FORMAT).getMethod("getInstance", Locale.class, typeClass, styleClass);
            return (Format) getInstance.invoke(null, locale, constant(typeClass, type), constant(styleClass, "FULL"));
        } catch (ClassNotFoundException e) {
            throw new MessageTemplateException("The list format type needs Java 22 or later", e);
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException e) {
            throw new MessageTemplateException("Cannot create a list format", e);
        }
    }

    private static Object constant(Class<?> enumClass, String name) {
        for (Object constant : enumClass.getEnumConstants()) {
            if (((Enum<?>) constant).name().equals(name)) {
                return constant;
            }
        }
        throw new MessageTemplateException("Cannot create a list format: no " + name + " in " + enumClass.getName());
    }
}
