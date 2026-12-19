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

import ognl.Node;
import ognl.NodeGuard;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.config.ConfigurationException;
import org.apache.struts2.inject.Inject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static java.util.Collections.emptySet;
import static java.util.Collections.unmodifiableSet;
import static org.apache.struts2.util.TextParseUtil.commaDelimitedStringToSet;

/**
 * Internal to the framework, not an extension point: an application implements {@link OgnlNodeGuard} instead.
 * <p>
 * This is the {@link NodeGuard} Struts installs on the {@link ognl.OgnlContext} of the value stack and of
 * {@link OgnlUtil}. It refuses the node types listed in {@link StrutsConstants#STRUTS_OGNL_EXCLUDED_NODE_TYPES},
 * where a node matches only when it is an instance of exactly a listed class, and the node types of the
 * {@link OgnlGuardLevel} selected with {@link StrutsConstants#STRUTS_OGNL_GUARD_LEVEL}, and asks the selected
 * {@link OgnlNodeGuard} about every other node. With {@link StrutsConstants#STRUTS_OGNL_GUARD_LEVEL_REPORT} on, an
 * expression only the level refuses is logged and allowed.
 * </p>
 *
 * @since 7.6.0
 */
public class ContextNodeGuard implements NodeGuard {

    private static final Logger LOG = LogManager.getLogger(ContextNodeGuard.class);
    private static final Pattern NOT_PRINTABLE = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]");
    private static final int REPORTED_EXPRESSION_LENGTH = 200;

    private final OgnlNodeGuard ognlNodeGuard;
    private Set<Class<?>> excludedNodeTypes = emptySet();
    private OgnlGuardLevel guardLevel = OgnlGuardLevel.COMPATIBLE;
    private boolean guardLevelReport;

    @Inject
    public ContextNodeGuard(OgnlNodeGuard ognlNodeGuard) {
        this.ognlNodeGuard = ognlNodeGuard;
    }

    @Inject(value = StrutsConstants.STRUTS_OGNL_EXCLUDED_NODE_TYPES, required = false)
    public void useExcludedNodeTypes(String excludedNodeTypes) {
        Set<Class<?>> merged = new HashSet<>(this.excludedNodeTypes);
        for (String nodeType : commaDelimitedStringToSet(excludedNodeTypes)) {
            merged.add(toNodeClass(nodeType));
        }
        this.excludedNodeTypes = unmodifiableSet(merged);
    }

    @Inject(value = StrutsConstants.STRUTS_OGNL_GUARD_LEVEL, required = false)
    public void useGuardLevel(String guardLevel) {
        this.guardLevel = OgnlGuardLevel.of(guardLevel);
    }

    @Inject(value = StrutsConstants.STRUTS_OGNL_GUARD_LEVEL_REPORT, required = false)
    public void useGuardLevelReport(String guardLevelReport) {
        this.guardLevelReport = BooleanUtils.toBoolean(guardLevelReport);
    }

    private static Class<?> toNodeClass(String nodeType) {
        Class<?> nodeClass;
        try {
            nodeClass = Class.forName(nodeType);
        } catch (ClassNotFoundException e) {
            throw new ConfigurationException("Excluded node type [" + nodeType + "] does not exist or cannot be loaded");
        }
        if (!Node.class.isAssignableFrom(nodeClass)) {
            throw new ConfigurationException("Excluded node type [" + nodeType + "] is not a subclass of " + Node.class.getName());
        }
        return nodeClass;
    }

    @Override
    public boolean isAllowed(Node node) {
        if (excludedNodeTypes.contains(node.getClass())) {
            return false;
        }
        boolean refusedByGuardLevel = guardLevel.refuses(node);
        if (refusedByGuardLevel && !guardLevelReport || !ognlNodeGuard.isAllowed(node)) {
            return false;
        }
        if (refusedByGuardLevel) {
            report(node);
        }
        return true;
    }

    private boolean isRefusedWhateverTheGuardLevel(Node node) {
        return excludedNodeTypes.contains(node.getClass()) || !ognlNodeGuard.isAllowed(node);
    }

    private void report(Node node) {
        Node expression = expressionOf(node);
        List<Node> refused = new ArrayList<>();
        if (!collectRefusedByGuardLevel(expression, refused) || refused.get(0) != node || !LOG.isWarnEnabled()) {
            return;
        }
        String text = String.valueOf(expression);
        LOG.warn("Expression [{}] of {} characters uses node types {}, which guard level [{}] refuses",
                printable(text), text.length(),
                refused.stream().map(each -> each.getClass().getName()).collect(Collectors.toCollection(TreeSet::new)),
                guardLevel.configuredName());
    }

    /**
     * @return false when the expression is refused whatever the guard level, so there is nothing to report
     */
    private boolean collectRefusedByGuardLevel(Node node, List<Node> refused) {
        if (isRefusedWhateverTheGuardLevel(node)) {
            return false;
        }
        if (guardLevel.refuses(node)) {
            refused.add(node);
        }
        for (int i = 0; i < node.jjtGetNumChildren(); i++) {
            if (!collectRefusedByGuardLevel(node.jjtGetChild(i), refused)) {
                return false;
            }
        }
        return true;
    }

    private static String printable(String text) {
        String withoutControlCharacters = NOT_PRINTABLE.matcher(text).replaceAll(" ");
        return StringUtils.abbreviate(StringUtils.normalizeSpace(withoutControlCharacters), REPORTED_EXPRESSION_LENGTH);
    }

    private static Node expressionOf(Node node) {
        Node top = node;
        while (top.jjtGetParent() != null) {
            top = top.jjtGetParent();
        }
        return top;
    }
}
