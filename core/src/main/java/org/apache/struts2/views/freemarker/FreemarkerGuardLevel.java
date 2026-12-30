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
package org.apache.struts2.views.freemarker;

import org.apache.struts2.StrutsConstants;
import org.apache.struts2.config.ConfigurationException;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * A named level of what a FreeMarker template may reach, selected with
 * {@link StrutsConstants#STRUTS_FREEMARKER_GUARD_LEVEL}.
 *
 * @since 7.6.0
 */
public enum FreemarkerGuardLevel {

    /**
     * Refuses only what FreeMarker itself refuses.
     */
    COMPATIBLE,

    /**
     * Also refuses the members {@link StrutsMemberAccessPolicy} refuses, and the {@code ?new} built-in.
     */
    HARDENED;

    public String configuredName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static FreemarkerGuardLevel of(String configuredName) {
        String wanted = configuredName.trim();
        return Arrays.stream(values())
                .filter(level -> level.configuredName().equals(wanted))
                .findFirst()
                .orElseThrow(() -> new ConfigurationException("FreeMarker guard level [" + wanted + "] is not one of: "
                        + Arrays.stream(values()).map(FreemarkerGuardLevel::configuredName).collect(Collectors.joining(", "))));
    }
}
