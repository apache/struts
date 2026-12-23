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
import org.apache.struts2.ActionSupport;
import org.apache.struts2.mock.MockActionInvocation;
import org.apache.struts2.security.DefaultAcceptedPatternsChecker;
import org.apache.struts2.security.DefaultExcludedPatternsChecker;
import jakarta.servlet.http.Cookie;
import org.apache.struts2.ServletActionContext;
import org.apache.struts2.StrutsException;
import org.apache.struts2.StrutsInternalTestCase;
import org.apache.struts2.action.CookiesAware;
import org.apache.struts2.ModelDriven;
import org.apache.struts2.interceptor.parameter.GuardedParameterBinding;
import org.apache.struts2.interceptor.parameter.ParameterAllowlister;
import org.apache.struts2.interceptor.parameter.ParameterAuthorizer;
import org.apache.struts2.interceptor.parameter.StrutsParameter;
import org.apache.struts2.ognl.OgnlUtil;
import org.apache.struts2.ognl.ThreadAllowlist;
import org.apache.struts2.test.LogCapture;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.reflection.ReflectionContextState;
import org.apache.logging.log4j.Level;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.easymock.EasyMock.createMock;
import static org.easymock.EasyMock.expect;
import static org.easymock.EasyMock.replay;
import static org.easymock.EasyMock.verify;

public class CookieInterceptorTest extends StrutsInternalTestCase {

    @Override
    protected Class<?>[] allowlistedFixtureClasses() {
        return new Class<?>[]{MockActionWithCookieAware.class, ModelDrivenActionWithNestedMember.class, ActionWithUser.class,
                SanityAction.class, CustomerAction.class, OrderAction.class, Order.class, InvoiceAction.class, Invoice.class,
                AccountAction.class, SecretAction.class};
    }

    /**
     * These tests construct {@link CookieInterceptor} via {@code new} rather than the DI container, so the
     * {@code @StrutsParameter} authorization gate added in WW-5627 has no injected services. We supply explicit
     * pass-through lambdas to mirror the default-config behavior these tests assume ({@code requireAnnotations=false}).
     */
    private void disableAuthorizationGate(CookieInterceptor interceptor) {
        interceptor.setOgnlUtil(container.getInstance(OgnlUtil.class));
        interceptor.setParameterAuthorizer((name, target, action) -> true);
        interceptor.setParameterAllowlister((name, target) -> {});
        interceptor.setGuardedParameterBinding(new GuardedParameterBinding());
    }

    public void testIntercepDefault() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(
            new Cookie("cookie1", "cookie1value"),
            new Cookie("cookie2", "cookie2value"),
            new Cookie("cookie3", "cookie3value")
        );
        ServletActionContext.setRequest(request);

        MockActionWithCookieAware action = new MockActionWithCookieAware();

        ActionContext.getContext().getValueStack().push(action);

        ActionInvocation invocation = (ActionInvocation) createMock(ActionInvocation.class);

        expect(invocation.getAction()).andReturn(action);
        expect(invocation.invoke()).andReturn(Action.SUCCESS);

        replay(invocation);

        // by default the interceptor doesn't accept any cookies
        CookieInterceptor interceptor = new CookieInterceptor();
        interceptor.setExcludedPatternsChecker(new DefaultExcludedPatternsChecker());
        interceptor.setAcceptedPatternsChecker(new DefaultAcceptedPatternsChecker());
        disableAuthorizationGate(interceptor);

        interceptor.intercept(invocation);

        assertTrue(action.getCookiesMap().isEmpty());
        assertNull(action.getCookie1(), null);
        assertNull(action.getCookie2(), null);
        assertNull(action.getCookie3(), null);
        assertNull(ActionContext.getContext().getValueStack().findValue("cookie1"));
        assertNull(ActionContext.getContext().getValueStack().findValue("cookie2"));
        assertNull(ActionContext.getContext().getValueStack().findValue("cookie3"));

