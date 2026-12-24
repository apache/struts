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
package org.apache.struts2.config.entities;

import junit.framework.TestCase;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class PackageConfigBuilderReorderTest extends TestCase {

    public void testReorderActionConfigsAppliesComparator() {
        PackageConfig.Builder builder = new PackageConfig.Builder("test");
        builder.addActionConfig("some/*", action("some/*"));
        builder.addActionConfig("some/usefull/*", action("some/usefull/*"));

        // reverse-alphabetical proves the map is genuinely reordered, not left as-inserted
        builder.reorderActionConfigs(Comparator.reverseOrder());

        List<String> keys = new ArrayList<>(builder.build().getActionConfigs().keySet());
        assertEquals(List.of("some/usefull/*", "some/*"), keys);
    }

    public void testReorderActionConfigsRecordsComparator() {
        Comparator<String> comparator = Comparator.reverseOrder();
        PackageConfig config = new PackageConfig.Builder("test").reorderActionConfigs(comparator).build();

        assertSame(comparator, config.getActionNameComparator().orElseThrow());
        assertSame(comparator, new PackageConfig.Builder(config).build().getActionNameComparator().orElseThrow());
    }

    public void testActionNameComparatorIsEmptyByDefault() {
        assertTrue(new PackageConfig.Builder("test").build().getActionNameComparator().isEmpty());
    }

    private ActionConfig action(String name) {
        return new ActionConfig.Builder("test", name, "com.example.Action").build();
    }
}
