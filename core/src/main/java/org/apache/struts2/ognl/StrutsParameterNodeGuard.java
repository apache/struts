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

import ognl.ASTChain;
import ognl.ASTConst;
import ognl.ASTMethod;
import ognl.ASTProperty;
import ognl.Node;

/**
 * The default {@link ParameterNodeGuard}. It admits a property path: a chain of properties, constant indexes such as
 * {@code list[0]} or {@code map['key']}, and methods with a single constant argument such as {@code users(1)}.
 *
 * @since 7.6.0
 */
public class StrutsParameterNodeGuard implements ParameterNodeGuard {

    @Override
    public boolean isAllowed(Node node) {
        if (node instanceof ASTChain || node instanceof ASTConst) {
            return true;
        }
        if (node instanceof ASTProperty || node instanceof ASTMethod) {
            return node.jjtGetNumChildren() == 1 && node.jjtGetChild(0) instanceof ASTConst;
        }
        return false;
    }
}
