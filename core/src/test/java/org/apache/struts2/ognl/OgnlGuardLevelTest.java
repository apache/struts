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

import ognl.Node;
import ognl.Ognl;
import org.apache.struts2.config.ConfigurationException;
import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class OgnlGuardLevelTest {

    private static final String CONSTRUCTOR_CALL = "new java.util.ArrayList()";
    private static final String ARRAY_CREATION = "new int[2]";
    private static final String ASSIGNMENT = "#count = 1";
    private static final String STATIC_METHOD_CALL = "@java.lang.Math@abs(1)";

    private static Node parse(String expr) throws Exception {
        return (Node) Ognl.parseExpression(expr);
    }

    @Test
    public void compatibleRefusesNothing() throws Exception {
        for (String expr : new String[]{CONSTRUCTOR_CALL, ARRAY_CREATION, ASSIGNMENT, STATIC_METHOD_CALL}) {
            assertThat(OgnlGuardLevel.COMPATIBLE.refuses(parse(expr))).as(expr).isFalse();
        }
    }

    @Test
    public void hardenedRefusesConstructorCallsAssignmentsAndStaticMethodCalls() throws Exception {
        for (String expr : new String[]{CONSTRUCTOR_CALL, ARRAY_CREATION, ASSIGNMENT, STATIC_METHOD_CALL}) {
            assertThat(OgnlGuardLevel.HARDENED.refuses(parse(expr))).as(expr).isTrue();
        }
    }

    @Test
    public void hardenedAdmitsReadsCallsLiteralsOperatorsAndStaticFields() throws Exception {
        for (String expr : new String[]{"user.name", "getText('key')", "{1, 2}", "#{'key': 1}", "1 + 1", "#attr",
                "@java.lang.Math@PI"}) {
            assertThat(OgnlGuardLevel.HARDENED.refuses(parse(expr))).as(expr).isFalse();
        }
    }

    @Test
    public void isSelectedByItsLowerCaseName() {
        assertThat(OgnlGuardLevel.of("compatible")).isSameAs(OgnlGuardLevel.COMPATIBLE);
        assertThat(OgnlGuardLevel.of(" hardened ")).isSameAs(OgnlGuardLevel.HARDENED);
    }

    @Test
    public void rejectsUnknownName() {
        assertThatThrownBy(() -> OgnlGuardLevel.of("strict"))
                .isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("strict")
                .hasMessageContaining("compatible, hardened");
    }
}
