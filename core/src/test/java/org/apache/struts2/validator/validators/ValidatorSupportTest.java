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
package org.apache.struts2.validator.validators;

import org.apache.struts2.ActionContext;
import org.apache.struts2.ValidationAwareSupport;
import org.apache.struts2.XWorkTestCase;
import org.apache.struts2.ognl.OgnlValueStack;
import org.apache.struts2.text.LocalizedTextProvider;
import org.apache.struts2.text.TextProviderFactory;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.ValueStackFactory;
import org.apache.struts2.validator.DelegatingValidatorContext;
import org.apache.struts2.validator.ValidationException;

import java.util.List;

public class ValidatorSupportTest extends XWorkTestCase {

    private EmailAction action;
    private ValueStack actionStack;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        container.getInstance(LocalizedTextProvider.class)
                .addDefaultResourceBundle("org/apache/struts2/validator/validators/ValidatorSupportTest");
        action = new EmailAction();
        actionStack = container.getInstance(ValueStackFactory.class).createValueStack();
        actionStack.push(action);
        ActionContext.of(actionStack.getContext()).withContainer(container).bind();
    }

    @Override
    protected void tearDown() throws Exception {
        ActionContext.clear();
        super.tearDown();
    }

    public void testConditionalParseExpression() {
        OgnlValueStack stack = (OgnlValueStack) container.getInstance(ValueStackFactory.class).createValueStack();
        stack.getContext().put("something", "somevalue");

        ActionContext.of(stack.getContext()).withContainer(container).bind();

        ValidatorSupport validator = new ValidatorSupport() {
            public void validate(Object object) throws ValidationException {
            }
        };
        validator.setValueStack(ActionContext.getContext().getValueStack());

        String result1 = validator.parse("${#something}", String.class).toString();

        assertEquals("somevalue", result1);
    }

    public void testKeyedMessageShowsParameterValueAsText() throws Exception {
        action.setEmail("${fieldName}");
        EmailValidator validator = emailValidator();
        validator.setMessageKey("message.param");
        validator.setMessageParameters(new String[]{"email"});

        validator.validate(action);

        assertEquals(List.of("${fieldName} is not a valid address"), action.getFieldErrors().get("email"));
    }

    public void testKeyedMessageShowsPercentFormParameterValueAsText() throws Exception {
        action.setEmail("%{fieldName}");
        EmailValidator validator = emailValidator();
        validator.setMessageKey("message.param");
        validator.setMessageParameters(new String[]{"email"});

        validator.validate(action);

        assertEquals(List.of("%{fieldName} is not a valid address"), action.getFieldErrors().get("email"));
    }

    public void testKeyedMessageShowsFieldValueAsText() throws Exception {
        action.setEmail("'${fieldName}'");
        EmailValidator validator = emailValidator();
        validator.setMessageKey("message.field");

        validator.validate(action);

        assertEquals(List.of("'${fieldName}' is not a valid address"), action.getFieldErrors().get("email"));
    }

    public void testKeyedMessageShowsCurrentValueAsText() throws Exception {
        action.setEmail("'${fieldName}'");
        EmailValidator validator = emailValidator();
        validator.setMessageKey("message.current");

        validator.validate(action);

        assertEquals(List.of("Wrong value '${fieldName}'"), action.getFieldErrors().get("email"));
    }

    public void testKeyedMessageShowsPatternSyntaxInAValueAsText() throws Exception {
        for (String typed : List.of("{", "{x}", "{0}", "{0,number,#}", "}", "O'Brien", "a|b#c")) {
            action.clearErrorsAndMessages();
            action.setEmail(typed);
            EmailValidator validator = emailValidator();
            validator.setMessageKey("message.current");

            validator.validate(action);

            assertEquals(List.of("Wrong value " + typed), action.getFieldErrors().get("email"));
        }
    }

    public void testDefaultTextOfAMissingKeyShowsPatternSyntaxInAValueAsText() throws Exception {
        for (String typed : List.of("{", "{x}", "{0}", "{0,number,#}", "}", "O'Brien", "a|b#c")) {
            action.clearErrorsAndMessages();
            action.setEmail(typed);
            EmailValidator validator = emailValidator();
            validator.setMessageKey("message.absent");
            validator.setDefaultMessage("Wrong value ${currentValue}");

            validator.validate(action);

            assertEquals(List.of("Wrong value " + typed), action.getFieldErrors().get("email"));
        }
    }

    public void testKeyedMessageResolvesValidatorProperties() throws Exception {
        action.setEmail("toolongvalue");
        StringLengthFieldValidator validator = prepare(new StringLengthFieldValidator());
        validator.setMinLength(2);
        validator.setMaxLength(5);
        validator.setMessageKey("message.length");

        validator.validate(action);

        assertEquals(List.of("Between 2 and 5 characters for email"), action.getFieldErrors().get("email"));
    }

    public void testMessageWithoutKeyShowsFieldValueAsText() throws Exception {
        action.setEmail("${fieldName}");
        EmailValidator validator = emailValidator();
        validator.setDefaultMessage("${email} is not valid");

        validator.validate(action);

        assertEquals(List.of("${fieldName} is not valid"), action.getFieldErrors().get("email"));
    }

    public void testMissingKeyFallsBackToDefaultMessage() throws Exception {
        action.setEmail("x");
        EmailValidator validator = emailValidator();
        validator.setMessageKey("message.absent");
        validator.setDefaultMessage("Fallback for ${fieldName}");

        validator.validate(action);

        assertEquals(List.of("Fallback for email"), action.getFieldErrors().get("email"));
    }

    public void testMissingKeyWithoutDefaultMessageShowsKey() throws Exception {
        action.setEmail("x");
        EmailValidator validator = emailValidator();
        validator.setMessageKey("message.absent");

        validator.validate(action);

        assertEquals(List.of("message.absent"), action.getFieldErrors().get("email"));
    }

    private EmailValidator emailValidator() {
        return prepare(new EmailValidator());
    }

    private <T extends FieldValidatorSupport> T prepare(T validator) {
        container.inject(validator);
        validator.setFieldName("email");
        validator.setValueStack(actionStack);
        validator.setValidatorContext(new DelegatingValidatorContext(action, container.getInstance(TextProviderFactory.class)));
        return validator;
    }

    public static class EmailAction extends ValidationAwareSupport {

        private String email;

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }
    }
}
