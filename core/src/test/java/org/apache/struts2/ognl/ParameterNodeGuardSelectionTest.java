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

import ognl.ASTVarRef;
import ognl.Node;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsInternalTestCase;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.ValueStackFactory;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class ParameterNodeGuardSelectionTest extends StrutsInternalTestCase {

    public static class VariableReferenceGuard extends StrutsParameterNodeGuard {
        @Override
        public boolean isAllowed(Node node) {
            return node instanceof ASTVarRef || super.isAllowed(node);
        }
    }

    private ValueStack newStack() {
        return container.getInstance(ValueStackFactory.class).createValueStack();
    }

    private void assertVariableReferenceIsBound() {
        ValueStack stack = newStack();

        stack.setParameter("#foo", "bar");

        assertThat(container.getInstance(ParameterNodeGuard.class)).isInstanceOf(VariableReferenceGuard.class);
        assertThat(stack.getContext()).containsEntry("foo", "bar");
    }

    public void testDefaultGuardIsSelected() {
        assertThat(container.getInstance(ParameterNodeGuard.class)).isInstanceOf(StrutsParameterNodeGuard.class);
    }

    public void testGuardIsSelectedByClassName() {
        initDispatcher(Map.of(StrutsConstants.STRUTS_OGNL_PARAMETER_NODE_GUARD, VariableReferenceGuard.class.getName()));

        assertVariableReferenceIsBound();
    }

    public void testGuardIsSelectedByBeanName() {
        initDispatcher(Map.of(
                "config", "struts-default.xml,struts-plugin.xml,org/apache/struts2/ognl/struts-parameter-node-guard-bean.xml",
                StrutsConstants.STRUTS_OGNL_PARAMETER_NODE_GUARD, "variableReference"));

        assertVariableReferenceIsBound();
    }
}
