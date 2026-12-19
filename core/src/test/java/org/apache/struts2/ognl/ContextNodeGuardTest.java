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

import ognl.ASTConst;
import ognl.ASTCtor;
import ognl.ASTSubtract;
import ognl.Node;
import ognl.Ognl;
import org.apache.logging.log4j.Level;
import org.apache.struts2.config.ConfigurationException;
import org.apache.struts2.test.LogCapture;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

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

    private void askAboutEveryNode(Node node) {
        guard.isAllowed(node);
        for (int i = 0; i < node.jjtGetNumChildren(); i++) {
            askAboutEveryNode(node.jjtGetChild(i));
        }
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

    @Test
    public void refusesWhatTheGuardLevelRefuses() throws Exception {
        guard.useGuardLevel("hardened");

        assertThat(guard.isAllowed(parse("new java.util.ArrayList()"))).isFalse();
        assertThat(guard.isAllowed(parse("1+1"))).isTrue();
    }

    @Test
    public void doesNotAskTheOgnlNodeGuardAboutANodeTheGuardLevelRefuses() throws Exception {
        List<Node> asked = new ArrayList<>();
        guard = new ContextNodeGuard(asked::add);
        guard.useGuardLevel("hardened");

        guard.isAllowed(parse("new java.util.ArrayList()"));

        assertThat(asked).isEmpty();
    }

    @Test
    public void addsTheGuardLevelToTheExcludedNodeTypes() throws Exception {
        guard.useExcludedNodeTypes("ognl.ASTAdd");
        guard.useGuardLevel("hardened");

        assertThat(guard.isAllowed(parse("1+1"))).isFalse();
        assertThat(guard.isAllowed(parse("new java.util.ArrayList()"))).isFalse();
        assertThat(guard.isAllowed(parse("1-1"))).isTrue();
    }

    @Test
    public void rejectsUnknownGuardLevel() {
        assertThatThrownBy(() -> guard.useGuardLevel("strict"))
                .isInstanceOf(ConfigurationException.class);
    }

    @Test
    public void reportAllowsWhatTheGuardLevelRefusesAndLogsIt() throws Exception {
        guard.useGuardLevel("hardened");
        guard.useGuardLevelReport("true");
        Node constructorCall = parse("names.contains(new java.lang.String('a'))").jjtGetChild(1).jjtGetChild(0);

        try (LogCapture log = new LogCapture(ContextNodeGuard.class, Level.WARN)) {
            assertThat(guard.isAllowed(constructorCall)).isTrue();

            assertThat(log.messages(Level.WARN)).singleElement().asString()
                    .contains("ognl.ASTCtor")
                    .contains("names.contains(new java.lang.String('a'))")
                    .contains("hardened");
        }
    }

    @Test
    public void reportLogsNothingForAnExpressionTheGuardLevelAllows() throws Exception {
        guard.useGuardLevel("hardened");
        guard.useGuardLevelReport("true");

        try (LogCapture log = new LogCapture(ContextNodeGuard.class, Level.WARN)) {
            assertThat(guard.isAllowed(parse("1+1"))).isTrue();

            assertThat(log.messages()).isEmpty();
        }
    }

    @Test
    public void reportLogsAnExpressionOnceHoweverManyNodesTheGuardLevelRefuses() throws Exception {
        guard.useGuardLevel("hardened");
        guard.useGuardLevelReport("true");

        try (LogCapture log = new LogCapture(ContextNodeGuard.class, Level.WARN)) {
            askAboutEveryNode(parse("#made = new java.util.ArrayList(new java.util.HashSet())"));

            assertThat(log.messages(Level.WARN)).singleElement().asString()
                    .contains("ognl.ASTAssign")
                    .contains("ognl.ASTCtor");
        }
    }

    @Test
    public void reportReplacesControlCharactersOfTheExpression() throws Exception {
        guard.useGuardLevel("hardened");
        guard.useGuardLevelReport("true");

        try (LogCapture log = new LogCapture(ContextNodeGuard.class, Level.WARN)) {
            guard.isAllowed(parse("new java.lang.String('a\nb\u001b[31mc\u2028d')"));

            assertThat(log.messages(Level.WARN)).singleElement().asString()
                    .doesNotContain("\n")
                    .doesNotContain("\u001b")
                    .doesNotContain("\u2028");
        }
    }

    @Test
    public void reportCutsALongExpressionShortAndGivesItsLength() throws Exception {
        guard.useGuardLevel("hardened");
        guard.useGuardLevelReport("true");
        Node longExpression = parse("new java.lang.String('a')");
        ((ASTConst) longExpression.jjtGetChild(0)).setValue("a".repeat(2000));

        try (LogCapture log = new LogCapture(ContextNodeGuard.class, Level.WARN)) {
            guard.isAllowed(longExpression);

            assertThat(log.messages(Level.WARN)).singleElement().asString()
                    .hasSizeLessThan(500)
                    .contains(longExpression.toString().length() + " characters");
        }
    }

    @Test
    public void reportLogsNothingForAnExpressionAnExcludedNodeTypeRefuses() throws Exception {
        guard.useExcludedNodeTypes("ognl.ASTAdd");
        guard.useGuardLevel("hardened");
        guard.useGuardLevelReport("true");

        try (LogCapture log = new LogCapture(ContextNodeGuard.class, Level.WARN)) {
            askAboutEveryNode(parse("#sum = 1 + 1"));

            assertThat(log.messages()).isEmpty();
        }
    }

    @Test
    public void reportLogsNothingForAnExpressionTheOgnlNodeGuardRefuses() throws Exception {
        guard = new ContextNodeGuard(node -> !(node instanceof ASTSubtract));
        guard.useGuardLevel("hardened");
        guard.useGuardLevelReport("true");

        try (LogCapture log = new LogCapture(ContextNodeGuard.class, Level.WARN)) {
            askAboutEveryNode(parse("#difference = 1 - 1"));

            assertThat(log.messages()).isEmpty();
        }
    }

    @Test
    public void reportStillRefusesExcludedNodeTypes() throws Exception {
        guard.useExcludedNodeTypes("ognl.ASTCtor");
        guard.useGuardLevel("hardened");
        guard.useGuardLevelReport("true");

        assertThat(guard.isAllowed(parse("new java.util.ArrayList()"))).isFalse();
    }

    @Test
    public void reportStillAsksTheOgnlNodeGuard() throws Exception {
        ContextNodeGuard noConstructors = new ContextNodeGuard(node -> !(node instanceof ASTCtor));
        noConstructors.useGuardLevel("hardened");
        noConstructors.useGuardLevelReport("true");

        assertThat(noConstructors.isAllowed(parse("new java.util.ArrayList()"))).isFalse();
    }
}