        verify(invocation);
    }

    public void testInterceptAll1() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(
            new Cookie("cookie1", "cookie1value"),
            new Cookie("cookie2", "cookie2value"),
            new Cookie("cookie3", "cookie3value")
        );
        ServletActionContext.setRequest(request);

        MockActionWithCookieAware action = new MockActionWithCookieAware();

        ActionContext.getContext().getValueStack().push(action);

        ActionInvocation invocation = (ActionInvocation) createMock(ActionInvocation.class);

        expect(invocation.getAction()).andReturn(action);
        expect(invocation.invoke()).andReturn(Action.SUCCESS);

        replay(invocation);

        CookieInterceptor interceptor = new CookieInterceptor();
        interceptor.setExcludedPatternsChecker(new DefaultExcludedPatternsChecker());
        interceptor.setAcceptedPatternsChecker(new DefaultAcceptedPatternsChecker());
        disableAuthorizationGate(interceptor);
        interceptor.setCookiesName("*");
        interceptor.setCookiesValue("*");
        interceptor.intercept(invocation);

        assertFalse(action.getCookiesMap().isEmpty());
        assertEquals(action.getCookiesMap().size(), 3);
        assertEquals(action.getCookiesMap().get("cookie1"), "cookie1value");
        assertEquals(action.getCookiesMap().get("cookie2"), "cookie2value");
        assertEquals(action.getCookiesMap().get("cookie3"), "cookie3value");
        assertEquals(action.getCookie1(), "cookie1value");
        assertEquals(action.getCookie2(), "cookie2value");
        assertEquals(action.getCookie3(), "cookie3value");
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie1"), "cookie1value");
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie2"), "cookie2value");
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie3"), "cookie3value");

        verify(invocation);
    }


    public void testInterceptAll2() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(
            new Cookie("cookie1", "cookie1value"),
            new Cookie("cookie2", "cookie2value"),
            new Cookie("cookie3", "cookie3value")
        );
        ServletActionContext.setRequest(request);

        MockActionWithCookieAware action = new MockActionWithCookieAware();

        ActionContext.getContext().getValueStack().push(action);

        ActionInvocation invocation = (ActionInvocation) createMock(ActionInvocation.class);
        expect(invocation.getAction()).andReturn(action);
        expect(invocation.invoke()).andReturn(Action.SUCCESS);

        replay(invocation);

        CookieInterceptor interceptor = new CookieInterceptor();
        interceptor.setExcludedPatternsChecker(new DefaultExcludedPatternsChecker());
        interceptor.setAcceptedPatternsChecker(new DefaultAcceptedPatternsChecker());
        disableAuthorizationGate(interceptor);
        interceptor.setCookiesName("cookie1, cookie2, cookie3");
        interceptor.setCookiesValue("cookie1value, cookie2value, cookie3value");
        interceptor.intercept(invocation);

        assertFalse(action.getCookiesMap().isEmpty());
        assertEquals(action.getCookiesMap().size(), 3);
        assertEquals(action.getCookiesMap().get("cookie1"), "cookie1value");
        assertEquals(action.getCookiesMap().get("cookie2"), "cookie2value");
        assertEquals(action.getCookiesMap().get("cookie3"), "cookie3value");
        assertEquals(action.getCookie1(), "cookie1value");
        assertEquals(action.getCookie2(), "cookie2value");
        assertEquals(action.getCookie3(), "cookie3value");
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie1"), "cookie1value");
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie2"), "cookie2value");
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie3"), "cookie3value");

        verify(invocation);
    }

    public void testInterceptSelectedCookiesNameOnly1() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(
            new Cookie("cookie1", "cookie1value"),
            new Cookie("cookie2", "cookie2value"),
            new Cookie("cookie3", "cookie3value")
        );
        ServletActionContext.setRequest(request);

        MockActionWithCookieAware action = new MockActionWithCookieAware();

        ActionContext.getContext().getValueStack().push(action);

        ActionInvocation invocation = (ActionInvocation) createMock(ActionInvocation.class);
        expect(invocation.getAction()).andReturn(action);
        expect(invocation.invoke()).andReturn(Action.SUCCESS);

        replay(invocation);

        CookieInterceptor interceptor = new CookieInterceptor();
        interceptor.setExcludedPatternsChecker(new DefaultExcludedPatternsChecker());
        interceptor.setAcceptedPatternsChecker(new DefaultAcceptedPatternsChecker());
        disableAuthorizationGate(interceptor);
        interceptor.setCookiesName("cookie1, cookie3");
        interceptor.setCookiesValue("cookie1value, cookie2value, cookie3value");
        interceptor.intercept(invocation);

        assertFalse(action.getCookiesMap().isEmpty());
        assertEquals(action.getCookiesMap().size(), 2);
        assertEquals(action.getCookiesMap().get("cookie1"), "cookie1value");
        assertEquals(action.getCookiesMap().get("cookie2"), null);
        assertEquals(action.getCookiesMap().get("cookie3"), "cookie3value");
        assertEquals(action.getCookie1(), "cookie1value");
        assertEquals(action.getCookie2(), null);
        assertEquals(action.getCookie3(), "cookie3value");
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie1"), "cookie1value");
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie2"), null);
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie3"), "cookie3value");

        verify(invocation);
    }

    public void testInterceptSelectedCookiesNameOnly2() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(
            new Cookie("cookie1", "cookie1value"),
            new Cookie("cookie2", "cookie2value"),
            new Cookie("cookie3", "cookie3value")
        );
        ServletActionContext.setRequest(request);

        MockActionWithCookieAware action = new MockActionWithCookieAware();

        ActionContext.getContext().getValueStack().push(action);

        ActionInvocation invocation = (ActionInvocation) createMock(ActionInvocation.class);

        expect(invocation.getAction()).andReturn(action);
        expect(invocation.invoke()).andReturn(Action.SUCCESS);

        replay(invocation);

        CookieInterceptor interceptor = new CookieInterceptor();
        interceptor.setExcludedPatternsChecker(new DefaultExcludedPatternsChecker());
        interceptor.setAcceptedPatternsChecker(new DefaultAcceptedPatternsChecker());
        disableAuthorizationGate(interceptor);
        interceptor.setCookiesName("cookie1, cookie3");
        interceptor.setCookiesValue("*");
        interceptor.intercept(invocation);

        assertFalse(action.getCookiesMap().isEmpty());
        assertEquals(action.getCookiesMap().size(), 2);
        assertEquals(action.getCookiesMap().get("cookie1"), "cookie1value");
        assertEquals(action.getCookiesMap().get("cookie2"), null);
        assertEquals(action.getCookiesMap().get("cookie3"), "cookie3value");
        assertEquals(action.getCookie1(), "cookie1value");
        assertEquals(action.getCookie2(), null);
        assertEquals(action.getCookie3(), "cookie3value");
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie1"), "cookie1value");
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie2"), null);
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie3"), "cookie3value");

        verify(invocation);
    }

    public void testInterceptSelectedCookiesNameOnly3() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(
            new Cookie("cookie1", "cookie1value"),
            new Cookie("cookie2", "cookie2value"),
            new Cookie("cookie3", "cookie3value")
        );
        ServletActionContext.setRequest(request);

        MockActionWithCookieAware action = new MockActionWithCookieAware();

        ActionContext.getContext().getValueStack().push(action);

        ActionInvocation invocation = (ActionInvocation) createMock(ActionInvocation.class);
        expect(invocation.getAction()).andReturn(action);
        expect(invocation.invoke()).andReturn(Action.SUCCESS);

        replay(invocation);

        CookieInterceptor interceptor = new CookieInterceptor();
        interceptor.setExcludedPatternsChecker(new DefaultExcludedPatternsChecker());
        interceptor.setAcceptedPatternsChecker(new DefaultAcceptedPatternsChecker());
        disableAuthorizationGate(interceptor);
        interceptor.setCookiesName("cookie1, cookie3");
        interceptor.setCookiesValue("");
        interceptor.intercept(invocation);

        assertFalse(action.getCookiesMap().isEmpty());
        assertEquals(action.getCookiesMap().size(), 2);
        assertEquals(action.getCookiesMap().get("cookie1"), "cookie1value");
        assertEquals(action.getCookiesMap().get("cookie2"), null);
        assertEquals(action.getCookiesMap().get("cookie3"), "cookie3value");
        assertEquals(action.getCookie1(), "cookie1value");
        assertEquals(action.getCookie2(), null);
        assertEquals(action.getCookie3(), "cookie3value");
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie1"), "cookie1value");
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie2"), null);
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie3"), "cookie3value");

        verify(invocation);
    }


    public void testInterceptSelectedCookiesNameAndValue() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(
            new Cookie("cookie1", "cookie1value"),
            new Cookie("cookie2", "cookie2value"),
            new Cookie("cookie3", "cookie3value")
        );
        ServletActionContext.setRequest(request);

        MockActionWithCookieAware action = new MockActionWithCookieAware();

        ActionContext.getContext().getValueStack().push(action);

        ActionInvocation invocation = (ActionInvocation) createMock(ActionInvocation.class);
        expect(invocation.getAction()).andReturn(action);
        expect(invocation.invoke()).andReturn(Action.SUCCESS);

        replay(invocation);

        CookieInterceptor interceptor = new CookieInterceptor();
        interceptor.setExcludedPatternsChecker(new DefaultExcludedPatternsChecker());
        interceptor.setAcceptedPatternsChecker(new DefaultAcceptedPatternsChecker());
        disableAuthorizationGate(interceptor);
        interceptor.setCookiesName("cookie1, cookie3");
        interceptor.setCookiesValue("cookie1value");
        interceptor.intercept(invocation);

        assertFalse(action.getCookiesMap().isEmpty());
        assertEquals(action.getCookiesMap().size(), 1);
        assertEquals(action.getCookiesMap().get("cookie1"), "cookie1value");
        assertEquals(action.getCookiesMap().get("cookie2"), null);
        assertEquals(action.getCookiesMap().get("cookie3"), null);
        assertEquals(action.getCookie1(), "cookie1value");
        assertEquals(action.getCookie2(), null);
        assertEquals(action.getCookie3(), null);
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie1"), "cookie1value");
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie2"), null);
        assertEquals(ActionContext.getContext().getValueStack().findValue("cookie3"), null);

        verify(invocation);
    }

    public void testCookiesWithClassPollution() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        String pollution1 = "model['class']['classLoader']['jarPath']";
        String pollution2 = "model.class.classLoader.jarPath";
        String pollution3 = "class.classLoader.jarPath";
        String pollution4 = "class['classLoader']['jarPath']";
        String pollution5 = "model[\"class\"]['classLoader']['jarPath']";
        String pollution6 = "class[\"classLoader\"]['jarPath']";

        try {
            new Cookie(pollution1, "pollution1");
            fail("It shouldn't be possible to create cookie: " + pollution1);
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().startsWith("Cookie name \"" + pollution1 + "\" is a reserved token"));
        }

        try {
            new Cookie(pollution4, "pollution4");
            fail("It shouldn't be possible to create cookie: " + pollution4);
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().startsWith("Cookie name \"" + pollution4 + "\" is a reserved token"));
        }

        try {
            new Cookie(pollution5, "pollution5");
            fail("It shouldn't be possible to create cookie: " + pollution5);
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().startsWith("Cookie name \"" + pollution5 + "\" is a reserved token"));
        }

        try {
            new Cookie(pollution6, "pollution6");
            fail("It shouldn't be possible to create cookie: " + pollution6);
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().startsWith("Cookie name \"" + pollution6 + "\" is a reserved token"));
        }

        request.setCookies(
            new Cookie("pollution1", pollution1),
            new Cookie(pollution2, "pollution2"),
            new Cookie("pollution2", pollution2),
            new Cookie(pollution3, "pollution3"),
            new Cookie("pollution3", pollution3),
            new Cookie("pollution4", pollution4),
            new Cookie("pollution5", pollution5),
            new Cookie("pollution6", pollution6)
        );
        ServletActionContext.setRequest(request);

        final Map<String, Boolean> excludedName = new HashMap<String, Boolean>();

        CookieInterceptor interceptor = new CookieInterceptor() {
            @Override
            protected boolean isAcceptableName(String name) {
                boolean accepted = super.isAcceptableName(name);
                excludedName.put(name, accepted);
                return accepted;
            }
        };
        DefaultExcludedPatternsChecker excludedPatternsChecker = new DefaultExcludedPatternsChecker();
        excludedPatternsChecker.setAdditionalExcludePatterns(".*(^|\\.|\\[|'|\")class(\\.|\\[|'|\").*");
        interceptor.setExcludedPatternsChecker(excludedPatternsChecker);
        interceptor.setAcceptedPatternsChecker(new DefaultAcceptedPatternsChecker());
        disableAuthorizationGate(interceptor);
        interceptor.setCookiesName("*");

        MockActionInvocation invocation = new MockActionInvocation();
        invocation.setAction(new MockActionWithCookieAware());

        interceptor.intercept(invocation);

        //assertFalse(excludedName.get(pollution1));
        assertFalse(excludedName.get(pollution2));
        assertFalse(excludedName.get(pollution3));
        //assertFalse(excludedName.get(pollution4));
        //assertFalse(excludedName.get(pollution5));
