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
                "users(1).name", "Name", "a_b.c1", "a.b(1)", "a.b(1).c"}) {
            ParameterPath fromTree = ParameterPath.parse(name, ognlUtil);
            ParameterPath fromText = ParameterPath.fromText(name);
            assertThat(fromTree).as(name).isNotNull();
            assertThat(fromTree.getRootProperty()).as(name).isEqualTo(fromText.getRootProperty());
            assertThat(fromTree.getDepth()).as(name).isEqualTo(fromText.getDepth());
        }
    }

    @Test
    public void nestingCharactersInsideAQuotedKeyDoNotCount() {
        // The text-based derivation counted the '.' inside the key as a level, OGNL does not
        assertPath("map['a.b']", "map", 1);
        assertThat(ParameterPath.fromText("map['a.b']").getDepth()).isEqualTo(2);

        assertPath("map['a[0]'].value", "map", 2);
        assertPath("map['f(x)']", "map", 1);
    }

    @Test
    public void pathWithoutANamedRootIsRejected() {
        assertThat(ParameterPath.parse("[0].name", ognlUtil)).isNull();
        assertThat(ParameterPath.parse("['key']", ognlUtil)).isNull();
        assertThat(ParameterPath.parse("'literal'", ognlUtil)).isNull();
        assertThat(ParameterPath.parse("1", ognlUtil)).isNull();
    }

    @Test
    public void evaluationOfAResultIsNotAPath() {
        // a('k')('k') parses as an ASTEval (the result of a('k') evaluated as an expression), not as two subscripts
        assertThat(ParameterPath.parse("a('k')('k')", ognlUtil)).isNull();
        assertThat(ParameterPath.parse("(a)(b)", ognlUtil)).isNull();
    }

    @Test
    public void methodCallWithoutAnArgumentIsNotAPath() {
        // StrutsParameterNodeGuard admits a method node only with exactly one constant child
        assertThat(ParameterPath.parse("address()", ognlUtil)).isNull();
        assertThat(ParameterPath.parse("address.toString()", ognlUtil)).isNull();
        assertThat(ParameterPath.parse("a.b()", ognlUtil)).isNull();
        assertThat(ParameterPath.parse("a.b(1, 2)", ognlUtil)).isNull();
    }

    @Test
    public void unparsableNameIsRejected() {
        assertThat(ParameterPath.parse("a..b", ognlUtil)).isNull();
        assertThat(ParameterPath.parse("map['unterminated", ognlUtil)).isNull();
        assertThat(ParameterPath.parse("", ognlUtil)).isNull();
        assertThat(ParameterPath.parse(null, ognlUtil)).isNull();
    }

    @Test
    public void textDerivation() {
        ParameterPath path = ParameterPath.fromText("user.address.city");
        assertThat(path.getRootProperty()).isEqualTo("user");
        assertThat(path.getDepth()).isEqualTo(2);
        assertThat(ParameterPath.fromText(".name")).isNull();
    }

    @Test
    public void textDerivationForPathsThatAreNotOgnlExpressions() {
        // Paths built by the JSON and REST plugins from body property names are never evaluated by OGNL
        assertText("new", "new", 0);
        assertText("address.new", "address", 1);
        assertText("settings.in", "settings", 1);
        assertText("settings.my-key", "settings", 1);
        assertText("items[0]", "items", 1);
    }

    @Test
    public void stepContainingAFurtherPathIsNotAPath() {
        // StrutsParameterNodeGuard refuses these nodes when binding, so they must not authorize anything either
        assertThat(ParameterPath.parse("settings[a.b.c]", ognlUtil)).isNull();
        assertThat(ParameterPath.parse("settings.{a.b.c}", ognlUtil)).isNull();
        assertThat(ParameterPath.parse("settings.a(b.c.d)", ognlUtil)).isNull();
        assertThat(ParameterPath.parse("address[inner.city]", ognlUtil)).isNull();
        assertThat(ParameterPath.parse("a.b[c.d].e", ognlUtil)).isNull();
    }

    @Test
    public void simpleStepsAfterTheRootAreAccepted() {
        assertPath("list[0]", "list", 1);
        assertPath("map['k'].list[1].name", "map", 4);
        assertPath("a.b(1)", "a", 2);
    }

    /**
     * Since the root comes from the parse, spellings that OGNL reads as the same property resolve to it. The default
     * accepted-names pattern rejects all of these before authorization; with a widened pattern they now bind the
     * annotated property, where the text-based derivation rejected them. This test pins that as a decision.
     */
    @Test
    public void spellingsOfTheRootResolveToTheSameProperty() {
        assertPath(" name", "name", 0);
        assertPath("name ", "name", 0);
        assertPath("(name)", "name", 0);
        assertPath("\\u006eame", "name", 0);
    }

    @Test
    public void keepsTheOriginalName() {
        assertThat(ParameterPath.parse("user.address.city", ognlUtil).getName()).isEqualTo("user.address.city");
        assertThat(ParameterPath.fromText("settings.my-key").getName()).isEqualTo("settings.my-key");
    }

    private void assertText(String name, String expectedRoot, long expectedDepth) {
        ParameterPath path = ParameterPath.fromText(name);
        assertThat(path).as(name).isNotNull();
        assertThat(path.getRootProperty()).as(name).isEqualTo(expectedRoot);
        assertThat(path.getDepth()).as(name).isEqualTo(expectedDepth);
    }

    private void assertPath(String name, String expectedRoot, long expectedDepth) {
        ParameterPath path = ParameterPath.parse(name, ognlUtil);
        assertThat(path).as(name).isNotNull();
        assertThat(path.getRootProperty()).as(name).isEqualTo(expectedRoot);
        assertThat(path.getDepth()).as(name).isEqualTo(expectedDepth);
    }
}
