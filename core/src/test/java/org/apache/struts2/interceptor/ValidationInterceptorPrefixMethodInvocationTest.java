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

import org.apache.struts2.action.Action;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.ActionProxy;
import org.apache.struts2.ActionSupport;
import org.apache.struts2.ObjectFactory;
import org.apache.struts2.Validateable;
import org.apache.struts2.XWorkTestCase;
import org.apache.struts2.config.entities.ActionConfig;
import org.apache.struts2.config.entities.InterceptorConfig;
import org.apache.struts2.mock.MockActionInvocation;
import org.apache.struts2.mock.MockActionProxy;
import org.apache.struts2.validator.ValidationInterceptor;
import org.easymock.EasyMock;
import org.springframework.aop.MethodBeforeAdvice;
import org.springframework.aop.framework.ProxyFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Test ValidationInterceptor's prefix method invocation capabilities.
 *
 * @author tm_jee
 * @version $Date$ $Id$
 */
public class ValidationInterceptorPrefixMethodInvocationTest extends XWorkTestCase {
    private ActionInvocation invocation;
    private String result;
    private String method;

    public void testPrefixMethodInvocation1() throws Exception {
        method = "save";
        result = Action.INPUT;

        ValidationInterceptor interceptor = create();
        String result = interceptor.intercept(invocation);

        assertEquals(Action.INPUT, result);
    }

    public void testPrefixMethodInvocation2() throws Exception {
        method = "save";
        result = "okok";

        ValidationInterceptor interceptor = create();
        String result = interceptor.intercept(invocation);

        assertEquals("okok", result);
    }

    public void testSecondPrefixMethodHiddenByProxyIsCalledOnceWithAdvice() throws Exception {
        List<String> calls = new ArrayList<>();
        ProxyFactory proxyFactory = new ProxyFactory(new HiddenValidateDoSaveAction(calls));
        proxyFactory.addAdvice((MethodBeforeAdvice) (method, args, target) -> {
            if (method.getName().startsWith("validate")) {
                calls.add("advice:" + method.getName());
            }
        });
        MockActionProxy actionProxy = new MockActionProxy();
        actionProxy.setActionName("action");
        actionProxy.setMethod("save");
        MockActionInvocation actionInvocation = new MockActionInvocation();
        actionInvocation.setProxy(actionProxy);
        actionInvocation.setAction(proxyFactory.getProxy());
        actionInvocation.setResultCode("okok");

        assertEquals("okok", create().intercept(actionInvocation));
        assertEquals(List.of("advice:validateDoSave", "validateDoSave", "advice:validate", "validate"), calls);
    }

    protected ValidationInterceptor create() {
        ObjectFactory objectFactory = container.getInstance(ObjectFactory.class);
        return (ValidationInterceptor) objectFactory.buildInterceptor(
            new InterceptorConfig.Builder("model", ValidationInterceptor.class.getName()).build(), new HashMap<>());
    }

    /**
     * The prefixed method is on no interface, so a JDK dynamic proxy does not have it.
     */
    public static class HiddenValidateDoSaveAction extends ActionSupport {
        private final List<String> calls;

        public HiddenValidateDoSaveAction(List<String> calls) {
            this.calls = calls;
        }

        @Override
        public void validate() {
            calls.add("validate");
        }

        public void validateDoSave() {
            calls.add("validateDoSave");
        }
    }

    private interface ValidateAction extends Action, Validateable, ValidationAware {
        @SuppressWarnings("unused")
        void validateDoSave();

        @SuppressWarnings("unused")
        void validateSubmit();

        String submit();
    }

    @Override
    protected void setUp() throws Exception {
        super.setUp();

        ActionConfig config = new ActionConfig.Builder("", "action", "").build();
        invocation = EasyMock.createNiceMock(ActionInvocation.class);
        ActionProxy proxy = EasyMock.createNiceMock(ActionProxy.class);
        ValidateAction action = EasyMock.createNiceMock(ValidateAction.class);


        EasyMock.expect(invocation.getProxy()).andReturn(proxy).anyTimes();
        EasyMock.expect(invocation.getAction()).andReturn(action).anyTimes();
        EasyMock.expect(invocation.invoke()).andAnswer(() -> result).anyTimes();

        EasyMock.expect(proxy.getConfig()).andReturn(config).anyTimes();
        EasyMock.expect(proxy.getMethod()).andAnswer(() -> method).anyTimes();


        EasyMock.replay(invocation);
        EasyMock.replay(action);
        EasyMock.replay(proxy);

        ActionContext.of()
            .withActionInvocation(invocation)
            .bind();
    }
}
