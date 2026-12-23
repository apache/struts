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

import ognl.OgnlContext;
import ognl.OgnlException;
import org.apache.struts2.ActionContext;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.apache.struts2.dispatcher.HttpParameters;
import org.apache.struts2.ognl.accessor.ObjectAccessor;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.ValueStackFactory;
import org.apache.struts2.util.reflection.ReflectionContextState;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @since 7.6.0
 */
public class MethodNamedParameterTest extends StrutsJUnit4InternalTestCase {

    private ParametersInterceptor interceptor;
    private ValueStack stack;
    private UserAction action;
    private User user;

    @Override
    protected Class<?>[] allowlistedFixtureClasses() {
        return new Class<?>[]{UserAction.class, User.class, Address.class};
    }

    @Override
    @Before
    public void setUp() throws Exception {
        super.setUp();
        interceptor = container.inject(ParametersInterceptor.class);
        action = new UserAction();
        user = action.user;
        stack = container.getInstance(ValueStackFactory.class).createValueStack();
        stack.push(action);
        ActionContext.of(stack.getContext())
                .withContainer(container)
                .withValueStack(stack)
                .withLocale(Locale.US)
                .bind();
    }

    private void bind(String name, String value) {
        interceptor.applyParameters(action, stack, HttpParameters.create(Map.of(name, new String[]{value})).build());
    }

    @Test
    public void writeDoesNotCallMethodNamedLikeTheProperty() {
        bind("user.addTags", "a");
        assertThat(user.calls).isEmpty();
    }

    @Test
    public void readDoesNotCallVoidMethodNamedLikeTheProperty() {
        bind("user.deactivate.x", "1");
        assertThat(user.calls).isEmpty();
    }

    @Test
    public void readDoesNotGoThroughMethodNamedLikeTheProperty() {
        bind("user.reload.city", "Rome");
        assertThat(user.calls).isEmpty();
        assertThat(user.address.city).isNull();
    }

    @Test
    public void setterWrittenOutInFullDoesNotBind() {
        bind("user.setLabels", "a");
        assertThat(user.calls).isEmpty();
    }

    @Test
    public void getterWrittenOutInFullDoesNotBind() {
        bind("user.getAddress.city", "Rome");
        assertThat(user.address.city).isNull();
    }

    @Test
    public void emptyValueForFieldDoesNotReachMethodOfTheSameName() {
        bind("user.limit", "");
        assertThat(user.calls).isEmpty();
        assertThat(user.limit).isNull();
    }

    @Test
    public void fieldValueThatDoesNotConvertIsRecordedAsConversionError() {
        bind("user.limit", "abc");
        assertThat(user.limit).isNull();
        assertThat(ActionContext.getContext().getConversionErrors()).containsOnlyKeys("user.limit");
    }

    @Test
    public void fieldValueThatDoesNotConvertIsReportedAsOgnlException() {
        ReflectionContextState.setDenyMethodExecution(stack.getContext(), true);
        var context = (OgnlContext) stack.getContext();
        var value = new String[]{"abc"};
        var accessor = new ObjectAccessor();
        assertThatThrownBy(() -> accessor.setProperty(context, user, "limit", value))
                .isInstanceOf(OgnlException.class);
    }

    @Test
    public void fieldBindsBesideMethodOfTheSameName() {
        bind("user.limit", "5");
        assertThat(user.calls).isEmpty();
        assertThat(user.limit).isEqualTo(5);
    }

    @Test
    public void nestedParameterGoesThroughFieldBesideMethodOfTheSameName() {
        bind("user.home.city", "Oslo");
        assertThat(user.calls).isEmpty();
        assertThat(user.home.city).isEqualTo("Oslo");
    }

    @Test
    public void setterBinds() {
        bind("user.name", "bob");
        assertThat(user.calls).containsExactly("setName:bob");
    }

    @Test
    public void fluentSetterBinds() {
        bind("user.fluent", "f");
        assertThat(user.calls).containsExactly("setFluent:f");
    }

    @Test
    public void publicFieldBinds() {
        bind("user.open", "o");
        assertThat(user.open).isEqualTo("o");
    }

    @Test
    public void nestedBeanBinds() {
        bind("user.address.city", "Paris");
        assertThat(user.address.city).isEqualTo("Paris");
    }

    @Test
    public void nestedBeanBindsWithoutResolvedMemberEnforcement() {
        var binding = container.inject(StrutsGuardedParameterBinding.class);
        binding.setEnforceOnResolvedMember("false");
        interceptor.setGuardedParameterBinding(binding);
        bind("user.address.city", "Paris");
        assertThat(user.address.city).isEqualTo("Paris");
    }

    @Test
    public void booleanReaderIsStillFound() {
        ReflectionContextState.setDenyMethodExecution(stack.getContext(), true);
        assertThat(stack.findValue("user.active")).isEqualTo(true);
    }

    @Test
    public void expressionsKeepCallingMethodsByName() {
        assertThat(stack.findValue("user.describe")).isEqualTo("described");
        stack.setValue("user.addAny", "x");
        assertThat(user.calls).containsExactly("addAny");
    }

    public static class UserAction {
        private final User user = new User();

        @StrutsParameter(depth = 3)
        public User getUser() {
            return user;
        }
    }

    public static class User {
        private final List<String> calls = new ArrayList<>();
        private final Address address = new Address();
        public String open;
        public Integer limit;
        public Address home = new Address();

        public void setName(String name) {
            calls.add("setName:" + name);
        }

        public User setFluent(String fluent) {
            calls.add("setFluent:" + fluent);
            return this;
        }

        public void setLabels(String[] labels) {
            calls.add("setLabels");
        }

        public void addTags(String... tags) {
            calls.add("addTags");
        }

        public void addAny(Object value) {
            calls.add("addAny");
        }

        public void limit(Object value) {
            calls.add("limit");
        }

        public Address home() {
            calls.add("home");
            return address;
        }

        public void deactivate() {
            calls.add("deactivate");
        }

        public Address reload() {
            calls.add("reload");
            return address;
        }

        public String describe() {
            return "described";
        }

        public boolean isActive() {
            return true;
        }

        public Address getAddress() {
            return address;
        }
    }

    public static class Address {
        private String city;

        public void setCity(String city) {
            this.city = city;
        }
    }
}
