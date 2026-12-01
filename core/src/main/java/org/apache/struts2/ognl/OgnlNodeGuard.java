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
 * Decides which nodes of an OGNL expression may be evaluated, on top of
 * {@link org.apache.struts2.StrutsConstants#STRUTS_OGNL_EXCLUDED_NODE_TYPES}, which always applies. The
 * implementation is selected through {@link org.apache.struts2.StrutsConstants#STRUTS_OGNL_NODE_GUARD}; it may
 * extend {@link ognl.NodeVisitorGuard} to decide per node type.
 *
 * @since 7.6.0
 */
public interface OgnlNodeGuard extends NodeGuard {
}
