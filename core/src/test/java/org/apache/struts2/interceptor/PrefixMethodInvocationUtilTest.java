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

import org.apache.struts2.ActionInvocation;
import org.apache.struts2.ActionProxy;
import org.apache.struts2.Preparable;
import org.apache.struts2.mock.MockActionInvocation;
import org.apache.struts2.mock.MockActionProxy;
import org.apache.struts2.ognl.StrutsProxyCacheFactory;
import org.apache.struts2.util.ProxyService;
import org.apache.struts2.util.StrutsProxyService;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.support.DelegatingIntroductionInterceptor;
import junit.framework.TestCase;
import static org.easymock.EasyMock.*;

import java.lang.reflect.Method;

/**
 * Test case for PrefixMethodInovcationUtil.
 *
 * @author tm_jee
 * @version $Date$ $Id$
 */
public class PrefixMethodInvocationUtilTest extends TestCase {

	// === capitalizeMethodName ===
	public void testCapitalizeMethodName() throws Exception {
		assertEquals("SomeMethod",
				PrefixMethodInvocationUtil.capitalizeMethodName("someMethod"));
		assertEquals("AnotherMethod",
				PrefixMethodInvocationUtil.capitalizeMethodName("anotherMethod"));
	}

	// === getPrefixMethod ===
	public void testGetPrefixMethod1() throws Exception {
		Object action = new PrefixMethodInvocationUtilTest.Action1();
		Method m = PrefixMethodInvocationUtil.getPrefixedMethod(
				new String[] { "prepare", "prepareDo" }, "save", action);
		assertNotNull(m);
		assertEquals(m.getName(), "prepareSave");
	}

	public void testGetPrefixMethod2() throws Exception {
		Object action = new PrefixMethodInvocationUtilTest.Action1();
		Method m = PrefixMethodInvocationUtil.getPrefixedMethod(
				new String[] { "prepare", "prepareDo" }, "submit", action);
		assertNotNull(m);
		assertEquals(m.getName(), "prepareSubmit");
	}

	public void testGetPrefixMethod3() throws Exception {
		Object action = new PrefixMethodInvocationUtilTest.Action1();
		Method m = PrefixMethodInvocationUtil.getPrefixedMethod(
				new String[] { "prepare", "prepareDo" }, "cancel", action);
		assertNotNull(m);
		assertEquals(m.getName(), "prepareDoCancel");
	}

	public void testGetPrefixMethod4() throws Exception {
		Object action = new PrefixMethodInvocationUtilTest.Action1();
		Method m = PrefixMethodInvocationUtil.getPrefixedMethod(
				new String[] { "prepare", "prepareDo" }, "noSuchMethod", action);
		assertNull(m);
	}

	public void testGetPrefixMethod5() throws Exception {
		Object action = new PrefixMethodInvocationUtilTest.Action1();
		Method m = PrefixMethodInvocationUtil.getPrefixedMethod(
				new String[] { "noSuchPrefix", "noSuchPrefixDo" }, "save", action);
		assertNull(m);
	}


	// === invokePrefixMethod ===
	public void testInvokePrefixMethod1() throws Exception {
		PrefixMethodInvocationUtilTest.Action1 action = new PrefixMethodInvocationUtilTest.Action1();

		// ActionProxy
		ActionProxy mockActionProxy = (ActionProxy) createMock(ActionProxy.class);

		expect(mockActionProxy.getMethod()).andStubReturn("save");


		// ActionInvocation
		ActionInvocation mockActionInvocation = (ActionInvocation) createMock(ActionInvocation.class);

		expect(mockActionInvocation.getAction()).andStubReturn(action);
		expect(mockActionInvocation.getProxy()).andStubReturn(mockActionProxy);

		replay(mockActionProxy, mockActionInvocation);


		PrefixMethodInvocationUtil.invokePrefixMethod(
				mockActionInvocation,
				new String[] { "prepare", "prepareDo" });

		assertTrue(action.prepareSaveInvoked);
		assertFalse(action.prepareDoSaveInvoked);
		assertFalse(action.prepareSubmitInvoked);
		assertFalse(action.prepareDoCancelInvoked);

		verify(mockActionProxy, mockActionInvocation);
	}