//        assertFalse(excludedName.get(pollution6));
    }

    public void testCookiesWithStrutsInternalsAccess() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        String sessionCookieName = "session.userId";
        String sessionCookieValue = "session.userId=1";
        String appCookieName = "application.userId";
        String appCookieValue = "application.userId=1";
        String reqCookieName = "request.userId";
        String reqCookieValue = "request.userId=1";

        request.setCookies(
            new Cookie(sessionCookieName, "1"),
            new Cookie("1", sessionCookieValue),
            new Cookie(appCookieName, "1"),
            new Cookie("1", appCookieValue),
            new Cookie(reqCookieName, "1"),
            new Cookie("1", reqCookieValue)
        );
        ServletActionContext.setRequest(request);

        final Map<String, Boolean> excludedName = new HashMap<String, Boolean>();

        CookieInterceptor interceptor = new CookieInterceptor() {
            @Override
            protected boolean isAcceptableName(String name) {
                boolean accepted = super.isAcceptableName(name);
                excludedName.put(name, accepted);
                return accepted;
            }
        };
        interceptor.setExcludedPatternsChecker(new DefaultExcludedPatternsChecker());
        interceptor.setAcceptedPatternsChecker(new DefaultAcceptedPatternsChecker());
        disableAuthorizationGate(interceptor);
        interceptor.setCookiesName("*");

        MockActionInvocation invocation = new MockActionInvocation();
        invocation.setAction(new MockActionWithCookieAware());

        interceptor.intercept(invocation);

        assertFalse(excludedName.get(sessionCookieName));
        assertFalse(excludedName.get(appCookieName));
        assertFalse(excludedName.get(reqCookieName));
    }

    /**
     * A cookie whose name fails the accepted pattern is logged by name only, never with its value, and the
     * check covers every cookie of the request, not only the configured ones.
     */
    public void testRejectedCookieIsLoggedWithoutItsValue() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(
            new Cookie("__Host-session", "SESSION-VALUE-9f3a"),
            new Cookie("remember-me", "REMEMBER-VALUE-77c1"),
            new Cookie("cookie1", "cookie1value")
        );
        ServletActionContext.setRequest(request);

        MockActionWithCookieAware action = new MockActionWithCookieAware();
        ActionContext.getContext().getValueStack().push(action);

        ActionInvocation invocation = (ActionInvocation) createMock(ActionInvocation.class);
        expect(invocation.getAction()).andReturn(action);
        expect(invocation.invoke()).andReturn(Action.SUCCESS);
        replay(invocation);

        CookieInterceptor interceptor = new CookieInterceptor();
        interceptor.setExcludedPatternsChecker(new DefaultExcludedPatternsChecker());
        interceptor.setAcceptedPatternsChecker(new DefaultAcceptedPatternsChecker());
        disableAuthorizationGate(interceptor);
        interceptor.setCookiesName("cookie1");

        try (LogCapture logs = new LogCapture(CookieInterceptor.class)) {
            interceptor.intercept(invocation);

            List<String> warnings = logs.messages(Level.WARN);
            assertEquals(warnings.toString(), 2, warnings.size());
            assertTrue(warnings.toString(), warnings.stream().anyMatch(m -> m.contains("[__Host-session]")));
            assertTrue(warnings.toString(), warnings.stream().anyMatch(m -> m.contains("[remember-me]")));
            for (String message : logs.messages()) {
                assertFalse(message, message.contains("SESSION-VALUE-9f3a"));
                assertFalse(message, message.contains("REMEMBER-VALUE-77c1"));
            }
        }

        assertEquals(Collections.singletonMap("cookie1", "cookie1value"), action.getCookiesMap());
        assertEquals("cookie1value", action.getCookie1());
        verify(invocation);
    }

    /**
     * The DEBUG messages that echo an accepted cookie's name and value pass them through normalizeSpace,
     * as WW-5752 did for the other request-derived log messages.
     */
    public void testAcceptedCookieValueDoesNotInjectLineBreaksIntoDebugLog() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("cookie1", "a\r\n12:00:00 ERROR forged"));
        ServletActionContext.setRequest(request);

        MockActionWithCookieAware action = new MockActionWithCookieAware();
        ActionContext.getContext().getValueStack().push(action);

        ActionInvocation invocation = (ActionInvocation) createMock(ActionInvocation.class);
        expect(invocation.getAction()).andReturn(action);
        expect(invocation.invoke()).andReturn(Action.SUCCESS);
        replay(invocation);

        CookieInterceptor interceptor = new CookieInterceptor();
        interceptor.setExcludedPatternsChecker(new DefaultExcludedPatternsChecker());
        interceptor.setAcceptedPatternsChecker(new DefaultAcceptedPatternsChecker());
        disableAuthorizationGate(interceptor);
        interceptor.setCookiesName("*");

        try (LogCapture logs = new LogCapture(CookieInterceptor.class, Level.DEBUG)) {
            interceptor.intercept(invocation);

            assertFalse(logs.messages(Level.DEBUG).isEmpty());
            assertTrue(logs.messages().toString(), logs.messages().stream().anyMatch(m -> m.contains("12:00:00 ERROR forged")));
            for (String message : logs.messages()) {
                assertFalse(message, message.contains("\n") || message.contains("\r"));
            }
        }

        // only the log line is normalized; the bound value is unchanged
        assertEquals("a\r\n12:00:00 ERROR forged", action.getCookie1());
        verify(invocation);
    }

    public void testCookieIsBoundAsAParameter() {
        ValueStack stack = createMock(ValueStack.class);
        stack.setParameter("name", "value");
        replay(stack);
        CookieInterceptor interceptor = new CookieInterceptor();
        disableAuthorizationGate(interceptor);
        Map<String, String> cookiesMap = new HashMap<>();

        interceptor.populateCookieValueIntoStack("name", "value", cookiesMap, stack, new ActionSupport());

        verify(stack);
        assertEquals("value", cookiesMap.get("name"));
    }

    /**
     * WW-5710: a nested cookie path annotated on the ModelDriven action itself is authorized on the action, so the
     * allowlist has to be primed against the action as well, not only against the model.
     */
    public void testNestedCookieOnModelDrivenActionMemberPrimesAllowlist() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("address.city", "London"));
        ServletActionContext.setRequest(request);

        ModelDrivenActionWithNestedMember action = new ModelDrivenActionWithNestedMember();
        ActionContext.getContext().getValueStack().push(action);
        ActionContext.getContext().getValueStack().push(action.getModel());

        ActionInvocation invocation = (ActionInvocation) createMock(ActionInvocation.class);
        expect(invocation.getAction()).andReturn(action);
        expect(invocation.invoke()).andReturn(Action.SUCCESS);
        replay(invocation);

        CookieInterceptor interceptor = createCookieInterceptor();
        ThreadAllowlist threadAllowlist = container.getInstance(ThreadAllowlist.class);

        try {
            interceptor.intercept(invocation);
            assertTrue(threadAllowlist.getAllowlist().contains(Address.class));
            assertEquals("London", action.getAddress().getCity());
        } finally {
            threadAllowlist.clearAllowlist();
        }
        verify(invocation);
    }

    public void testCookieBindsThroughSetter() throws Exception {
        ActionWithUser action = new ActionWithUser();

        interceptCookie(createCookieInterceptor(), action, new Cookie("name", "Anna"));

        assertEquals("Anna", action.name);
    }

    public void testCookieBindsThroughNestedSetter() throws Exception {
        ActionWithUser action = new ActionWithUser();

        interceptCookie(createCookieInterceptor(), action, new Cookie("user.city", "Rome"));

        assertEquals("Rome", action.user.city);
    }

    public void testCookieDoesNotCallMethodNamedLikeThePropertyOnWrite() throws Exception {
        ActionWithUser action = new ActionWithUser();

        interceptCookie(createCookieInterceptor(), action, new Cookie("user.addTags", "a"));

        assertEquals(List.of(), action.user.calls);
    }

    public void testCookieDoesNotCallMethodNamedLikeThePropertyOnRead() throws Exception {
        ActionWithUser action = new ActionWithUser();

        interceptCookie(createCookieInterceptor(), action, new Cookie("user.deactivate.x", "1"));

        assertEquals(List.of(), action.user.calls);
    }

    public void testMethodExecutionIsDeniedWhileCookiesAreBound() throws Exception {
        List<Boolean> denied = new ArrayList<>();
        CookieInterceptor interceptor = configure(new CookieInterceptor() {
            @Override
            protected void populateCookieValueIntoStack(String cookieName, String cookieValue, Map<String, String> cookiesMap, ValueStack stack) {
                denied.add(isMethodExecutionDenied());
            }
        });

        interceptCookie(interceptor, new ActionWithUser(), new Cookie("name", "Anna"));

        assertEquals(List.of(true), denied);
    }

    public void testMethodExecutionIsAllowedAgainWhenCookiesAreInjectedAndActionInvoked() throws Exception {
        ActionWithUser action = new ActionWithUser();

        boolean deniedInInvoke = interceptCookie(createCookieInterceptor(), action, new Cookie("name", "Anna"));

        assertEquals(List.of(false), action.deniedInWithCookies);
        assertFalse(deniedInInvoke);
    }

    public void testMethodExecutionStaysDeniedWhenItWasDeniedBefore() throws Exception {
        setMethodExecutionDenied(true);

        interceptCookie(createCookieInterceptor(), new ActionWithUser(), new Cookie("name", "Anna"));

        assertTrue(isMethodExecutionDenied());
    }

    public void testMethodExecutionStateIsRestoredWhenBindingFails() throws Exception {
        CookieInterceptor interceptor = createCookieInterceptor();
        interceptor.setParameterAuthorizer((name, target, action) -> {
            throw new IllegalStateException(name);
        });

        for (boolean deniedBefore : new boolean[]{false, true}) {
            setMethodExecutionDenied(deniedBefore);
            try {
                interceptCookie(interceptor, new ActionWithUser(), new Cookie("name", "Anna"));
                fail("binding should have failed");
            } catch (IllegalStateException e) {
                assertEquals(deniedBefore, isMethodExecutionDenied());
            }
        }
    }

    public void testCapitalisedCookieNameDoesNotReachTheAction() throws Exception {
        OrderAction action = new OrderAction();

        interceptCookies(createCookieInterceptor(), action, new Cookie("Customer", "anna"), new Cookie("sanity", "bound"));

        assertEquals("guest", action.customer);
        assertEquals("bound", action.sanity);
    }

    public void testCookieRefusedByAnUnmodifiableMapDoesNotReachTheAction() throws Exception {
        AccountAction action = new AccountAction();

        interceptCookies(createCookieInterceptor(), action, new Cookie("owner", "other"), new Cookie("sanity", "bound"));

        assertEquals("alice", action.owner);
        assertEquals("bound", action.sanity);
    }

    public void testCookieForAProxiedModelDoesNotReachTheAction() throws Exception {
        InvoiceAction action = new InvoiceAction();

        interceptCookies(createCookieInterceptor(), action, new Cookie("customer", "bob"), new Cookie("sanity", "bound"));

        assertEquals("guest", action.customer);
        assertEquals("bound", action.sanity);
    }

    public void testCookieBoundByAnOverriddenHookDoesNotReachTheAction() throws Exception {
        CookieInterceptor interceptor = configure(new CookieInterceptor() {
            @Override
            protected void populateCookieValueIntoStack(String cookieName, String cookieValue, Map<String, String> cookiesMap, ValueStack stack) {
                stack.setParameter(cookieName, cookieValue);
            }
        });
        OrderAction action = new OrderAction();

        interceptCookies(interceptor, action, new Cookie("Customer", "anna"), new Cookie("sanity", "bound"));

        assertEquals("guest", action.customer);
        assertEquals("bound", action.sanity);
    }

    public void testAnnotatedCookieBinds() throws Exception {
        OrderAction action = new OrderAction();

        interceptCookies(createCookieInterceptor(), action, new Cookie("sanity", "bound"), new Cookie("customer", "anna"));

        assertEquals("bound", action.sanity);
        assertEquals("anna", action.getModel().customer);
        assertEquals("guest", action.customer);
    }

    public void testGuardIsRemovedAfterCookies() throws Exception {
        SecretAction action = new SecretAction();

        String secretSetInInvoke = interceptCookies(createCookieInterceptor(), action, action::setSecretOnStack,
                new Cookie("sanity", "bound"));

        assertEquals("bound", action.sanity);
        assertEquals("x", action.secretSetInWithCookies);
        assertEquals("x", secretSetInInvoke);
    }

    public void testGuardIsRemovedAfterACookieSetterThrows() throws Exception {
        SecretAction action = new SecretAction();

        String secretSetInInvoke = interceptCookies(createCookieInterceptor(), action, action::setSecretOnStack,
                new Cookie("failing", "value"));

        assertEquals(1, action.failures);
        assertEquals("x", action.secretSetInWithCookies);
        assertEquals("x", secretSetInInvoke);
    }

    public void testGuardIsRemovedWhenACookieSetterFailureIsPropagated() throws Exception {
        CookieInterceptor interceptor = configure(new CookieInterceptor() {
            @Override
            protected void populateCookieValueIntoStack(String cookieName, String cookieValue, Map<String, String> cookiesMap, ValueStack stack) {
                stack.setValue(cookieName, cookieValue, true);
            }
        });
        SecretAction action = new SecretAction();

        try {
            interceptCookies(interceptor, action, new Cookie("failing", "value"));
            fail("binding should have failed");
        } catch (StrutsException e) {
            assertEquals(1, action.failures);
            assertEquals("x", action.setSecretOnStack());
        }
    }

    private CookieInterceptor createCookieInterceptor() {
        return configure(new CookieInterceptor());
    }

    private CookieInterceptor configure(CookieInterceptor interceptor) {
        interceptor.setCookiesName("*");
        interceptor.setExcludedPatternsChecker(new DefaultExcludedPatternsChecker());
        interceptor.setAcceptedPatternsChecker(new DefaultAcceptedPatternsChecker());
        interceptor.setOgnlUtil(container.getInstance(OgnlUtil.class));
        interceptor.setParameterAuthorizer(container.getInstance(ParameterAuthorizer.class));
        interceptor.setParameterAllowlister(container.getInstance(ParameterAllowlister.class));
        interceptor.setGuardedParameterBinding(container.getInstance(GuardedParameterBinding.class));
        return interceptor;
    }

    /**
     * @return whether method execution was denied when the action was invoked
     */
    private boolean interceptCookie(CookieInterceptor interceptor, ActionWithUser action, Cookie cookie) throws Exception {
        return interceptCookies(interceptor, action, CookieInterceptorTest::isMethodExecutionDenied, cookie);
    }

    private void interceptCookies(CookieInterceptor interceptor, ActionSupport action, Cookie... cookies) throws Exception {
        interceptCookies(interceptor, action, () -> null, cookies);
    }

    /**
     * @return what {@code duringInvoke} returned when the action was invoked
     */
    private <T> T interceptCookies(CookieInterceptor interceptor, ActionSupport action, Supplier<T> duringInvoke, Cookie... cookies) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(cookies);
        ServletActionContext.setRequest(request);
        ActionContext.getContext().getValueStack().push(action);
        if (action instanceof ModelDriven<?> modelDriven) {
            ActionContext.getContext().getValueStack().push(modelDriven.getModel());
        }

        List<T> observed = new ArrayList<>();
        ActionInvocation invocation = createMock(ActionInvocation.class);
        expect(invocation.getAction()).andReturn(action);
        expect(invocation.invoke()).andAnswer(() -> {
            observed.add(duringInvoke.get());
            return Action.SUCCESS;
        });
        replay(invocation);

        try {
            interceptor.intercept(invocation);
        } finally {
            container.getInstance(ThreadAllowlist.class).clearAllowlist();
        }
        verify(invocation);
        return observed.get(0);
    }

    private static boolean isMethodExecutionDenied() {
        return ReflectionContextState.isDenyMethodExecution(ActionContext.getContext().getValueStack().getContext());
    }

    private static void setMethodExecutionDenied(boolean denied) {
        ReflectionContextState.setDenyMethodExecution(ActionContext.getContext().getValueStack().getContext(), denied);
    }

    public abstract static class SanityAction extends ActionSupport {
        String sanity;

        @StrutsParameter
        public void setSanity(String sanity) { this.sanity = sanity; }
    }

    public abstract static class CustomerAction extends SanityAction {
        String customer = "guest";

        public void setCustomer(String customer) { this.customer = customer; }
    }

    public static class Order {
        public String customer;
    }

    public static class OrderAction extends CustomerAction implements ModelDriven<Order> {
        private final Order model = new Order();

        @Override
        public Order getModel() { return model; }
    }

    public static class Invoice {
        private String customer;

        public String getCustomer() { return customer; }
        public void setCustomer(String customer) { this.customer = customer; }
    }

    public static class InvoiceAction extends CustomerAction implements ModelDriven<Invoice> {
        private final Invoice model = proxyOf(new Invoice());

        @Override
        public Invoice getModel() { return model; }

        private static Invoice proxyOf(Invoice invoice) {
            ProxyFactory factory = new ProxyFactory(invoice);
            factory.setProxyTargetClass(true);
            return (Invoice) factory.getProxy();
        }
    }

    public static class AccountAction extends SanityAction implements ModelDriven<Map<String, Object>> {
        private final Map<String, Object> model = Map.of("currency", "EUR");
        String owner = "alice";

        public void setOwner(String owner) { this.owner = owner; }

        @Override
        public Map<String, Object> getModel() { return model; }
    }

    public static class SecretAction extends SanityAction implements CookiesAware {
        private String secret;
        String secretSetInWithCookies;
        int failures;

        public void setSecret(String secret) { this.secret = secret; }

        @StrutsParameter
        public void setFailing(String value) {
            failures++;
            throw new IllegalStateException(value);
        }

        @Override
        public void withCookies(Map<String, String> cookies) { secretSetInWithCookies = setSecretOnStack(); }

        String setSecretOnStack() {
            secret = null;
            ActionContext.getContext().getValueStack().setValue("secret", "x");
            return secret;
        }
    }

    public static class ActionWithUser extends ActionSupport implements CookiesAware {
        private final User user = new User();
        private final List<Boolean> deniedInWithCookies = new ArrayList<>();
        private String name;

        @StrutsParameter
        public void setName(String name) { this.name = name; }

        @StrutsParameter(depth = 3)
        public User getUser() { return user; }

        @Override
        public void withCookies(Map<String, String> cookies) {
            deniedInWithCookies.add(isMethodExecutionDenied());
        }
    }

    public static class User {
        private final List<String> calls = new ArrayList<>();
        private String city;

        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }
        public void addTags(Object tags) { calls.add("addTags"); }
        public void deactivate() { calls.add("deactivate"); }
    }

    public static class ModelDrivenActionWithNestedMember extends ActionSupport implements ModelDriven<Object> {
        private final Object model = new Object();
        private final Address address = new Address();

        @Override
        public Object getModel() { return model; }

        @StrutsParameter(depth = 1)
        public Address getAddress() { return address; }
    }

    public static class Address {
        private String city;
        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }
    }

    public static class MockActionWithCookieAware extends ActionSupport implements CookiesAware {

        private static final long serialVersionUID = -6202290616812813386L;

        private Map cookies = Collections.EMPTY_MAP;
        private String cookie1;
        private String cookie2;
        private String cookie3;

        @Override
        public void withCookies(Map<String, String> cookies) {
            this.cookies = cookies;
        }

        public Map getCookiesMap() {
            return this.cookies;
        }

        public String getCookie1() {
            return cookie1;
        }

        @StrutsParameter
        public void setCookie1(String cookie1) {
            this.cookie1 = cookie1;
        }

        public String getCookie2() {
            return cookie2;
        }

        @StrutsParameter
        public void setCookie2(String cookie2) {
            this.cookie2 = cookie2;
        }

        public String getCookie3() {
            return cookie3;
        }

        @StrutsParameter
        public void setCookie3(String cookie3) {
            this.cookie3 = cookie3;
        }
    }

}
