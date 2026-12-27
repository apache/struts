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
package org.apache.struts2.ognl;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static java.util.Collections.emptySet;
import static java.util.Collections.unmodifiableSet;

/**
 * Allows registration of classes that should be allowed to be used in OGNL expressions, using a key to identify the
 * source of the allowlist.
 *
 * @since 6.4.0
 */
public class ProviderAllowlist {

    private final Map<Object, Set<Class<?>>> allowlistMap = new HashMap<>();
    private volatile Set<Class<?>> allowlistClasses = emptySet();

    public synchronized void registerAllowlist(Object key, Set<Class<?>> allowlist) {
        Set<Class<?>> copy = new HashSet<>(allowlist);
        if (copy.equals(allowlistMap.get(key))) {
            return;
        }
        allowlistMap.put(key, copy);
        reconstructAllowlist();
    }

    public synchronized void clearAllowlist(Object key) {
        if (allowlistMap.remove(key) == null) {
            return;
        }
        reconstructAllowlist();
    }

    public Set<Class<?>> getProviderAllowlist() {
        return allowlistClasses;
    }

    private void reconstructAllowlist() {
        Set<Class<?>> reconstructed = new HashSet<>();
        for (Set<Class<?>> classes : allowlistMap.values()) {
            reconstructed.addAll(classes);
        }
        allowlistClasses = reconstructed.isEmpty() ? emptySet() : unmodifiableSet(reconstructed);
    }
}
