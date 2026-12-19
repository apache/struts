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

import ognl.NodeNotAllowedException;
import ognl.Ognl;
import ognl.OgnlContext;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.XWorkTestCase;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.ValueStackFactory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class NodeGuardWiringTest extends XWorkTestCase {

    private ValueStack newStack() {
        return container.getInstance(ValueStackFactory.class).createValueStack();
    }

    public void testDefaultOgnlNodeGuardIsStrutsNodeGuard() {
        assertThat(container.getInstance(OgnlNodeGuard.class)).isInstanceOf(StrutsNodeGuard.class);
    }

    public void testContextNodeGuardIsASingleton() {
        assertThat(container.getInstance(ContextNodeGuard.class)).isSameAs(container.getInstance(ContextNodeGuard.class));
    }

    public void testValueStackContextCarriesTheContainerGuard() {
        OgnlContext context = (OgnlContext) newStack().getContext();

        assertThat(context.getNodeGuard()).isSameAs(container.getInstance(ContextNodeGuard.class));
    }

    public void testCopiedValueStackContextCarriesTheContainerGuard() {
        ValueStack copy = container.getInstance(ValueStackFactory.class).createValueStack(newStack());

        assertThat(((OgnlContext) copy.getContext()).getNodeGuard()).isSameAs(container.getInstance(ContextNodeGuard.class));
    }

    public void testDeserializedValueStackContextCarriesTheContainerGuard() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(newStack());
        }

        ValueStack restored;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            restored = (ValueStack) in.readObject();
        }

        assertThat(((OgnlContext) restored.getContext()).getNodeGuard()).isSameAs(container.getInstance(ContextNodeGuard.class));
    }

    public void testOgnlUtilContextCarriesTheContainerGuard() {
        OgnlContext context = container.getInstance(OgnlUtil.class).createDefaultContext(new Object());

        assertThat(context.getNodeGuard()).isSameAs(container.getInstance(ContextNodeGuard.class));
    }

    public void testNothingIsRefusedByDefault() throws Exception {
        ValueStack stack = newStack();

        Object value = Ognl.getValue(Ognl.parseExpression("1+1"), (OgnlContext) stack.getContext(), stack.getRoot());

        assertThat(value).isEqualTo(2);
    }

    public void testExcludedNodeTypeIsRefusedForATreeParsedOutsideOgnlUtil() throws Exception {
        loadButSet(Map.of(StrutsConstants.STRUTS_OGNL_EXCLUDED_NODE_TYPES, "ognl.ASTAdd"));
        ValueStack stack = newStack();
        Object tree = Ognl.parseExpression("1+1");

        assertThatThrownBy(() -> Ognl.getValue(tree, (OgnlContext) stack.getContext(), stack.getRoot()))
                .isInstanceOf(NodeNotAllowedException.class);
    }

    public void testExcludedNodeTypeIsRefusedInOgnlUtilContext() throws Exception {
        loadButSet(Map.of(StrutsConstants.STRUTS_OGNL_EXCLUDED_NODE_TYPES, "ognl.ASTAdd"));
        Object root = new Object();
        OgnlContext context = container.getInstance(OgnlUtil.class).createDefaultContext(root);
        Object tree = Ognl.parseExpression("1+1");

        assertThatThrownBy(() -> Ognl.getValue(tree, context, root))
                .isInstanceOf(NodeNotAllowedException.class);
    }

    public void testConstructorCallIsEvaluatedAtTheDefaultGuardLevel() {
        assertThat(newStack().findValue("new java.util.ArrayList()")).isInstanceOf(ArrayList.class);
    }

    public void testHardenedGuardLevelRefusesAConstructorCall() throws Exception {
        loadButSet(Map.of(StrutsConstants.STRUTS_OGNL_GUARD_LEVEL, "hardened"));
        ValueStack stack = newStack();
        Object tree = Ognl.parseExpression("new java.util.ArrayList()");

        assertThatThrownBy(() -> Ognl.getValue(tree, (OgnlContext) stack.getContext(), stack.getRoot()))
                .isInstanceOf(NodeNotAllowedException.class);
    }

    public void testReportedGuardLevelEvaluatesAConstructorCall() {
        loadButSet(Map.of(StrutsConstants.STRUTS_OGNL_GUARD_LEVEL, "hardened",
                StrutsConstants.STRUTS_OGNL_GUARD_LEVEL_REPORT, "true"));

        assertThat(newStack().findValue("new java.util.ArrayList()")).isInstanceOf(ArrayList.class);
    }
}
