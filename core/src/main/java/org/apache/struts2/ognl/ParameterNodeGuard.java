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
 * Decides which nodes may appear in a request parameter or cookie name before it is bound through
 * {@link org.apache.struts2.util.ValueStack#setParameter(String, Object)}. Every node of the parsed name is checked,
 * before any of it is evaluated. {@link StrutsParameterNodeGuard} is the default and admits the property paths that
 * the default accepted-names pattern produces; an application that widens that pattern has to supply a guard that
 * admits the same shapes, selected with {@link org.apache.struts2.StrutsConstants#STRUTS_OGNL_PARAMETER_NODE_GUARD}.
 *
 * @since 7.6.0
 */
public interface ParameterNodeGuard extends NodeGuard {
}
