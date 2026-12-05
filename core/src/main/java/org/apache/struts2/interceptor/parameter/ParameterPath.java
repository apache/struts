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
package org.apache.struts2.interceptor.parameter;

import ognl.ASTChain;
import ognl.ASTConst;
import ognl.ASTMethod;
import ognl.ASTProperty;
import ognl.Node;
import ognl.OgnlException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.ognl.OgnlUtil;

import static org.apache.commons.lang3.StringUtils.indexOfAny;
import static org.apache.struts2.security.DefaultAcceptedPatternsChecker.NESTING_CHARS;
import static org.apache.struts2.security.DefaultAcceptedPatternsChecker.NESTING_CHARS_STR;

/**
 * The root property and nesting depth of a parameter name, as OGNL parses it.
 * <p>
 * Both are read from the expression tree that OGNL evaluates when the parameter is bound, rather than from the text
 * of the name, so authorization and allowlist priming judge exactly the path that will be walked:
 * <table>
 *   <caption>Examples</caption>
 *   <tr><th>Name</th><th>Root property</th><th>Depth</th></tr>
 *   <tr><td>{@code name}</td><td>{@code name}</td><td>0</td></tr>
 *   <tr><td>{@code user.address.city}</td><td>{@code user}</td><td>2</td></tr>
 *   <tr><td>{@code list[0].name}</td><td>{@code list}</td><td>2</td></tr>
 *   <tr><td>{@code map['key']}</td><td>{@code map}</td><td>1</td></tr>
 *   <tr><td>{@code map['a.b']}</td><td>{@code map}</td><td>1</td></tr>
 *   <tr><td>{@code users(1)}</td><td>{@code users}</td><td>1</td></tr>
 * </table>
 * A method call such as {@code users(1)} counts as one level, as its {@code (} did in the text-based derivation.
 *
 * @since 7.6.0
 */
final class ParameterPath {

    private static final Logger LOG = LogManager.getLogger(ParameterPath.class);

    private final String rootProperty;
    private final long depth;

    private ParameterPath(String rootProperty, long depth) {
        this.rootProperty = rootProperty;
        this.depth = depth;
    }

    /**
     * @return the name of the first property (or method) of the path, never empty
     */
    String getRootProperty() {
        return rootProperty;
    }

    /**
     * @return the number of nesting levels below the root property
     */
    long getDepth() {
        return depth;
    }

    /**
     * Derives the root property and depth of a parameter name from its parsed OGNL expression.
     *
     * @param parameterName the parameter name
     * @param ognlUtil      used to parse the name through the expression cache; if {@code null}, the root property
     *                      and depth are derived from the text of the name, as before 7.6.0
     * @return the path, or {@code null} if the name does not parse, or does not start with a named property or method
     */
    static ParameterPath of(String parameterName, OgnlUtil ognlUtil) {
        if (parameterName == null || parameterName.isEmpty()) {
            return null;
        }
        if (ognlUtil == null) {
            return fromText(parameterName);
        }
        Object tree;
        try {
            tree = ognlUtil.compile(parameterName);
        } catch (OgnlException | RuntimeException e) {
            LOG.debug("Parameter [{}] cannot be parsed as an OGNL expression", parameterName, e);
            return null;
        }
        return tree instanceof Node node ? fromTree(node) : null;
    }

    static ParameterPath fromTree(Node tree) {
        Node first = tree;
        long levelsAfterFirst = 0;
        if (tree instanceof ASTChain) {
            if (tree.jjtGetNumChildren() == 0) {
                return null;
            }
            first = tree.jjtGetChild(0);
            levelsAfterFirst = tree.jjtGetNumChildren() - 1L;
        }

        if (first instanceof ASTMethod method) {
            String methodName = method.getMethodName();
            return methodName == null || methodName.isEmpty() ? null : new ParameterPath(methodName, levelsAfterFirst + 1);
        }
        if (first instanceof ASTProperty property && !property.isIndexedAccess()
                && property.jjtGetNumChildren() == 1 && property.jjtGetChild(0) instanceof ASTConst constant
                && constant.getValue() instanceof String name && !name.isEmpty()) {
            return new ParameterPath(name, levelsAfterFirst);
        }
        // e.g. an expression that starts with an index ("[0].name"), a constant or any other node
        return null;
    }

    private static ParameterPath fromText(String parameterName) {
        long depth = parameterName.codePoints().mapToObj(c -> (char) c).filter(NESTING_CHARS::contains).count();
        int nestingIndex = indexOfAny(parameterName, NESTING_CHARS_STR);
        String rootProperty = nestingIndex == -1 ? parameterName : parameterName.substring(0, nestingIndex);
        return rootProperty.isEmpty() ? null : new ParameterPath(rootProperty, depth);
    }

    @Override
    public String toString() {
        return rootProperty + " (depth " + depth + ")";
    }
}
