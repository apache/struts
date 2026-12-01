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
import ognl.OgnlException;
import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class StrutsParameterNodeGuardTest {

    private final StrutsParameterNodeGuard guard = new StrutsParameterNodeGuard();

    private boolean isAllowed(String name) throws OgnlException {
        return isAllowed((Node) Ognl.parseExpression(name));
    }

    private boolean isAllowed(Node node) {
        if (!guard.isAllowed(node)) {
            return false;
        }
        for (int i = 0; i < node.jjtGetNumChildren(); i++) {
            if (!isAllowed(node.jjtGetChild(i))) {
                return false;
            }
        }
        return true;
    }

    @Test
    public void allowsTheNamesFromTheTicket() throws Exception {
        assertThat(isAllowed("name")).isTrue();
        assertThat(isAllowed("user.name")).isTrue();
        assertThat(isAllowed("list[0]")).isTrue();
        assertThat(isAllowed("map['key']")).isTrue();
        assertThat(isAllowed("users(1)")).isTrue();
    }

    @Test
    public void allowsAMixedPropertyPath() throws Exception {
        assertThat(isAllowed("a.b[0].c['k'].d(2)")).isTrue();
        assertThat(isAllowed("users('a')")).isTrue();
    }

    @Test
    public void allowsTheHarderShapesOfTheDefaultAcceptedPattern() throws Exception {
        assertThat(isAllowed("map['a-b']")).isTrue();
        assertThat(isAllowed("map['中文']")).isTrue();
        assertThat(isAllowed("map['中-文'].x")).isTrue();
        assertThat(isAllowed("a[0][1].b")).isTrue();
        assertThat(isAllowed("x.users('y').z")).isTrue();
    }

    @Test
    public void refusesAVariableReference() throws Exception {
        assertThat(isAllowed("#attr.x")).isFalse();
        assertThat(isAllowed("#this")).isFalse();
    }

    @Test
    public void refusesAnIndexThatIsNotAConstant() throws Exception {
        assertThat(isAllowed("list[a]")).isFalse();
        assertThat(isAllowed("map[#key]")).isFalse();
    }

    @Test
    public void refusesAMethodWithoutExactlyOneConstantArgument() throws Exception {
        assertThat(isAllowed("foo()")).isFalse();
        assertThat(isAllowed("foo(1,2)")).isFalse();
        assertThat(isAllowed("foo(bar)")).isFalse();
    }

    @Test
    public void refusesOtherExpressionShapes() throws Exception {
        assertThat(isAllowed("@java.lang.System@out")).isFalse();
        assertThat(isAllowed("new java.util.ArrayList()")).isFalse();
        assertThat(isAllowed("list.{name}")).isFalse();
        assertThat(isAllowed("(name)(0)")).isFalse();
    }
}
