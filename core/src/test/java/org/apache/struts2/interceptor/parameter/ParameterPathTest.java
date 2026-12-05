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
package org.apache.struts2.interceptor.parameter;

import org.apache.struts2.ognl.DefaultOgnlBeanInfoCacheFactory;
import org.apache.struts2.ognl.DefaultOgnlExpressionCacheFactory;
import org.apache.struts2.ognl.OgnlUtil;
import org.apache.struts2.ognl.StrutsOgnlGuard;
import org.junit.Before;
import org.junit.Test;

import static org.apache.struts2.ognl.OgnlCacheFactory.CacheType.LRU;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link ParameterPath} (WW-5884).
 */
public class ParameterPathTest {

    private OgnlUtil ognlUtil;

    @Before
    public void setUp() {
        ognlUtil = new OgnlUtil(
                new DefaultOgnlExpressionCacheFactory<>(String.valueOf(1000), LRU.toString()),
                new DefaultOgnlBeanInfoCacheFactory<>(String.valueOf(1000), LRU.toString()),
                new StrutsOgnlGuard());
    }

    @Test
    public void examplesFromTheTicket() {
        assertPath("name", "name", 0);
        assertPath("user.address.city", "user", 2);
        assertPath("list[0].name", "list", 2);
        assertPath("map['key']", "map", 1);
        assertPath("users(1)", "users", 1);
    }

    @Test
    public void agreesWithTheTextForNamesWithoutQuotedNestingCharacters() {
        for (String name : new String[]{"name", "a.b", "a.b.c.d", "list[0]", "list[0].name", "map['key'].value",
                "users(1).name", "Name", "a_b.c1"}) {
            ParameterPath fromTree = ParameterPath.of(name, ognlUtil);
            ParameterPath fromText = ParameterPath.of(name, null);
            assertThat(fromTree).as(name).isNotNull();
            assertThat(fromTree.getRootProperty()).as(name).isEqualTo(fromText.getRootProperty());
            assertThat(fromTree.getDepth()).as(name).isEqualTo(fromText.getDepth());
        }
    }

    @Test
    public void nestingCharactersInsideAQuotedKeyDoNotCount() {
        // The text-based derivation counted the '.' inside the key as a level, OGNL does not
        assertPath("map['a.b']", "map", 1);
        assertThat(ParameterPath.of("map['a.b']", null).getDepth()).isEqualTo(2);

        assertPath("map['a[0]'].value", "map", 2);
        assertPath("map['f(x)']", "map", 1);
    }

    @Test
    public void pathWithoutANamedRootIsRejected() {
        assertThat(ParameterPath.of("[0].name", ognlUtil)).isNull();
        assertThat(ParameterPath.of("['key']", ognlUtil)).isNull();
        assertThat(ParameterPath.of("'literal'", ognlUtil)).isNull();
        assertThat(ParameterPath.of("1", ognlUtil)).isNull();
    }

    @Test
    public void evaluationOfAResultIsNotAPath() {
        // a('k')('k') parses as an ASTEval (the result of a('k') evaluated as an expression), not as two subscripts
        assertThat(ParameterPath.of("a('k')('k')", ognlUtil)).isNull();
        assertThat(ParameterPath.of("(a)(b)", ognlUtil)).isNull();
    }

    @Test
    public void unparsableNameIsRejected() {
        assertThat(ParameterPath.of("a..b", ognlUtil)).isNull();
        assertThat(ParameterPath.of("map['unterminated", ognlUtil)).isNull();
        assertThat(ParameterPath.of("", ognlUtil)).isNull();
        assertThat(ParameterPath.of(null, ognlUtil)).isNull();
    }

    @Test
    public void textFallbackWithoutOgnlUtil() {
        ParameterPath path = ParameterPath.of("user.address.city", null);
        assertThat(path.getRootProperty()).isEqualTo("user");
        assertThat(path.getDepth()).isEqualTo(2);
        assertThat(ParameterPath.of(".name", null)).isNull();
    }

    private void assertPath(String name, String expectedRoot, long expectedDepth) {
        ParameterPath path = ParameterPath.of(name, ognlUtil);
        assertThat(path).as(name).isNotNull();
        assertThat(path.getRootProperty()).as(name).isEqualTo(expectedRoot);
        assertThat(path.getDepth()).as(name).isEqualTo(expectedDepth);
    }
}
