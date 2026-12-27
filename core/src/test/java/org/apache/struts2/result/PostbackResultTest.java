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
import org.apache.struts2.StrutsInternalTestCase;
import org.apache.struts2.dispatcher.mapper.ActionExtensionResolver;
import org.apache.struts2.dispatcher.mapper.ActionMapper;
import org.apache.struts2.dispatcher.mapper.ActionMapping;
import org.apache.struts2.dispatcher.mapper.DefaultActionMapper;
import org.apache.struts2.interceptor.csp.CspNonceReader;
import org.apache.struts2.interceptor.csp.DefaultCspSettings;
import org.apache.struts2.interceptor.csp.StrutsCspNonceReader;
import org.apache.struts2.url.ContextPathProvider;
import org.apache.struts2.util.ValueStack;
import org.easymock.IMocksControl;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;

import java.io.PrintWriter;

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
        result.setCspNonceReader(container.getInstance(CspNonceReader.class));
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
        result.setCspNonceReader(container.getInstance(CspNonceReader.class));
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
        result.setCspNonceReader(container.getInstance(CspNonceReader.class));
        result.execute(mockInvocation);
        assertEquals("<!DOCTYPE html><html><body><form action=\"/myNamespace${1-1}/myAction${1-1}!myMethod${1-1}.action\" method=\"POST\">" +
                "<script>setTimeout(function(){document.forms[0].submit();},0);</script></html>", res.getContentAsString());

        req = new MockHttpServletRequest();
        res = new MockHttpServletResponse();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);
        result.execute(mockInvocation);
        assertEquals("<!DOCTYPE html><html><body><form action=\"/myNamespace${1-1}/myAction${1-1}!myMethod${1-1}.action\" method=\"POST\">" +
                "<script>setTimeout(function(){document.forms[0].submit();},0);</script></html>", res.getContentAsString());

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
        result.setCspNonceReader(container.getInstance(CspNonceReader.class));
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
        result.setCspNonceReader(container.getInstance(CspNonceReader.class));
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
        result.setCspNonceReader(container.getInstance(CspNonceReader.class));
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
        result.setCspNonceReader(container.getInstance(CspNonceReader.class));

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
        result.setCspNonceReader(container.getInstance(CspNonceReader.class));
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
        result.setCspNonceReader(container.getInstance(CspNonceReader.class));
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

    public void testPrologueScriptIncludesSessionCspNonce() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        req.getSession(true).setAttribute("nonce", "session-nonce-123");

        PostbackResult result = new PostbackResult();
        container.inject(result);
        executePostback(result, req, res);

        assertEquals("<!DOCTYPE html><html><body><form action=\"/target.action\" method=\"POST\">" +
                "<script nonce=\"session-nonce-123\">setTimeout(function(){document.forms[0].submit();},0);</script></html>",
                res.getContentAsString());
    }

    public void testPrologueScriptIncludesRequestCspNonce() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        req.setAttribute("nonce", "request-nonce-456");

        PostbackResult result = new PostbackResult();
        container.inject(result);
        result.setCspNonceReader(new StrutsCspNonceReader("request"));
        executePostback(result, req, res);

        assertEquals("<!DOCTYPE html><html><body><form action=\"/target.action\" method=\"POST\">" +
                "<script nonce=\"request-nonce-456\">setTimeout(function(){document.forms[0].submit();},0);</script></html>",
                res.getContentAsString());
    }

    public void testPrologueScriptOmitsNonceWhenNotSetOrBlank() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        req.setAttribute("nonce", "   ");

        PostbackResult result = new PostbackResult();
        container.inject(result);
        result.setCspNonceReader(new StrutsCspNonceReader("request"));
        executePostback(result, req, res);

        assertEquals("<!DOCTYPE html><html><body><form action=\"/target.action\" method=\"POST\">" +
                "<script>setTimeout(function(){document.forms[0].submit();},0);</script></html>",
                res.getContentAsString());
    }

    public void testPrologueScriptEscapesHtmlCharactersInNonce() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();

        PostbackResult result = new PostbackResult();
        container.inject(result);
        result.setCspNonceReader(stack -> CspNonceReader.NonceValue.ofRequest("abc\"onload=\"alert(1)&<>"));
        executePostback(result, req, res);

        String output = res.getContentAsString();
        assertTrue("Nonce attribute should HTML-escape special characters",
                output.contains("<script nonce=\"abc&quot;onload=&quot;alert(1)&amp;&lt;&gt;\">"));
        assertFalse("Raw unescaped quote must not appear in nonce attribute",
                output.contains("nonce=\"abc\"onload="));
    }

    public void testPostbackWithDefaultCspSettingsHeaderMatchesScriptNonce() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        req.getSession(true);

        DefaultCspSettings cspSettings = new DefaultCspSettings();
        cspSettings.setEnforcingMode(true);
        cspSettings.addCspHeaders(req, res);

        PostbackResult result = new PostbackResult();
        container.inject(result);
        executePostback(result, req, res);

        String cspHeader = res.getHeader("Content-Security-Policy");
        String sessionNonce = (String) req.getSession(false).getAttribute("nonce");
        assertNotNull(sessionNonce);
        assertTrue("CSP header should carry session nonce", cspHeader.contains("'nonce-" + sessionNonce + "'"));
        assertTrue("Postback script should carry matching CSP nonce",
                res.getContentAsString().contains("<script nonce=\"" + sessionNonce + "\">"));
    }

    public void testPostbackWithRequestScopedDefaultCspSettingsHeaderMatchesScriptNonce() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();

        DefaultCspSettings cspSettings = new DefaultCspSettings();
        cspSettings.setEnforcingMode(true);
        cspSettings.setNonceSource("request");
        cspSettings.addCspHeaders(req, res);

        PostbackResult result = new PostbackResult();
        container.inject(result);
        result.setCspNonceReader(new StrutsCspNonceReader("request"));
        executePostback(result, req, res);

        String cspHeader = res.getHeader("Content-Security-Policy");
        String requestNonce = (String) req.getAttribute("nonce");
        assertNotNull(requestNonce);
        assertTrue("CSP header should carry request nonce", cspHeader.contains("'nonce-" + requestNonce + "'"));
        assertTrue("Postback script should carry matching request CSP nonce",
                res.getContentAsString().contains("<script nonce=\"" + requestNonce + "\">"));
    }

    public void testSubclassOverridingSingleArgWritePrologueScriptUsedWithoutNonce() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();

        PostbackResult result = new PostbackResult() {
            @Override
            protected void writePrologueScript(PrintWriter pw) {
                pw.write("<script>customSubmit();</script>");
            }
        };
        container.inject(result);
        executePostback(result, req, res);

        assertTrue("Single-arg writePrologueScript override should still run when no nonce is active",
                res.getContentAsString().contains("<script>customSubmit();</script>"));
    }

    private void executePostback(PostbackResult result, MockHttpServletRequest req, MockHttpServletResponse res) throws Exception {
        ActionContext context = ActionContext.getContext();
        context.put(ServletActionContext.HTTP_REQUEST, req);
        context.put(ServletActionContext.HTTP_RESPONSE, res);

        IMocksControl control = createControl();
        ActionInvocation mockInvocation = control.createMock(ActionInvocation.class);
        expect(mockInvocation.getInvocationContext()).andReturn(context).anyTimes();
        control.replay();

        result.doExecute("/target.action", mockInvocation);
        control.verify();
    }

}
