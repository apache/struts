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
package org.apache.struts2.config_browser;

import org.apache.struts2.config.entities.ActionConfig;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;

public class ShowConfigActionTest {

    private ActionConfig configWithExtensions(List<String> extensions) {
        return new ActionConfig.Builder("test", "action", "java.lang.Object")
                .extensions(extensions)
                .build();
    }

    @Test
    public void declaredExtensionOverridesGlobalExtension() {
        assertEquals(List.of("json"),
                ShowConfigAction.defaultLocationExtensions(configWithExtensions(List.of("json")), "action"));
    }

    @Test
    public void multipleDeclaredExtensionsKeepDeclaredOrder() {
        assertEquals(List.of("json", "xml"),
                ShowConfigAction.defaultLocationExtensions(configWithExtensions(List.of("json", "xml")), "action"));
    }

    @Test
    public void declaredEmptyExtensionMeansNoExtension() {
        assertEquals(List.of(""),
                ShowConfigAction.defaultLocationExtensions(configWithExtensions(List.of("")), "action"));
    }

    @Test
    public void noDeclaredExtensionFallsBackToGlobalExtension() {
        assertEquals(List.of("action"),
                ShowConfigAction.defaultLocationExtensions(configWithExtensions(List.of()), "action"));
    }

    @Test
    public void missingConfigFallsBackToGlobalExtension() {
        assertEquals(List.of("do"),
                ShowConfigAction.defaultLocationExtensions(null, "do"));
    }
}
