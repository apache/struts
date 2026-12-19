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

import ognl.NodeGuard;

/**
 * The extension point for restricting which nodes of an OGNL expression may be evaluated. This is the only type
 * an application implements; {@link StrutsNodeGuard} is the default and {@link ContextNodeGuard} is internal.
 * <p>
 * Implement it when a rule cannot be expressed as a list of node types in
 * {@link org.apache.struts2.StrutsConstants#STRUTS_OGNL_EXCLUDED_NODE_TYPES}, for example when it depends on the
 * content of a node. The rule is applied on top of that list and of
 * {@link org.apache.struts2.StrutsConstants#STRUTS_OGNL_GUARD_LEVEL}, which stay in force. Extending
 * {@link ognl.NodeVisitorGuard} gives one method per node type:
 * </p>
 * <pre>
 * public class NoArrayCreationGuard extends NodeVisitorGuard implements OgnlNodeGuard {
 *     &#64;Override
 *     public Boolean visit(ASTCtor node, Void data) {
 *         return !node.isArray();
 *     }
 * }
 * </pre>
 * <p>
 * Select the implementation through {@link org.apache.struts2.StrutsConstants#STRUTS_OGNL_NODE_GUARD}, set to its
 * class name, to the name of a {@code <bean type="org.apache.struts2.ognl.OgnlNodeGuard">} declaration, or to an
 * id known to the object factory.
 * </p>
 * <p>
 * An implementation is a singleton and is called from many threads. OGNL asks it once per parsed expression and
 * remembers the answer, so it must give the same answer for the same node every time: decide from the node, its
 * children and its parents only, never from the request, the user or any other state that changes.
 * </p>
 *
 * @since 7.6.0
 */
public interface OgnlNodeGuard extends NodeGuard {
}
