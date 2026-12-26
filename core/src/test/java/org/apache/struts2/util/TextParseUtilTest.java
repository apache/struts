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
package org.apache.struts2.util;

import org.apache.struts2.ActionContext;
import org.apache.struts2.XWorkTestCase;
import org.apache.struts2.conversion.AngleBracketConverter;
import org.apache.struts2.conversion.annotations.TypeConversion;
import org.apache.struts2.conversion.impl.DefaultTypeConverter;
import org.junit.Assert;

import java.lang.reflect.Member;
import java.lang.reflect.Proxy;
import java.util.*;

/**
 * Unit test of {@link TextParseUtil}.
 *
 * @author plightbo
 * @author tm_jee
 *
 * @version $Date$ $Id$
 */
public class TextParseUtilTest extends XWorkTestCase {


	public void testTranslateVariablesWithEvaluator() throws Exception {
		ValueStack stack = ActionContext.getContext().getValueStack();
		stack.push(new Object() {
			public String getMyVariable() {
				return "My Variable ";
			}
		});

		TextParseUtil.ParsedValueEvaluator evaluator = new TextParseUtil.ParsedValueEvaluator() {
			public Object evaluate(String parsedValue) {
                return parsedValue + "Something";
            }
		};

		String result = TextParseUtil.translateVariables("Hello ${myVariable}", stack, evaluator);

		assertEquals(result, "Hello My Variable Something");
	}

    public void testTranslateVariables() {
        ValueStack stack = ActionContext.getContext().getValueStack();

        Object s = TextParseUtil.translateVariables("foo: ${{1, 2, 3}}, bar: %{1}", stack);
        assertEquals("foo: [1, 2, 3], bar: 1", s);

        s = TextParseUtil.translateVariables("foo: %{{1, 2, 3}}, bar: %{1}", stack);
        assertEquals("foo: [1, 2, 3], bar: 1", s);

        s = TextParseUtil.translateVariables("foo: %{{1, 2, 3}}, bar: %{1}", stack);
        assertEquals("foo: [1, 2, 3], bar: 1", s);

        s = TextParseUtil.translateVariables("foo: ${#{1 : 2, 3 : 4}}, bar: ${1}", stack);
        assertEquals("foo: {1=2, 3=4}, bar: 1", s);

        s = TextParseUtil.translateVariables("foo: %{#{1 : 2, 3 : 4}}, bar: %{1}", stack);
        assertEquals("foo: {1=2, 3=4}, bar: 1", s);

        s = TextParseUtil.translateVariables("foo: 1}", stack);
        assertEquals("foo: 1}", s);

        s = TextParseUtil.translateVariables("foo: {1}", stack);
        assertEquals("foo: {1}", s);

        s = TextParseUtil.translateVariables("foo: ${1", stack);
        assertEquals("foo: ${1", s);

        s = TextParseUtil.translateVariables("foo: %{1", stack);
        assertEquals("foo: %{1", s);

        s =  TextParseUtil.translateVariables('$', "${{1, 2, 3}}", stack, Object.class);
        assertNotNull(s);
        assertTrue("List not returned when parsing a 'pure' list", s instanceof List);
        assertEquals(((List)s).size(), 3);

        s = TextParseUtil.translateVariables('$', "${#{'key1':'value1','key2':'value2','key3':'value3'}}", stack, Object.class);
        assertNotNull(s);
        assertTrue("Map not returned when parsing a 'pure' map", s instanceof Map);
        assertEquals(((Map)s).size(), 3);

        s =  TextParseUtil.translateVariables('$', "${1} two ${3}", stack, Object.class);
        assertEquals("1 two 3", s);

        s = TextParseUtil.translateVariables('$', "count must be between ${123} and ${456}, current value is ${98765}.", stack, Object.class);
        assertEquals("count must be between 123 and 456, current value is 98765.", s);
    }

