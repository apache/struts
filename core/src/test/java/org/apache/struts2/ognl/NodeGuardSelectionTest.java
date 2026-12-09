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

import ognl.ASTCtor;
import ognl.NodeNotAllowedException;
import ognl.NodeVisitorGuard;
import ognl.Ognl;
import ognl.OgnlContext;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsInternalTestCase;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.ValueStackFactory;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class NodeGuardSelectionTest extends StrutsInternalTestCase {

    /**
     * Not migrated to the shipped allowlist setting yet (WW-5662): this test evaluates object-creating expressions on
     * JDK types that the allowlist rejects before the node guard is reached.
     */
    @Override
    protected boolean isAllowlistEnabled() {
        return false;
    }

    public static class NoArrayCreationGuard extends NodeVisitorGuard implements OgnlNodeGuard {
        @Override
        public Boolean visit(ASTCtor node, Void data) {
            return !node.isArray();
        }
    }

    private ValueStack newStack() {
        return container.getInstance(ValueStackFactory.class).createValueStack();
    }

    private void assertArrayCreationIsRefusedAndConstructorIsNot() throws Exception {
        ValueStack stack = newStack();
        OgnlContext context = (OgnlContext) stack.getContext();

        assertThat(container.getInstance(OgnlNodeGuard.class)).isInstanceOf(NoArrayCreationGuard.class);
        assertThat(Ognl.getValue(Ognl.parseExpression("new java.util.ArrayList()"), context, stack.getRoot())).isNotNull();
        Object arrayCreation = Ognl.parseExpression("new int[1]");
        assertThatThrownBy(() -> Ognl.getValue(arrayCreation, context, stack.getRoot()))
                .isInstanceOf(NodeNotAllowedException.class);
        assertThat(stack.findValue("new int[1]")).isNull();
    }

    public void testDefaultGuardAllowsArrayCreation() {
        assertThat(container.getInstance(OgnlNodeGuard.class)).isInstanceOf(StrutsNodeGuard.class);
        assertThat(newStack().findValue("new int[1]")).isNotNull();
    }

    public void testGuardIsSelectedByClassName() throws Exception {
        initDispatcher(Map.of(StrutsConstants.STRUTS_OGNL_NODE_GUARD, NoArrayCreationGuard.class.getName()));

        assertArrayCreationIsRefusedAndConstructorIsNot();
    }

    public void testGuardIsSelectedByBeanName() throws Exception {
        initDispatcher(Map.of(
                "config", "struts-default.xml,struts-plugin.xml,org/apache/struts2/ognl/struts-node-guard-bean.xml",
                StrutsConstants.STRUTS_OGNL_NODE_GUARD, "noArrayCreation"));

        assertArrayCreationIsRefusedAndConstructorIsNot();
    }

    public void testExcludedNodeTypesStillApplyWithASelectedGuard() throws Exception {
        initDispatcher(Map.of(
                StrutsConstants.STRUTS_OGNL_NODE_GUARD, NoArrayCreationGuard.class.getName(),
                StrutsConstants.STRUTS_OGNL_EXCLUDED_NODE_TYPES, "ognl.ASTAdd"));
        ValueStack stack = newStack();
        Object addition = Ognl.parseExpression("1+1");

        assertThatThrownBy(() -> Ognl.getValue(addition, (OgnlContext) stack.getContext(), stack.getRoot()))
                .isInstanceOf(NodeNotAllowedException.class);
        assertArrayCreationIsRefusedAndConstructorIsNot();
    }
}