	public void testInvokePrefixMethod2() throws Exception {
		PrefixMethodInvocationUtilTest.Action1 action = new PrefixMethodInvocationUtilTest.Action1();

		// ActionProxy
		ActionProxy mockActionProxy = (ActionProxy) createMock(ActionProxy.class);
		expect(mockActionProxy.getMethod()).andStubReturn("submit");


		// ActionInvocation
		ActionInvocation mockActionInvocation = (ActionInvocation) createMock(ActionInvocation.class);

		expect(mockActionInvocation.getAction()).andStubReturn(action);
		expect(mockActionInvocation.getProxy()).andStubReturn(mockActionProxy);

		replay(mockActionProxy, mockActionInvocation);

		PrefixMethodInvocationUtil.invokePrefixMethod(
				mockActionInvocation,
				new String[] { "prepare", "prepareDo" });


		assertFalse(action.prepareSaveInvoked);
		assertFalse(action.prepareDoSaveInvoked);
		assertTrue(action.prepareSubmitInvoked);
		assertFalse(action.prepareDoCancelInvoked);

		verify(mockActionProxy, mockActionInvocation);
	}

	public void testInvokePrefixMethod3() throws Exception {
		PrefixMethodInvocationUtilTest.Action1 action = new PrefixMethodInvocationUtilTest.Action1();

		// ActionProxy
		ActionProxy mockActionProxy = (ActionProxy) createMock(ActionProxy.class);

		expect(mockActionProxy.getMethod()).andStubReturn("cancel");

		// ActionInvocation
		ActionInvocation mockActionInvocation = (ActionInvocation) createMock(ActionInvocation.class);

        expect(mockActionInvocation.getAction()).andStubReturn(action);
        expect(mockActionInvocation.getProxy()).andStubReturn(mockActionProxy);

		replay(mockActionProxy, mockActionInvocation);

		PrefixMethodInvocationUtil.invokePrefixMethod(
				mockActionInvocation,
				new String[] { "prepare", "prepareDo" });


		assertFalse(action.prepareSaveInvoked);
		assertFalse(action.prepareDoSaveInvoked);
		assertFalse(action.prepareSubmitInvoked);
		assertTrue(action.prepareDoCancelInvoked);

		verify(mockActionProxy, mockActionInvocation);
	}

	public void testInvokePrefixMethod4() throws Exception {
		PrefixMethodInvocationUtilTest.Action1 action = new PrefixMethodInvocationUtilTest.Action1();

		// ActionProxy
        ActionProxy mockActionProxy = (ActionProxy) createMock(ActionProxy.class);

        expect(mockActionProxy.getMethod()).andStubReturn("noSuchMethod");


		// ActionInvocation
        ActionInvocation mockActionInvocation = (ActionInvocation) createMock(ActionInvocation.class);

        expect(mockActionInvocation.getAction()).andStubReturn(action);
        expect(mockActionInvocation.getProxy()).andStubReturn(mockActionProxy);

        replay(mockActionProxy, mockActionInvocation);


		PrefixMethodInvocationUtil.invokePrefixMethod(
				mockActionInvocation,
				new String[] { "prepare", "prepareDo" });

		assertFalse(action.prepareSaveInvoked);
		assertFalse(action.prepareDoSaveInvoked);
		assertFalse(action.prepareSubmitInvoked);
		assertFalse(action.prepareDoCancelInvoked);

		verify(mockActionProxy, mockActionInvocation);
	}

	public void testInvokePrefixMethod5() throws Exception {
		PrefixMethodInvocationUtilTest.Action1 action = new PrefixMethodInvocationUtilTest.Action1();

		// ActionProxy
        ActionProxy mockActionProxy = (ActionProxy) createMock(ActionProxy.class);

		expect(mockActionProxy.getMethod()).andStubReturn("save");


		// ActionInvocation
        ActionInvocation mockActionInvocation = (ActionInvocation) createMock(ActionInvocation.class);

        expect(mockActionInvocation.getAction()).andStubReturn(action);
        expect(mockActionInvocation.getProxy()).andStubReturn(mockActionProxy);

        replay(mockActionProxy, mockActionInvocation);


		PrefixMethodInvocationUtil.invokePrefixMethod(
				mockActionInvocation,
				new String[] { "noSuchPrefix", "noSuchPrefixDo" });

		assertFalse(action.prepareSaveInvoked);
		assertFalse(action.prepareDoSaveInvoked);
		assertFalse(action.prepareSubmitInvoked);
		assertFalse(action.prepareDoCancelInvoked);

		verify(mockActionProxy, mockActionInvocation);
	}