    public void testNestedExpression() throws Exception {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new HashMap<String, Object>() {{ put("foo", "${%{1+1}}"); }});
        String s = TextParseUtil.translateVariables("${foo}", stack);
        assertEquals("${%{1+1}}", s);
        stack.pop();
    }

    public void testMixedOpenChars() throws Exception {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new HashMap<String, Object>() {{ put("foo", "bar"); }});
        String s = TextParseUtil.translateVariables("${foo}-%{foo}", stack);
        assertEquals("bar-bar", s);
        s = TextParseUtil.translateVariables("%{foo}-${foo}", stack);
        assertEquals("bar-bar", s);
        stack.pop();
    }

    public void testExpressionAfterAnEmptyValueIsEvaluated() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new HashMap<String, Object>() {{ put("empty", ""); put("foo", "bar"); }});

        assertEquals("bar", TextParseUtil.translateVariables("${empty}${foo}", stack));
        assertEquals("bar", TextParseUtil.translateVariables("${missing}${foo}", stack));
        assertEquals("bar ", TextParseUtil.translateVariables("%{foo} ${empty}", stack));
        stack.pop();
    }

    public void testExpressionAfterAnUnclosedOneIsEvaluated() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new HashMap<String, Object>() {{ put("foo", "bar"); }});

        assertEquals("${a bar", TextParseUtil.translateVariables("${a ${foo}", stack));
        assertEquals("${a", TextParseUtil.translateVariables("${a", stack));
        stack.pop();
    }

    public void testExpressionInsideAnExpressionIsLeftToTheOuterOne() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new HashMap<String, Object>() {{ put("foo", "bar"); }});

        assertEquals("${foo}", TextParseUtil.translateVariables("%{'${foo}'}", stack));
        stack.pop();
    }

    public void testValueOfAnExpressionOfTheOtherKindIsNotEvaluated() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new HashMap<String, Object>() {{ put("foo", "%{1+1}"); put("bar", "${1+1}"); }});

        assertEquals("%{1+1} ${1+1}", TextParseUtil.translateVariables("${foo} %{bar}", stack));
        assertEquals("a %{1+1}", TextParseUtil.translateVariables("a ${foo}", stack));
        stack.pop();
    }

    public void testCommaDelimitedStringToSet() {
        assertEquals(0, TextParseUtil.commaDelimitedStringToSet("").size());
        assertEquals(new HashSet<>(Arrays.asList("foo", "bar", "tee")),
                TextParseUtil.commaDelimitedStringToSet(" foo, bar,tee"));
    }

    public void testTranslateVariablesOpenChar() {
        // just a quick test to see if the open char works
        // most test are done the methods above
        ValueStack stack = ActionContext.getContext().getValueStack();

        Object s = TextParseUtil.translateVariables('$', "foo: ${{1, 2, 3}}, bar: ${1}", stack);
        assertEquals("foo: [1, 2, 3], bar: 1", s);

        Object s2 = TextParseUtil.translateVariables('#', "foo: #{{1, 2, 3}}, bar: #{1}", stack);
        assertEquals("foo: [1, 2, 3], bar: 1", s2);
    }

    public void testTranslateNoVariables() {
        ValueStack stack = ActionContext.getContext().getValueStack();

        Object s = TextParseUtil.translateVariables('$', "foo: ${}", stack);
        assertEquals("foo: ", s);
    }

    public void testTranslateVariablesNoRecursive() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new HashMap<String, Object>() {{ put("foo", "${1+1}"); }});

        Object s = TextParseUtil.translateVariables('$', "foo: ${foo}", stack, String.class, null);
        assertEquals("foo: ${1+1}", s);
    }

    @SuppressWarnings({"removal", "java:S5738"}) // deliberate: the deprecated overloads stay covered until they are removed
    public void testLoopCountDoesNotEvaluateAValueAgain() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new HashMap<String, Object>() {{ put("foo", "${1+1}"); put("bar", "${${1+2}}"); }});

        assertEquals("foo: ${1+1}", TextParseUtil.translateVariables('$', "foo: ${foo}", stack, String.class, null, 2));
        assertEquals("foo: ${1+1}",
                TextParseUtil.translateVariables(new char[]{'$'}, "foo: ${foo}", stack, String.class, null, 5));
        assertEquals("foo: ${${1+2}}", TextParseUtil.translateVariables('$', "foo: ${bar}", stack, String.class, null, 1));
        assertEquals(List.of("${1+1}"),
                TextParseUtil.translateVariablesCollection(new char[]{'$'}, "${foo}", stack, true, null, 2));
    }

    @SuppressWarnings({"removal", "java:S5738"}) // deliberate: the deprecated overloads stay covered until they are removed
    public void testLoopCountBelowOneEvaluatesNothing() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new HashMap<String, Object>() {{ put("foo", "bar"); }});

        assertEquals("foo: ${foo}", TextParseUtil.translateVariables('$', "foo: ${foo}", stack, String.class, null, 0));
    }

    public void testTranslateVariablesWithNull() {
        // given
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new HashMap<String, Object>() {{ put("foo", null); }});

        TextParseUtil.ParsedValueEvaluator evaluator = new TextParseUtil.ParsedValueEvaluator() {
            public Object evaluate(String parsedValue) {
                return parsedValue;
            }
        };

        // when
        Object s = TextParseUtil.translateVariables('$', "foo: ${foo}", stack, String.class, evaluator);

        // then
        assertEquals("foo: ", s);
    }

    public void testTranslateVariablesCollection() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        final List<String> list = new ArrayList<String>() {{
            add("val 1");
            add("val 2");
        }};
        stack.push(new HashMap<String, Object>() {{ put("list", list); }});

        Collection<String> collection = TextParseUtil.translateVariablesCollection("${list}", stack, true, null);

        Assert.assertNotNull(collection);
        Assert.assertEquals(2, collection.size());
    }

    public void testTranslateVariablesCollectionEvaluatesANonCollectionOnce() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        CountingBean bean = new CountingBean();
        stack.push(bean);

        Collection<String> collection = TextParseUtil.translateVariablesCollection("${tick}", stack, true, null);

        Assert.assertEquals(List.of("tick 1"), new ArrayList<>(collection));
        Assert.assertEquals(1, bean.ticks);
    }

    public void testTranslateVariablesCollectionEvaluatesEachExpressionOfATextOnce() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        CountingBean bean = new CountingBean();
        stack.push(bean);

        Collection<String> collection = TextParseUtil.translateVariablesCollection("a ${tick} %{tick}", stack, true, null);

        Assert.assertEquals(List.of("a tick 1 tick 2"), new ArrayList<>(collection));
        Assert.assertEquals(2, bean.ticks);
    }

    public void testTranslateVariablesCollectionPassesOnlyExpressionValuesToTheEvaluator() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new HashMap<String, Object>() {{ put("name", "a b"); put("list", List.of("x y", "z")); }});
        TextParseUtil.ParsedValueEvaluator upperCase = String::toUpperCase;

        Assert.assertEquals(List.of("id A B"),
                new ArrayList<>(TextParseUtil.translateVariablesCollection("id ${name}", stack, true, upperCase)));
        Assert.assertEquals(List.of("X Y", "Z"),
                new ArrayList<>(TextParseUtil.translateVariablesCollection("${list}", stack, true, upperCase)));
        Assert.assertEquals(List.of("in [X Y, Z]"),
                new ArrayList<>(TextParseUtil.translateVariablesCollection("in ${list}", stack, true, upperCase)));
    }

    public void testTranslateVariablesCollectionWithExpressions() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        final List<String> list = new ArrayList<String>() {{
            add("${val1}");
            add("%{val2}");
        }};
        stack.push(new HashMap<String, Object>() {{ put("list", list); put("val1", 1); put("val2", "Value 2"); }});

        Collection<String> collection = TextParseUtil.translateVariablesCollection("${list}", stack, true, null);

        Assert.assertNotNull(collection);
        Assert.assertEquals(2, collection.size());

        // if this starts passing, probably an double evaluation expression vulnerability was introduced
        // carefully review changes as this can affect users and allows break in intruders
        Assert.assertEquals("${val1}", collection.toArray()[0]);
        Assert.assertEquals("%{val2}", collection.toArray()[1]);
    }

    public void testTranslateVariablesCollectionUsesTheConverterOfTheProperty() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        ConvertedBean bean = new ConvertedBean();
        stack.push(bean);

        Assert.assertEquals(List.of("<5>"),
                new ArrayList<>(TextParseUtil.translateVariablesCollection("${amount}", stack, true, null)));
        Assert.assertEquals(1, bean.reads);
        Assert.assertEquals(List.of("id <5>"),
                new ArrayList<>(TextParseUtil.translateVariablesCollection("id ${amount}", stack, true, null)));
        Assert.assertEquals(List.of("<none>"),
                new ArrayList<>(TextParseUtil.translateVariablesCollection("${missingAmount}", stack, true, null)));
        Assert.assertEquals(List.of("a", "b"),
                new ArrayList<>(TextParseUtil.translateVariablesCollection("${amounts}", stack, true, null)));
        Assert.assertEquals(List.of("in <[a, b]>"),
                new ArrayList<>(TextParseUtil.translateVariablesCollection("in ${amounts}", stack, true, null)));
    }

    public void testTranslateVariablesCollectionTakesACollectionOfAConverterAsOneText() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new ConvertedBean());

        Assert.assertEquals(List.of("[c1, d1]"),
                new ArrayList<>(TextParseUtil.translateVariablesCollection("${parts}", stack, true, null)));
    }

    public void testTranslateVariablesCollectionOnAStackWithoutSelectiveConversion() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new ConvertedBean());
        ValueStack plainStack = (ValueStack) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{ValueStack.class},
                (proxy, method, args) -> method.invoke(stack, args));

        Assert.assertEquals(List.of("<5>"),
                new ArrayList<>(TextParseUtil.translateVariablesCollection("${amount}", plainStack, true, null)));
        Assert.assertEquals(List.of("a", "b"),
                new ArrayList<>(TextParseUtil.translateVariablesCollection("${amounts}", plainStack, true, null)));
    }

    public void testTranslateVariablesCollectionTakesANonCollectionValueAsOneText() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new HashMap<String, Object>() {{ put("name", "a b"); }});
        TextParseUtil.ParsedValueEvaluator pair = value -> List.of(value, "k");

        Assert.assertEquals(List.of("[a b, k]"),
                new ArrayList<>(TextParseUtil.translateVariablesCollection("${name}", stack, true, pair)));
    }

    @SuppressWarnings("removal")
    public void testTranslateVariablesCollectionReadsOnlyTheGivenOpenCharacters() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        stack.push(new HashMap<String, Object>() {{ put("name", "a b"); }});

        Assert.assertEquals(List.of("%{name}"), new ArrayList<>(
                TextParseUtil.translateVariablesCollection(new char[]{'$'}, "%{name}", stack, true, null, 1)));
        Assert.assertEquals(List.of("a b"), new ArrayList<>(
                TextParseUtil.translateVariablesCollection(new char[]{'$'}, "${name}", stack, true, null, 1)));
        Assert.assertEquals(List.of("${name}"), new ArrayList<>(
                TextParseUtil.translateVariablesCollection(new char[]{'$'}, "${name}", stack, true, null, 0)));
    }

    public static class PairConverter extends DefaultTypeConverter {
        @Override
        public Object convertValue(Map<String, Object> context, Object target, Member member, String propertyName,
                                   Object value, Class toType) {
            return toType == String.class ? List.of("c" + value, "d" + value) : value;
        }
    }

    public static class ConvertedBean {
        private int reads;

        @TypeConversion(converterClass = AngleBracketConverter.class)
        public Integer getAmount() {
            reads++;
            return 5;
        }

        @TypeConversion(converterClass = AngleBracketConverter.class)
        public Integer getMissingAmount() {
            return null;
        }

        @TypeConversion(converterClass = AngleBracketConverter.class)
        public List<String> getAmounts() {
            return List.of("a", "b");
        }

        @TypeConversion(converterClass = PairConverter.class)
        public Integer getParts() {
            return 1;
        }
    }

    public static class CountingBean {
        private int ticks;

        public String getTick() {
            return "tick " + (++ticks);
        }
    }
}
