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

import org.apache.struts2.ActionContext;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.apache.struts2.TestBean;
import org.apache.struts2.components.Component;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.validator.validators.ExpressionValidator;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ExpressionProvenanceCharacterizationTest extends StrutsJUnit4InternalTestCase {

    @Override
    protected Class<?>[] allowlistedFixtureClasses() {
        return new Class<?>[]{TestBean.class};
    }

    @Test
    public void validationMessageInterpolatesTemplateButNotSubstitutedText() {
        TestBean bean = new TestBean();
        bean.setCount(7);
        bean.setName("sample");
        bean.setSubName("${name}");
        ValueStack stack = ActionContext.getContext().getValueStack();
        ExpressionValidator validator = new ExpressionValidator();
        validator.setValueStack(stack);
        validator.setDefaultMessage("Count ${count}, label ${subName}");

        assertEquals("Count 7, label ${name}", validator.getMessage(bean));
    }

    @Test
    public void stringComponentAttributeEvaluatesOnlyPercentExpressions() {
        ValueStack stack = ActionContext.getContext().getValueStack();
        TestBean bean = new TestBean();
        bean.setCount(7);
        stack.push(bean);
        StringAttributeComponent component = new StringAttributeComponent(stack);

        assertEquals("count", component.stringValue("count"));
        assertEquals("Count ${count}", component.stringValue("Count ${count}"));
        assertEquals("Count 7", component.stringValue("Count %{count}"));
    }

    private static final class StringAttributeComponent extends Component {
        private StringAttributeComponent(ValueStack stack) {
            super(stack);
        }

        private Object stringValue(String expression) {
            return findValue(expression, String.class);
        }
    }
}
