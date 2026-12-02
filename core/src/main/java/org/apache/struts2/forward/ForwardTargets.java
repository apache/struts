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
package org.apache.struts2.forward;

import org.apache.struts2.config.ConfigurationException;
import org.apache.struts2.config.entities.ActionConfig;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Helpers for the {@code forward} result's opt-in rules.
 *
 * @since 7.6.0
 */
public final class ForwardTargets {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{[^}]+}");
    private static final Pattern PROPERTY_NAME = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*");

    private ForwardTargets() {
    }

    /**
     * @param config      the target's action configuration
     * @param actionClass the ultimate target class (proxies unwrapped); may be {@code null}
     * @return true if the configuration is flagged or the class is directly annotated with {@link ForwardTarget}
     */
    public static boolean isForwardTarget(ActionConfig config, Class<?> actionClass) {
        return config.isForwardTarget()
                || (actionClass != null && actionClass.isAnnotationPresent(ForwardTarget.class));
    }

    /**
     * @throws ConfigurationException if the value holds an expression or a wildcard placeholder
     */
    public static void requireStatic(String paramName, String value) {
        if (!isStatic(value)) {
            throw new ConfigurationException("Forward result parameter '" + paramName + "' must be a literal value, but was '"
                    + value + "'");
        }
    }

    /**
     * @return false if the value contains a {@code ${...}} or {@code %{...}} expression or a placeholder in braces
     */
    public static boolean isStatic(String value) {
        if (value == null) {
            return true;
        }
        return !value.contains("${") && !value.contains("%{") && !PLACEHOLDER.matcher(value).find();
    }

    /**
     * @param pass comma-separated simple property names; blank entries are dropped
     * @return the property names, empty if the value holds only separators
     * @throws ConfigurationException if a name is not a simple property name
     */
    public static List<String> parsePass(String pass) {
        List<String> names = Arrays.stream(pass.split(","))
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .toList();
        for (String name : names) {
            if (!PROPERTY_NAME.matcher(name).matches()) {
                throw new ConfigurationException("Invalid property name [" + name + "] in pass, only simple property names are allowed");
            }
        }
        return names;
    }
}
