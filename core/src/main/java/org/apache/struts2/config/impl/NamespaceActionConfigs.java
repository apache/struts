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

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Collects the actions of all packages sharing a namespace and lists them in match order: actions in declaration
 * order first, then the own actions of packages with a {@link PackageConfig#getActionNameComparator() comparator},
 * sorted together across those packages.
 *
 * @since 7.6.0
 */
final class NamespaceActionConfigs {

    private final Map<String, ActionConfig> configs = new LinkedHashMap<>();
    private final Set<String> declaredNames = new LinkedHashSet<>();
    private final Map<Comparator<String>, Set<String>> sortedNames = new LinkedHashMap<>();

    void add(PackageConfig packageConfig, UnaryOperator<ActionConfig> toFullConfig) {
        packageConfig.getAllActionConfigs().forEach((name, config) -> {
            namesOrderedWith(comparatorFor(packageConfig, name)).add(name);
            configs.put(name, toFullConfig.apply(config));
        });
    }

    Map<String, ActionConfig> inMatchOrder() {
        Set<String> names = new LinkedHashSet<>(declaredNames);
        sortedNames.forEach((comparator, unsorted) -> unsorted.stream().sorted(comparator).forEach(names::add));

        Map<String, ActionConfig> ordered = new LinkedHashMap<>();
        names.forEach(name -> ordered.put(name, configs.get(name)));
        return ordered;
    }

    private Set<String> namesOrderedWith(Optional<Comparator<String>> comparator) {
        return comparator
                .map(key -> sortedNames.computeIfAbsent(key, unused -> new LinkedHashSet<>()))
                .orElse(declaredNames);
    }

    private static Optional<Comparator<String>> comparatorFor(PackageConfig packageConfig, String actionName) {
        return isInherited(packageConfig, actionName) ? Optional.empty() : packageConfig.getActionNameComparator();
    }

    private static boolean isInherited(PackageConfig packageConfig, String actionName) {
        return packageConfig.getParents().stream()
                .anyMatch(parent -> parent.getAllActionConfigs().containsKey(actionName));
    }
}