	public void testInvokePrefixMethodHiddenByProxy() throws Exception {
		Action1 action = new Action1();

		invokePrefixMethod(new ProxyFactory(action).getProxy(), "save");

		assertTrue(action.prepareSaveInvoked);
		assertFalse(action.prepareDoSaveInvoked);
	}

	public void testInvokeSecondPrefixMethodHiddenByProxy() throws Exception {
		Action1 action = new Action1();

		invokePrefixMethod(new ProxyFactory(action).getProxy(), "cancel");

		assertTrue(action.prepareDoCancelInvoked);
	}

	public void testInvokePrefixMethodThatOnlyTheProxyHas() throws Exception {
		Action1 action = new Action1();
		CancelPreparer introduced = createStrictMock(CancelPreparer.class);
		introduced.prepareCancel();
		replay(introduced);
		ProxyFactory proxyFactory = new ProxyFactory(action);
		proxyFactory.addAdvice(new DelegatingIntroductionInterceptor(introduced));

		invokePrefixMethod(proxyFactory.getProxy(), "cancel");

		assertFalse(action.prepareDoCancelInvoked);
		verify(introduced);
	}

	public void testInvokePrefixMethodOfDefaultMethod() throws Exception {
		Action1 action = new Action1();

		invokePrefixMethod(action, null);

		assertTrue(action.prepareExecuteInvoked);
	}

	public void testInvokePrefixMethodOfActionItselfDirectly() throws Exception {
		Action1 action = new Action1();
		ProxyService proxyService = createStrictMock(ProxyService.class);
		proxyService.methodLookupClass(action);
		expectLastCall().andReturn(Action1.class);
		replay(proxyService);

		invokePrefixMethod(action, "save", proxyService);

		assertTrue(action.prepareSaveInvoked);
		verify(proxyService);
	}

	private void invokePrefixMethod(Object action, String methodName) throws Exception {
		invokePrefixMethod(action, methodName, new StrutsProxyService(new StrutsProxyCacheFactory<>("1000", "basic")));
	}

	private void invokePrefixMethod(Object action, String methodName, ProxyService proxyService) throws Exception {
		MockActionProxy actionProxy = new MockActionProxy();
		actionProxy.setMethod(methodName);
		MockActionInvocation actionInvocation = new MockActionInvocation();
		actionInvocation.setProxy(actionProxy);
		actionInvocation.setAction(action);

		PrefixMethodInvocationUtil.invokePrefixMethod(
				actionInvocation,
				new String[] { "prepare", "prepareDo" },
				proxyService);
	}

	public interface CancelPreparer {
		void prepareCancel();
	}

	/**
	 * Just a simple object for testing method invocation on its methods.
	 *
	 * @author tm_jee
	 * @version $Date$ $Id$
	 */
	public static class Action1 implements Preparable {

		boolean prepareExecuteInvoked = false;
		boolean prepareSaveInvoked = false;
		boolean prepareDoSaveInvoked = false;
		boolean prepareSubmitInvoked = false;
		boolean prepareDoCancelInvoked = false;


		@Override
		public void prepare() {
		}

		// default method
		public void prepareExecute() {
			prepareExecuteInvoked = true;
		}

		// save
		public void prepareSave() {
			prepareSaveInvoked = true;
		}
		public void prepareDoSave() {
			prepareDoSaveInvoked = true;
		}

		// submit
		public void prepareSubmit() {
			prepareSubmitInvoked = true;
		}

		// cancel
		public void prepareDoCancel() {
			prepareDoCancelInvoked = true;
		}
	}
}
