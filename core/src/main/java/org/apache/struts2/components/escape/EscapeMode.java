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

import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * One escaping step of the ordered chain set with the {@code escapeMode} attribute of a tag.
 *
 * @since 7.6.0
 */
public enum EscapeMode {

    HTML("html"),
    JAVASCRIPT("js"),
    XML("xml"),
    CSV("csv");

    private final String attributeName;

    EscapeMode(String attributeName) {
        this.attributeName = attributeName;
    }

    /**
     * Reads a comma-separated chain such as {@code js,html}.
     *
     * @param chain the attribute value, may be {@code null}
     * @return the steps in the given order, empty for a blank chain
     * @throws IllegalArgumentException if the chain names an unknown step, so that a typo does not silently drop the
     *                                  escaping
     */
    public static List<EscapeMode> parseChain(String chain) {
        if (StringUtils.isBlank(chain)) {
            return List.of();
        }
        return Arrays.stream(chain.split(",", -1)).map(name -> fromAttributeName(name.trim(), chain)).toList();
    }

    private static EscapeMode fromAttributeName(String name, String chain) {
        return Arrays.stream(values())
                .filter(mode -> mode.attributeName.equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown escaper [" + name + "] in escapeMode [" + chain
                        + "], use a comma-separated list of: " + knownNames()));
    }

    private static String knownNames() {
        return Arrays.stream(values()).map(mode -> mode.attributeName).collect(Collectors.joining(", "));
    }
}
