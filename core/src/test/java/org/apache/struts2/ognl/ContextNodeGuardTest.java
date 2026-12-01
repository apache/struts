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

import ognl.ASTSubtract;
import ognl.Node;
import ognl.Ognl;
import org.apache.struts2.config.ConfigurationException;
import org.junit.Before;
import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class ContextNodeGuardTest {

    private ContextNodeGuard guard;

    @Before
    public void setUp() {
        guard = new ContextNodeGuard(new StrutsNodeGuard());
    }

    private static Node parse(String expr) throws Exception {
        return (Node) Ognl.parseExpression(expr);
    }

    @Test
    public void allowsEveryNodeWhenNotConfigured() throws Exception {
        assertThat(guard.isAllowed(parse("1+1"))).isTrue();
    }

    @Test
    public void refusesExcludedNodeType() throws Exception {
        guard.useExcludedNodeTypes("ognl.ASTAdd");

        assertThat(guard.isAllowed(parse("1+1"))).isFalse();
        assertThat(guard.isAllowed(parse("1-1"))).isTrue();
    }

    @Test
    public void matchesTheExactNodeClassOnly() throws Exception {
        guard.useExcludedNodeTypes("ognl.ASTVarRef");

        assertThat(guard.isAllowed(parse("#foo"))).isFalse();
        assertThat(guard.isAllowed(parse("#root"))).isTrue();
    }

    @Test
    public void accumulatesExcludedNodeTypes() throws Exception {
        guard.useExcludedNodeTypes("ognl.ASTAdd");
        guard.useExcludedNodeTypes("ognl.ASTSubtract");

        assertThat(guard.isAllowed(parse("1+1"))).isFalse();
        assertThat(guard.isAllowed(parse("1-1"))).isFalse();
    }

    @Test
    public void asksTheOgnlNodeGuardAboutNodesThatAreNotExcluded() throws Exception {
        ContextNodeGuard noSubtraction = new ContextNodeGuard(node -> !(node instanceof ASTSubtract));
        noSubtraction.useExcludedNodeTypes("ognl.ASTAdd");

        assertThat(noSubtraction.isAllowed(parse("1+1"))).isFalse();
        assertThat(noSubtraction.isAllowed(parse("1-1"))).isFalse();
        assertThat(noSubtraction.isAllowed(parse("1*1"))).isTrue();
    }

    @Test
    public void rejectsUnknownClass() {
        assertThatThrownBy(() -> guard.useExcludedNodeTypes("ognl.Kusal"))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("does not exist or cannot be loaded");
    }

    @Test
    public void rejectsClassThatIsNotANode() {
        assertThatThrownBy(() -> guard.useExcludedNodeTypes("ognl.ElementsAccessor"))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("is not a subclass of ognl.Node");
    }
}
