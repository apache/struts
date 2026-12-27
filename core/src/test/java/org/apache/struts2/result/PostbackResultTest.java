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
package org.apache.struts2.result;

import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.ActionProxy;
import org.apache.struts2.ServletActionContext;
import org.apache.struts2.StrutsException;
import org.apache.struts2.StrutsInternalTestCase;
import org.apache.struts2.dispatcher.mapper.ActionExtensionResolver;
import org.apache.struts2.dispatcher.mapper.ActionNameChecker;
import org.apache.struts2.dispatcher.mapper.ActionMapper;
import org.apache.struts2.dispatcher.mapper.ActionMapping;
import org.apache.struts2.dispatcher.mapper.DefaultActionMapper;
import org.apache.struts2.url.ContextPathProvider;
import org.apache.struts2.util.ValueStack;
import org.easymock.IMocksControl;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;

import static org.easymock.EasyMock.createControl;
import static org.easymock.EasyMock.expect;

public class PostbackResultTest extends StrutsInternalTestCase {

    public void testWithNoNamespace() throws Exception {

        ActionContext context = ActionContext.getContext();
        ValueStack stack = context.getValueStack();
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);

        PostbackResult result = new PostbackResult();
        result.setActionName("myAction${1-1}");
        result.setPrependServletContext(false);

        IMocksControl control = createControl();
        ActionProxy mockActionProxy = control.createMock(ActionProxy.class);
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();
        expect(mockInvocation.getStack()).andReturn(stack).anyTimes();
        expect(mockInvocation.getProxy()).andReturn(mockActionProxy);
        expect(mockActionProxy.getNamespace()).andReturn("${1-1}");

        control.replay();
        result.setActionMapper(container.getInstance(ActionMapper.class));
        result.setActionExtensionResolver(container.getInstance(ActionExtensionResolver.class));
        result.setContextPathProvider(container.getInstance(ContextPathProvider.class));
        result.setActionNameChecker(container.getInstance(ActionNameChecker.class));
        result.execute(mockInvocation);
        assertEquals("<!DOCTYPE html><html><body><form action=\"${1-1}/myAction0.action\" method=\"POST\">" +
                "<script>setTimeout(function(){document.forms[0].submit();},0);</script></html>", res.getContentAsString());

