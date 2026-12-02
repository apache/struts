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
package org.apache.struts2.interceptor;

import org.aopalliance.intercept.Joinpoint;
import org.aopalliance.intercept.MethodInterceptor;
import org.apache.logging.log4j.Level;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.ModelDriven;
import org.apache.struts2.XWorkJUnit4TestCase;
import org.apache.struts2.forward.ForwardContext;
import org.apache.struts2.forward.ForwardParameter;
import org.apache.struts2.test.LogCapture;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.ValueStackFactory;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.aop.framework.ProxyFactory;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ForwardParametersInterceptorTest extends XWorkJUnit4TestCase {

    private ForwardParametersInterceptor interceptor;
    private ActionContext context;
    private ActionInvocation invocation;
    private ValueStack stack;

    @Before
    @Override
    public void setUp() throws Exception {
        super.setUp();
        interceptor = container.inject(ForwardParametersInterceptor.class);
        stack = container.getInstance(ValueStackFactory.class).createValueStack();
        context = ActionContext.of(stack.getContext()).withLocale(Locale.US).bind();
        invocation = mock(ActionInvocation.class);
        when(invocation.getInvocationContext()).thenReturn(context);
        when(invocation.getStack()).thenReturn(stack);
        when(invocation.invoke()).thenReturn("success");
    }

    @After
    @Override
    public void tearDown() throws Exception {
        ActionContext.clear();
        super.tearDown();
    }

    @Test
    public void setsValueOnAnnotatedSetter() throws Exception {
        HandoffAction action = new HandoffAction();

        String result = intercept(action, Map.of("userId", 42L));

        assertThat(result).isEqualTo("success");
        assertThat(action.getUserId()).isEqualTo(42L);
    }

    @Test
    public void dropsValueWithoutAnnotationAndWarns() throws Exception {
        HandoffAction action = new HandoffAction();

        try (LogCapture log = new LogCapture(ForwardParametersInterceptor.class)) {
            intercept(action, Map.of("plain", "value"));

            assertThat(action.getPlain()).isNull();
            assertThat(log.messages(Level.WARN)).singleElement().asString()
                    .contains("plain").contains(HandoffAction.class.getName());
        }
    }

    @Test
    public void ignoresNestedNamesAndModel() throws Exception {
        ModelHandoffAction action = new ModelHandoffAction();
        stack.push(action);
        stack.push(action.getModel());

        try (LogCapture log = new LogCapture(ForwardParametersInterceptor.class)) {
            intercept(action, Map.of("name", "top", "model.name", "nested"));

            assertThat(action.getModel().getName()).isNull();
            assertThat(log.messages(Level.WARN)).hasSize(2)
                    .anySatisfy(message -> assertThat(message).contains("[name]"))
                    .anySatisfy(message -> assertThat(message).contains("[model.name]"));
        }
    }

    @Test
    public void removesHandoffBeforeInvokingTheRestOfTheStack() throws Exception {
        HandoffAction action = new HandoffAction();
        Map<String, Object> seenByRestOfStack = new HashMap<>();
        when(invocation.invoke()).thenAnswer(call -> {
            seenByRestOfStack.put("handoff", context.get(ForwardContext.HANDOFF));
            return "success";
        });

        intercept(action, Map.of("userId", 42L));

        assertThat(action.getUserId()).isEqualTo(42L);
        assertThat(seenByRestOfStack).containsEntry("handoff", null);
        assertThat(context.get(ForwardContext.HANDOFF)).isNull();
    }

    @Test
    public void convertsWhenTypesDiffer() throws Exception {
        HandoffAction action = new HandoffAction();

        intercept(action, Map.of("userId", "42"));

        assertThat(action.getUserId()).isEqualTo(42L);
    }

    @Test
    public void dropsUnconvertibleOrNullPrimitiveAndWarns() throws Exception {
        HandoffAction action = new HandoffAction();
        Map<String, Object> handoff = new HashMap<>();
        handoff.put("userId", "abc");
        handoff.put("count", null);

        try (LogCapture log = new LogCapture(ForwardParametersInterceptor.class)) {
            String result = intercept(action, handoff);

            assertThat(result).isEqualTo("success");
            assertThat(action.getUserId()).isZero();
            assertThat(action.getCount()).isEqualTo(5);
            assertThat(log.messages(Level.WARN)).hasSize(2)
                    .anySatisfy(message -> assertThat(message).contains("userId"))
                    .anySatisfy(message -> assertThat(message).contains("count"));
        }
        verify(invocation).invoke();
    }

    @Test
    public void readsAnnotationFromUltimateTargetClass() throws Exception {
        HandoffAction target = new HandoffAction();
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.setProxyTargetClass(true);
        proxyFactory.addAdvice((MethodInterceptor) Joinpoint::proceed);
        HandoffAction proxied = (HandoffAction) proxyFactory.getProxy();

        intercept(proxied, Map.of("userId", 42L));

        assertThat(target.getUserId()).isEqualTo(42L);
    }

    @Test
    public void noHandoffIsANoOp() throws Exception {
        HandoffAction action = new HandoffAction();
        when(invocation.getAction()).thenReturn(action);

        try (LogCapture log = new LogCapture(ForwardParametersInterceptor.class)) {
            String result = interceptor.intercept(invocation);

            assertThat(result).isEqualTo("success");
            assertThat(action.getUserId()).isZero();
            assertThat(log.messages(Level.WARN)).isEmpty();
        }
        verify(invocation).invoke();
    }

    private String intercept(Object action, Map<String, Object> handoff) throws Exception {
        when(invocation.getAction()).thenReturn(action);
        context.put(ForwardContext.HANDOFF, handoff);
        return interceptor.intercept(invocation);
    }

    public static class HandoffAction {

        private long userId;
        private String plain;
        private int count = 5;

        public long getUserId() {
            return userId;
        }

        @ForwardParameter
        public void setUserId(long userId) {
            this.userId = userId;
        }

        public String getPlain() {
            return plain;
        }

        public void setPlain(String plain) {
            this.plain = plain;
        }

        public int getCount() {
            return count;
        }

        @ForwardParameter
        public void setCount(int count) {
            this.count = count;
        }
    }

    public static class ModelHandoffAction implements ModelDriven<HandoffModel> {

        private final HandoffModel model = new HandoffModel();

        @Override
        public HandoffModel getModel() {
            return model;
        }
    }

    public static class HandoffModel {

        private String name;

        public String getName() {
            return name;
        }

        @ForwardParameter
        public void setName(String name) {
            this.name = name;
        }
    }
}
