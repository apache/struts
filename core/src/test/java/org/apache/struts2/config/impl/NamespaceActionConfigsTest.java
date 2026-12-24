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
package org.apache.struts2.config.impl;

import org.apache.struts2.config.entities.ActionConfig;
import org.apache.struts2.config.entities.PackageConfig;
import org.junit.Test;

import java.util.Comparator;
import java.util.List;
import java.util.function.UnaryOperator;

import static org.junit.Assert.assertEquals;

public class NamespaceActionConfigsTest {

    private static final Comparator<String> SORT = Comparator.reverseOrder();

    @Test
    public void packagesWithoutComparatorKeepDeclarationOrder() {
        NamespaceActionConfigs merged = merge(
                pkg("x", null, null, "b", "a"),
                pkg("y", null, null, "d", "c"));

        assertEquals(List.of("b", "a", "d", "c"), names(merged));
    }

    @Test
    public void packagesSharingAComparatorAreSortedTogether() {
        NamespaceActionConfigs merged = merge(
                pkg("x", SORT, null, "d", "a"),
                pkg("y", SORT, null, "c", "b"));

        assertEquals(List.of("d", "c", "b", "a"), names(merged));
    }

    @Test
    public void actionsWithoutComparatorComeFirst() {
        NamespaceActionConfigs merged = merge(
                pkg("x", null, null, "a"),
                pkg("y", SORT, null, "b", "c"));

        assertEquals(List.of("a", "c", "b"), names(merged));
    }

    @Test
    public void inheritedActionsComeBeforeSortedOnes() {
        PackageConfig parent = pkg("p", null, null, "a");
        NamespaceActionConfigs merged = merge(
                pkg("x", SORT, parent, "c"),
                pkg("y", SORT, parent, "d"));

        assertEquals(List.of("a", "d", "c"), names(merged));
    }

    @Test
    public void inheritedNameComesFirstWhicheverPackageIsMergedFirst() {
        PackageConfig heir = pkg("x", SORT, pkg("p", null, null, "a"), "c");
        PackageConfig rival = pkg("y", SORT, null, "a", "b");

        assertEquals(List.of("a", "c", "b"), names(merge(heir, rival)));
        assertEquals(List.of("a", "c", "b"), names(merge(rival, heir)));
    }

    @Test
    public void actionsInheritedFromDifferentParentsComeBeforeSortedOnes() {
        NamespaceActionConfigs merged = merge(
                pkg("x", SORT, pkg("p", null, null, "a"), "c"),
                pkg("y", SORT, pkg("q", null, null, "b"), "d"));

        assertEquals(List.of("a", "b", "d", "c"), names(merged));
    }

    @Test
    public void overriddenActionKeepsItsPlace() {
        NamespaceActionConfigs merged = merge(
                pkg("x", null, null, "a", "b"),
                pkg("y", SORT, null, "a", "c"));

        assertEquals(List.of("a", "b", "c"), names(merged));
        assertEquals("y", merged.inMatchOrder().get("a").getClassName());
    }

    @Test
    public void lastPackageWinsADuplicateName() {
        NamespaceActionConfigs merged = merge(
                pkg("x", SORT, null, "a"),
                pkg("y", SORT, null, "a"));

        assertEquals(List.of("a"), names(merged));
        assertEquals("y", merged.inMatchOrder().get("a").getClassName());
    }

    private static NamespaceActionConfigs merge(PackageConfig... packages) {
        NamespaceActionConfigs merged = new NamespaceActionConfigs();
        for (PackageConfig packageConfig : packages) {
            merged.add(packageConfig, UnaryOperator.identity());
        }
        return merged;
    }

    private static List<String> names(NamespaceActionConfigs merged) {
        return List.copyOf(merged.inMatchOrder().keySet());
    }

    private static PackageConfig pkg(String name, Comparator<String> comparator, PackageConfig parent, String... actionNames) {
        PackageConfig.Builder builder = new PackageConfig.Builder(name);
        if (parent != null) {
            builder.addParent(parent);
        }
        for (String actionName : actionNames) {
            builder.addActionConfig(actionName, new ActionConfig.Builder(name, actionName, name).build());
        }
        if (comparator != null) {
            builder.reorderActionConfigs(comparator);
        }
        return builder.build();
    }
}