        control.verify();
    }

    public void testWithNamespace() throws Exception {

        ActionContext context = ActionContext.getContext();
        ValueStack stack = context.getValueStack();
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);

        PostbackResult result = new PostbackResult();
        result.setActionName("myAction${1-1}");
        result.setNamespace("myNamespace${1-1}");
        result.setPrependServletContext(false);

        IMocksControl control = createControl();
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();
        expect(mockInvocation.getStack()).andReturn(stack).anyTimes();

        control.replay();
        result.setActionMapper(container.getInstance(ActionMapper.class));
        result.setActionExtensionResolver(container.getInstance(ActionExtensionResolver.class));
        result.setContextPathProvider(container.getInstance(ContextPathProvider.class));
        result.setActionNameChecker(container.getInstance(ActionNameChecker.class));
        result.execute(mockInvocation);
        assertEquals("<!DOCTYPE html><html><body><form action=\"myNamespace0/myAction0.action\" method=\"POST\">" +
                "<script>setTimeout(function(){document.forms[0].submit();},0);</script></html>", res.getContentAsString());

        control.verify();
    }

    public void testExpressionNamespace() throws Exception {

        ActionContext context = ActionContext.getContext();
        context.getContextMap().put("namespaceName", "${1-1}");
        context.getContextMap().put("actionName", "${1-1}");
        context.getContextMap().put("methodName", "${1-1}");
        ValueStack stack = context.getValueStack();
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);

        PostbackResult result = new PostbackResult();
        result.setNamespace("/myNamespace${#namespaceName}");
        result.setActionName("myAction${#actionName}");
        result.setMethod("myMethod${#methodName}");
        result.setPrependServletContext(false);

        IMocksControl control = createControl();
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();
        expect(mockInvocation.getStack()).andReturn(stack).anyTimes();

        control.replay();
        DefaultActionMapper mapper = (DefaultActionMapper) container.getInstance(ActionMapper.class);
        mapper.setAllowDynamicMethodCalls("true");
        result.setActionMapper(mapper);
        result.setActionExtensionResolver(container.getInstance(ActionExtensionResolver.class));
        result.setContextPathProvider(container.getInstance(ContextPathProvider.class));
        result.setActionNameChecker(container.getInstance(ActionNameChecker.class));

        // The nested expressions are not evaluated a second time, so the computed
        // action name still carries "${...}" and is refused.
        try {
            result.execute(mockInvocation);
            fail("an action name outside the allowed pattern was posted back to");
        } catch (StrutsException e) {
            assertEquals("Postback target action name [myAction${1-1}] does not match struts.allowed.action.names",
                    e.getMessage());
        }

        control.verify();
    }

    public void testNamespaceIsTakenFromTheInvocationOnEachExecution() throws Exception {
        ActionContext context = ActionContext.getContext();
        ValueStack stack = context.getValueStack();
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);

        PostbackResult result = new PostbackResult();
        result.setActionName("myAction");
        result.setPrependServletContext(false);

        IMocksControl control = createControl();
        ActionProxy mockActionProxy = control.createMock(ActionProxy.class);
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getProxy()).andReturn(mockActionProxy).anyTimes();
        expect(mockActionProxy.getNamespace()).andReturn("/first");
        expect(mockActionProxy.getNamespace()).andReturn("/second");
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();
        expect(mockInvocation.getStack()).andReturn(stack).anyTimes();

        control.replay();
        result.setActionMapper(container.getInstance(ActionMapper.class));
        result.setActionExtensionResolver(container.getInstance(ActionExtensionResolver.class));
        result.setContextPathProvider(container.getInstance(ContextPathProvider.class));
        result.setActionNameChecker(container.getInstance(ActionNameChecker.class));
        result.execute(mockInvocation);
        assertEquals("<!DOCTYPE html><html><body><form action=\"/first/myAction.action\" method=\"POST\">" +
                "<script>setTimeout(function(){document.forms[0].submit();},0);</script></html>", res.getContentAsString());

        res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_RESPONSE, res);
        result.execute(mockInvocation);
        assertEquals("<!DOCTYPE html><html><body><form action=\"/second/myAction.action\" method=\"POST\">" +
                "<script>setTimeout(function(){document.forms[0].submit();},0);</script></html>", res.getContentAsString());

        control.verify();
    }

    public void testContextPathNotAllowedIsReplacedByTheDeployedOne() throws Exception {
        ActionContext context = ActionContext.getContext();
        ValueStack stack = context.getValueStack();
        MockServletContext servletContext = new MockServletContext();
        servletContext.setContextPath("/shop");
        MockHttpServletRequest req = new MockHttpServletRequest(servletContext);
        req.setContextPath("/shop;x=1");
        MockHttpServletResponse res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);

        PostbackResult result = new PostbackResult();
        result.setLocation("/gateway/register");

        IMocksControl control = createControl();
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();
        expect(mockInvocation.getStack()).andReturn(stack).anyTimes();

        control.replay();
        result.setActionMapper(container.getInstance(ActionMapper.class));
        result.setContextPathProvider(container.getInstance(ContextPathProvider.class));
        result.setActionNameChecker(container.getInstance(ActionNameChecker.class));
        result.execute(mockInvocation);

        assertEquals("<!DOCTYPE html><html><body><form action=\"/shop/gateway/register\" method=\"POST\">" +
                "<script>setTimeout(function(){document.forms[0].submit();},0);</script></html>", res.getContentAsString());

        control.verify();
    }

    public void testContextPathNotAllowedIsReplacedByTheDeployedOneForAnActionName() throws Exception {
        ActionContext context = ActionContext.getContext();
        ValueStack stack = context.getValueStack();
        MockServletContext servletContext = new MockServletContext();
        servletContext.setContextPath("/shop");
        MockHttpServletRequest req = new MockHttpServletRequest(servletContext);
        req.setContextPath("/shop;x=1");
        MockHttpServletResponse res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);

        PostbackResult result = new PostbackResult();
        result.setActionName("myAction");
        result.setNamespace("/myNamespace");

        IMocksControl control = createControl();
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();
        expect(mockInvocation.getStack()).andReturn(stack).anyTimes();

        control.replay();
        result.setActionMapper(container.getInstance(ActionMapper.class));
        result.setActionExtensionResolver(container.getInstance(ActionExtensionResolver.class));
        result.setContextPathProvider(container.getInstance(ContextPathProvider.class));
        result.setActionNameChecker(container.getInstance(ActionNameChecker.class));
        result.execute(mockInvocation);

        assertEquals("<!DOCTYPE html><html><body><form action=\"/shop/myNamespace/myAction.action\" method=\"POST\">" +
                "<script>setTimeout(function(){document.forms[0].submit();},0);</script></html>", res.getContentAsString());

        control.verify();
    }

    public void testContextPathIsNotPrependedToAFullyQualifiedLocation() throws Exception {
        assertEquals("https://example.org/gateway/register", postbackUriOf("https://example.org/gateway/register"));
        assertEquals("//example.org/gateway/register", postbackUriOf("//example.org/gateway/register"));
    }

    private String postbackUriOf(String location) {
        ActionContext context = ActionContext.getContext();
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setContextPath("/shop");
        context.put(ServletActionContext.HTTP_REQUEST, req);

        PostbackResult result = new PostbackResult();
        result.setLocation(location);
        result.setContextPathProvider(container.getInstance(ContextPathProvider.class));
        result.setActionNameChecker(container.getInstance(ActionNameChecker.class));

        IMocksControl control = createControl();
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();
        control.replay();

        return result.makePostbackUri(mockInvocation);
    }

    public void testPassingNullInvocation() throws Exception{
        Result result = new PostbackResult();
        try {
            result.execute(null);
            fail("Exception should be thrown!");
        } catch (IllegalArgumentException e) {
            assertEquals("Invocation cannot be null!", e.getMessage());
        }
    }

    /**
     * WW-5623: Verify that HTML special characters in finalLocation are properly
     * escaped in the rendered form action attribute to prevent XSS.
     */
    public void testFormActionHtmlEscaping() throws Exception {
        ActionContext context = ActionContext.getContext();
        ValueStack stack = context.getValueStack();
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);

        // Push an object with a malicious property onto the value stack
        stack.push(new Object() {
            public String getTargetUrl() {
                return "/test\"onmouseover=\"alert(1)";
            }
        });

        PostbackResult result = new PostbackResult();
        result.setLocation("/redirect?url=${targetUrl}");
        result.setPrependServletContext(false);

        IMocksControl control = createControl();
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();
        expect(mockInvocation.getStack()).andReturn(stack).anyTimes();

        control.replay();
        result.setActionMapper(container.getInstance(ActionMapper.class));

        // Call doExecute directly with a malicious location containing all critical chars
        result.doExecute("/test\"onmouseover=\"alert(1)\"&param=<script>", mockInvocation);

        String output = res.getContentAsString();

        // The action attribute must contain escaped HTML entities
        assertTrue("Double quote should be escaped to &quot;",
                output.contains("action=\"/test&quot;onmouseover=&quot;alert(1)&quot;&amp;param=&lt;script&gt;\""));
        // Must not contain unescaped double-quote that breaks out of the attribute
        assertFalse("Raw double-quote must not appear in action value",
                output.contains("action=\"/test\""));

        control.verify();
    }

    /**
     * WW-5623: Verify that each individual HTML special character is properly escaped.
     */
    public void testFormActionEscapesAllHtmlSpecialChars() throws Exception {
        ActionContext context = ActionContext.getContext();
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);

        IMocksControl control = createControl();
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();

        control.replay();

        PostbackResult result = new PostbackResult();
        result.setActionMapper(container.getInstance(ActionMapper.class));
        result.doExecute("/path?a=1&b=2\"<>", mockInvocation);

        String output = res.getContentAsString();

        assertTrue("Ampersand should be escaped", output.contains("&amp;"));
        assertTrue("Double-quote should be escaped", output.contains("&quot;"));
        assertTrue("Less-than should be escaped", output.contains("&lt;"));
        assertTrue("Greater-than should be escaped", output.contains("&gt;"));

        control.verify();
    }

    /**
     * WW-5623: Verify that a clean location (no special chars) renders unchanged.
     */
    public void testFormActionCleanLocationUnchanged() throws Exception {
        ActionContext context = ActionContext.getContext();
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);

        IMocksControl control = createControl();
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();

        control.replay();

        PostbackResult result = new PostbackResult();
        result.setActionMapper(container.getInstance(ActionMapper.class));
        result.doExecute("/clean/path/action.do", mockInvocation);

        String output = res.getContentAsString();

        assertTrue("Clean location should render as-is in action attribute",
                output.contains("action=\"/clean/path/action.do\""));

        control.verify();
    }

    public void testPostbackUsesDeclaredExtension() throws Exception {
        initDispatcherWithConfigs("struts-default.xml,org/apache/struts2/config/providers/struts-extension.xml");
        ActionContext context = ActionContext.getContext();
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);
        ActionMapping current = new ActionMapping("current", "/", null, null);
        current.setExtension("action");
        context.withActionMapping(current);

        PostbackResult result = new PostbackResult();
        result.setActionName("inherits");
        result.setNamespace("/child");
        result.setPrependServletContext(false);

        IMocksControl control = createControl();
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();
        expect(mockInvocation.getStack()).andReturn(context.getValueStack()).anyTimes();

        control.replay();
        container.inject(result);
        result.execute(mockInvocation);

        assertTrue(res.getContentAsString(), res.getContentAsString().contains("<form action=\"/child/inherits.html\""));
    }

    public void testComputedNamespaceOutsideTheAllowedPatternIsRefused() throws Exception {
        ActionContext context = ActionContext.getContext();
        context.getContextMap().put("ns", "https://evil.example");
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addParameter("token", "secret-value");
        MockHttpServletResponse res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);

        PostbackResult result = new PostbackResult();
        result.setActionName("myAction");
        result.setNamespace("${#ns}");
        result.setPrependServletContext(false);

        IMocksControl control = createControl();
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();
        expect(mockInvocation.getStack()).andReturn(context.getValueStack()).anyTimes();

        control.replay();
        container.inject(result);
        try {
            result.execute(mockInvocation);
            fail("a namespace outside the allowed pattern was posted back to");
        } catch (StrutsException e) {
            assertEquals("Postback target namespace [https://evil.example] does not match struts.allowed.namespace.names",
                    e.getMessage());
        }
        assertEquals("", res.getContentAsString());
        control.verify();
    }

    public void testComputedActionNameOutsideTheAllowedPatternIsRefused() throws Exception {
        ActionContext context = ActionContext.getContext();
        context.getContextMap().put("name", "myAction?token=secret-value");
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);

        PostbackResult result = new PostbackResult();
        result.setActionName("${#name}");
        result.setNamespace("/child");
        result.setPrependServletContext(false);

        IMocksControl control = createControl();
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();
        expect(mockInvocation.getStack()).andReturn(context.getValueStack()).anyTimes();

        control.replay();
        container.inject(result);
        try {
            result.execute(mockInvocation);
            fail("an action name outside the allowed pattern was posted back to");
        } catch (StrutsException e) {
            assertEquals("Postback target action name [myAction?token=secret-value] does not match struts.allowed.action.names",
                    e.getMessage());
        }
        control.verify();
    }
}
