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

import com.mockobjects.dynamic.Mock;
import junit.framework.TestCase;
import org.apache.struts2.action.Action;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.ActionProxy;
import org.apache.struts2.Preparable;
import org.apache.struts2.SimpleFooAction;
import org.apache.struts2.mock.MockActionInvocation;
import org.apache.struts2.mock.MockActionProxy;
import org.apache.struts2.ognl.StrutsProxyCacheFactory;
import org.apache.struts2.util.StrutsProxyService;
import org.springframework.aop.framework.ProxyFactory;

import static org.easymock.EasyMock.createMock;
import static org.easymock.EasyMock.expect;
import static org.easymock.EasyMock.expectLastCall;
import static org.easymock.EasyMock.replay;
import static org.easymock.EasyMock.verify;


/**
 * Unit test for PrepareInterceptor.
 *
 * @author Claus Ibsen
 * @author tm_jee
 */
public class PrepareInterceptorTest extends TestCase {

    private Mock mock;
    private PrepareInterceptor interceptor;

    ActionInterface mockAction;

    public void testPrepareCalledDefault() throws Exception {
        MockActionInvocation mai = new MockActionInvocation();
        MockActionProxy mockActionProxy = new MockActionProxy();
        mockActionProxy.setMethod("execute");
        mai.setProxy(mockActionProxy);
        mai.setAction(mock.proxy());
        mock.expect("prepare");

        interceptor.intercept(mai);
    }

    public void testPrepareCalledFalse() throws Exception {
        MockActionInvocation mai = new MockActionInvocation();
        MockActionProxy mockActionProxy = new MockActionProxy();
        mockActionProxy.setMethod("execute");
        mai.setProxy(mockActionProxy);
        mai.setAction(mock.proxy());

        interceptor.setAlwaysInvokePrepare("false");
        interceptor.intercept(mai);
    }

    public void testPrepareCalledTrue() throws Exception {
        MockActionInvocation mai = new MockActionInvocation();
        MockActionProxy mockActionProxy = new MockActionProxy();
        mockActionProxy.setMethod("execute");
        mai.setProxy(mockActionProxy);
        mai.setAction(mock.proxy());
        mock.expect("prepare");

        interceptor.setAlwaysInvokePrepare("true");
        interceptor.intercept(mai);
    }

    public void testFirstCallPrepareDoIsTrue() throws Exception {
        MockActionInvocation mai = new MockActionInvocation();
        MockActionProxy mockActionProxy = new MockActionProxy();
        mockActionProxy.setMethod("submit");
        mai.setProxy(mockActionProxy);
        mai.setAction(mock.proxy());
        mock.expect("prepareSubmit");
        mock.expect("prepare");

        interceptor.setFirstCallPrepareDo("true");
        interceptor.intercept(mai);
    }

    public void testFirstCallPrepareDoIsFalse() throws Exception {
        MockActionInvocation mai = new MockActionInvocation();
        MockActionProxy mockActionProxy = new MockActionProxy();
        mockActionProxy.setMethod("submit");
        mai.setProxy(mockActionProxy);
        mai.setAction(mock.proxy());
        mock.expect("prepare");
        mock.expect("prepareSubmit");

        interceptor.setFirstCallPrepareDo("false");
        interceptor.intercept(mai);
    }

    public void testNoPrepareCalled() throws Exception {
        MockActionInvocation mai = new MockActionInvocation();
        mai.setAction(new SimpleFooAction());

        interceptor.doIntercept(mai);
    }

    public void testPrefixInvocation1() throws Exception {


        ActionProxy mockActionProxy = createMock(ActionProxy.class);

        expect(mockActionProxy.getMethod()).andStubReturn("submit");


        ActionInvocation mockActionInvocation = createMock(ActionInvocation.class);

        expect(mockActionInvocation.getAction()).andStubReturn(mockAction);
        expect(mockActionInvocation.invoke()).andStubReturn("okok");
        expect(mockActionInvocation.getProxy()).andStubReturn(mockActionProxy);

        mockAction.prepareSubmit();
        expectLastCall().times(1);
        mockAction.prepare();
        expectLastCall().times(1);

        replay(mockAction, mockActionProxy, mockActionInvocation);

        String result = interceptor.intercept(mockActionInvocation);

        assertEquals("okok", result);

        verify(mockAction, mockActionProxy, mockActionInvocation);
    }

