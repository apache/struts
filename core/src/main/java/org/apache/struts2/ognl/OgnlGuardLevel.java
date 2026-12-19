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

import ognl.ASTAssign;
import ognl.ASTCtor;
import ognl.ASTStaticMethod;
import ognl.Node;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.config.ConfigurationException;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A named set of OGNL node types refused in every expression, selected with
 * {@link StrutsConstants#STRUTS_OGNL_GUARD_LEVEL} and added to
 * {@link StrutsConstants#STRUTS_OGNL_EXCLUDED_NODE_TYPES}. The node types of a level stay the same within a major
 * version.
 *
 * @since 7.6.0
 */
public enum OgnlGuardLevel {

    /**
     * Refuses nothing.
     */
    COMPATIBLE(Set.of()),

    /**
     * Refuses constructor calls, array creation included, assignments and static method calls.
     */
    HARDENED(Set.of(ASTCtor.class, ASTAssign.class, ASTStaticMethod.class));

    private final Set<Class<? extends Node>> refusedNodeTypes;

    OgnlGuardLevel(Set<Class<? extends Node>> refusedNodeTypes) {
        this.refusedNodeTypes = refusedNodeTypes;
    }

    public boolean refuses(Node node) {
        return refusedNodeTypes.contains(node.getClass());
    }

    public String configuredName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static OgnlGuardLevel of(String configuredName) {
        String wanted = configuredName.trim();
        return Arrays.stream(values())
                .filter(level -> level.configuredName().equals(wanted))
                .findFirst()
                .orElseThrow(() -> new ConfigurationException("Guard level [" + wanted + "] is not one of: "
                        + Arrays.stream(values()).map(OgnlGuardLevel::configuredName).collect(Collectors.joining(", "))));
    }
}
