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
 * A parameter name with its root property and nesting depth.
 * <p>
 * There are two ways to obtain one, depending on how the value will be bound:
 * <ul>
 *   <li>{@link #parse(String, OgnlUtil)} for names that OGNL evaluates when binding ({@code ParametersInterceptor},
 *   {@code CookieInterceptor}). The root property and depth are read from the expression tree, so authorization judges
 *   exactly the path OGNL walks.</li>
 *   <li>{@link #fromText(String)} for paths that are only a description of where a value goes and are never evaluated by
 *   OGNL, such as the paths the JSON and REST plugins build from request body property names ({@code address.new},
 *   {@code settings.my-key}). The root property is the text before the first nesting character and the depth is the
 *   number of nesting characters, as before 8.0.0.</li>
 * </ul>
 * <table>
 *   <caption>Examples ({@link #parse(String, OgnlUtil)})</caption>
 *   <tr><th>Name</th><th>Root property</th><th>Depth</th></tr>
 *   <tr><td>{@code name}</td><td>{@code name}</td><td>0</td></tr>
 *   <tr><td>{@code user.address.city}</td><td>{@code user}</td><td>2</td></tr>
 *   <tr><td>{@code list[0].name}</td><td>{@code list}</td><td>2</td></tr>
 *   <tr><td>{@code map['key']}</td><td>{@code map}</td><td>1</td></tr>
 *   <tr><td>{@code map['a.b']}</td><td>{@code map}</td><td>1</td></tr>
 *   <tr><td>{@code users(1)}</td><td>{@code users}</td><td>1</td></tr>
 * </table>
 * A method call such as {@code users(1)} or {@code a.b(1)} counts one level for its {@code (}, as in the text-based
 * derivation, so for names without quoted nesting characters both derivations give the same depth.
 *
 * @since 8.0.0
 */
public final class ParameterPath {

    private static final Logger LOG = LogManager.getLogger(ParameterPath.class);

    private final String name;
    private final String rootProperty;
    private final long depth;

    private ParameterPath(String name, String rootProperty, long depth) {
        this.name = name;
        this.rootProperty = rootProperty;
        this.depth = depth;
    }

    /**
     * @return the parameter name this path was derived from
     */
    public String getName() {
        return name;
    }

    /**
     * @return the name of the first property (or method) of the path, never empty
     */
    public String getRootProperty() {
        return rootProperty;
    }

    /**
     * @return the number of nesting levels below the root property
     */
    public long getDepth() {
        return depth;
    }

    /**
     * Derives the root property and depth of a parameter name from its parsed OGNL expression. Use it only for names
     * that OGNL evaluates when the value is bound.
     * <p>
     * Every step of the path must have the shape {@code StrutsParameterNodeGuard} admits when binding: a property or a
     * method with a single constant child. A step that contains a further path, such as {@code settings[a.b.c]},
     * {@code settings.{a.b.c}} or {@code settings.a(b.c.d)}, makes the name unusable as a path, as does any other node.
     *
     * @param parameterName the parameter name
     * @param ognlUtil      used to parse the name through the expression cache; if {@code null}, the path is derived
     *                      from the text of the name, see {@link #fromText(String)}
     * @return the path, or {@code null} if the name does not parse, or does not consist only of named properties,
     * constant subscripts and single-argument method calls
     */
    public static ParameterPath parse(String parameterName, OgnlUtil ognlUtil) {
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
        return tree instanceof Node node ? fromTree(parameterName, node) : null;
    }

    /**
     * Derives the root property and depth of a path from its text: the root property is the text before the first
     * nesting character ({@code .}, {@code [}, {@code (}) and the depth is the number of nesting characters. Use it for
     * paths that are not evaluated by OGNL.
     *
     * @param path the path
     * @return the path, or {@code null} if it is empty or starts with a nesting character
     */
    public static ParameterPath fromText(String path) {
        if (path == null || path.isEmpty()) {
            return null;
        }
        long depth = path.codePoints().mapToObj(c -> (char) c).filter(NESTING_CHARS::contains).count();
        int nestingIndex = indexOfAny(path, NESTING_CHARS_STR);
        String rootProperty = nestingIndex == -1 ? path : path.substring(0, nestingIndex);
        return rootProperty.isEmpty() ? null : new ParameterPath(path, rootProperty, depth);
    }

    static ParameterPath fromTree(String name, Node tree) {
        if (!(tree instanceof ASTChain)) {
            return root(name, tree, 0);
        }
        int steps = tree.jjtGetNumChildren();
        if (steps == 0) {
            return null;
        }
        long methodSteps = 0;
        for (int i = 1; i < steps; i++) {
            Node step = tree.jjtGetChild(i);
            if (!isSimpleStep(step)) {
                return null;
            }
            if (step instanceof ASTMethod) {
                methodSteps++;
            }
        }
        // A method call counts one level more than its position, as its '(' did in the text-based derivation
        return root(name, tree.jjtGetChild(0), steps - 1L + methodSteps);
    }

    private static ParameterPath root(String name, Node first, long levelsAfterFirst) {
        if (first instanceof ASTMethod method && hasAtMostOneConstantChild(method)) {
            String methodName = method.getMethodName();
            return methodName == null || methodName.isEmpty() ? null : new ParameterPath(name, methodName, levelsAfterFirst + 1);
        }
        if (first instanceof ASTProperty property && !property.isIndexedAccess() && hasSingleConstantChild(property)
                && ((ASTConst) property.jjtGetChild(0)).getValue() instanceof String rootName && !rootName.isEmpty()) {
            return new ParameterPath(name, rootName, levelsAfterFirst);
        }
        // e.g. an expression that starts with an index ("[0].name"), a constant, a projection or an evaluation
        return null;
    }

    /**
     * A step after the root: a property ({@code .name}) or subscript ({@code [0]}, {@code ['key']}) with a single
     * constant child, or a method call with at most one constant argument.
     */
    private static boolean isSimpleStep(Node step) {
        if (step instanceof ASTProperty property) {
            return hasSingleConstantChild(property);
        }
        if (step instanceof ASTMethod method) {
            return hasAtMostOneConstantChild(method);
        }
        return false;
    }

    private static boolean hasSingleConstantChild(Node node) {
        return node.jjtGetNumChildren() == 1 && node.jjtGetChild(0) instanceof ASTConst;
    }

    private static boolean hasAtMostOneConstantChild(Node node) {
        return node.jjtGetNumChildren() == 0 || hasSingleConstantChild(node);
    }

    @Override
    public String toString() {
        return name + " (root " + rootProperty + ", depth " + depth + ")";
    }
}
