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
package com.opensymphony.xwork2.ognl.accessor;

import com.opensymphony.xwork2.ActionContext;
import com.opensymphony.xwork2.util.ValueStack;
import com.opensymphony.xwork2.util.ValueStackFactory;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.apache.struts2.components.Form;
import org.apache.struts2.components.TextField;
import org.junit.Before;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class ComponentPropertyAccessorTest extends StrutsJUnit4InternalTestCase {

    private ValueStack stack;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @Override
    @Before
    public void setUp() throws Exception {
        super.setUp();
        stack = container.getInstance(ValueStackFactory.class).createValueStack();
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        ActionContext.of(stack.getContext()).withServletRequest(request).bind();
    }

    @Test
    public void expressionReadsAttributeValues() {
        TextField textField = new TextField(stack, request, response);
        textField.addParameter("name", "n");
        stack.push(textField);

        assertThat(stack.findValue("attributes.name")).isEqualTo("n");
    }

    @Test
    public void expressionDoesNotAddAttributeByIndex() {
        TextField textField = new TextField(stack, request, response);
        stack.push(textField);

        stack.setValue("attributes['list']", "x");

        assertThat(textField.getAttributes()).doesNotContainKey("list");
    }

    @Test
    public void expressionDoesNotAddAttributeByCallingPut() {
        TextField textField = new TextField(stack, request, response);
        stack.push(textField);

        stack.findValue("attributes.put('list','x')");

        assertThat(textField.getAttributes()).doesNotContainKey("list");
    }

    @Test
    @SuppressWarnings("unchecked")
    public void expressionReadsButDoesNotAddDynamicAttributes() {
        TextField textField = new TextField(stack, request, response);
        container.inject(textField);
        textField.setDynamicAttributes(Collections.singletonMap("data-role", "x"));
        textField.evaluateParams();
        stack.push(textField);

        assertThat(stack.findValue("attributes.dynamicAttributes['data-role']")).isEqualTo("x");

        stack.setValue("attributes.dynamicAttributes['onclick']", "x");

        assertThat((Map<String, Object>) textField.getAttributes().get("dynamicAttributes"))
                .containsOnlyKeys("data-role");
    }

    @Test
    public void javaCallerStillChangesAttributes() {
        TextField textField = new TextField(stack, request, response);

        textField.getAttributes().put("list", "x");

        assertThat(textField.getAttributes()).containsEntry("list", "x");
    }

    @Test
    public void propertyThatIsNotAMapIsReturnedAsIs() {
        TextField textField = new TextField(stack, request, response);
        stack.push(textField);

        assertThat(stack.findValue("stack")).isSameAs(stack);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void fieldInsideFormReadsButDoesNotChangeFormAttributes() {
        Form form = new Form(stack, request, response);
        container.inject(form);
        form.addParameter("id", "formId");
        form.addParameter("tagNames", new ArrayList<String>());
        TextField textField = new TextField(stack, request, response);
        container.inject(textField);
        textField.setName("field");
        textField.evaluateParams();
        stack.push(textField);

        assertThat(stack.findValue("attributes.form.id")).isEqualTo("formId");

        stack.setValue("attributes.form['list']", "x");

        assertThat(form.getAttributes()).doesNotContainKey("list");
        assertThat((List<Object>) form.getAttributes().get("tagNames")).containsExactly("field");
    }
}