    public void testPrefixInvocation2() throws Exception {


        ActionProxy mockActionProxy = createMock(ActionProxy.class);

        expect(mockActionProxy.getMethod()).andStubReturn("save");


        ActionInvocation mockActionInvocation = createMock(ActionInvocation.class);

        expect(mockActionInvocation.getAction()).andStubReturn(mockAction);
        expect(mockActionInvocation.invoke()).andStubReturn("okok");
        expect(mockActionInvocation.getProxy()).andStubReturn(mockActionProxy);

        mockAction.prepare();
        expectLastCall().times(1);

        replay(mockAction, mockActionProxy, mockActionInvocation);

        String result = interceptor.intercept(mockActionInvocation);

        assertEquals("okok", result);

        verify(mockAction, mockActionProxy, mockActionInvocation);
    }


    public void testPrepareThrowException() {
        MockActionInvocation mai = new MockActionInvocation();
        MockActionProxy mockActionProxy = new MockActionProxy();
        mockActionProxy.setMethod("submit");
        mai.setProxy(mockActionProxy);
        mai.setAction(mock.proxy());

        IllegalAccessException illegalAccessException = new IllegalAccessException();
        mock.expectAndThrow("prepareSubmit", illegalAccessException);
        mock.matchAndThrow("prepare", new RuntimeException());

        try {
            interceptor.intercept(mai);
            fail("Should not have reached this point.");
        } catch (Throwable t) {
            assertSame(illegalAccessException, t);
        }
    }

    public void testPrefixedMethodHiddenByProxyIsCalledOnce() throws Exception {
        HiddenPrepareAction action = new HiddenPrepareAction();

        interceptor.intercept(invocationOf(new ProxyFactory(action).getProxy(), "submit"));

        assertEquals("prepareSubmit prepare ", action.calls.toString());
    }

    public void testExceptionOfPrefixedMethodHiddenByProxyIsNotWrapped() {
        Object proxiedAction = new ProxyFactory(new HiddenPrepareAction()).getProxy();

        try {
            interceptor.intercept(invocationOf(proxiedAction, "fail"));
            fail("Should not have reached this point.");
        } catch (Exception e) {
            assertSame(HiddenPrepareAction.FAILURE, e);
        }
    }

    private MockActionInvocation invocationOf(Object action, String method) {
        MockActionProxy actionProxy = new MockActionProxy();
        actionProxy.setMethod(method);
        MockActionInvocation invocation = new MockActionInvocation();
        invocation.setProxy(actionProxy);
        invocation.setAction(action);
        return invocation;
    }

    @Override
    protected void setUp() throws Exception {
        mock = new Mock(ActionInterface.class);
        interceptor = new PrepareInterceptor();
        interceptor.setProxyService(new StrutsProxyService(new StrutsProxyCacheFactory<>("1000", "basic")));
        mockAction = createMock(ActionInterface.class);
    }


    @Override
    protected void tearDown() throws Exception {
        mockAction = null;
        mock.verify();
    }


    /**
     * Simple interface to test prefix action invocation
     * eg. prepareSubmit(), prepareSave() etc.
     *
     * @author tm_jee
     */
    public interface ActionInterface extends Action, Preparable {
        void prepareSubmit() throws Exception;
    }

    /**
     * The prefixed methods are on no interface, so a JDK dynamic proxy does not have them.
     */
    public static class HiddenPrepareAction implements Preparable {
        private static final Exception FAILURE = new Exception("prepareFail");

        private final StringBuilder calls = new StringBuilder();

        @Override
        public void prepare() {
            calls.append("prepare ");
        }

        public void prepareSubmit() {
            calls.append("prepareSubmit ");
        }

        public void prepareFail() throws Exception {
            throw FAILURE;
        }
    }

}
