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
package org.apache.struts2.rest;

import org.apache.struts2.ActionContext;
import org.apache.struts2.DefaultUnknownHandlerManager;
import org.apache.struts2.ModelDriven;
import org.apache.struts2.ObjectFactory;
import org.apache.struts2.config.ConfigurationException;
import org.apache.struts2.config.entities.ActionConfig;
import org.apache.struts2.config.entities.InterceptorMapping;
import org.apache.struts2.config.entities.ResultConfig;
import org.apache.struts2.mock.MockActionProxy;
import org.apache.struts2.mock.MockInterceptor;
import org.apache.struts2.ognl.OgnlUtil;
import org.apache.struts2.util.XWorkTestCaseHelper;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.Before;
import org.junit.Test;
import org.apache.struts2.ServletActionContext;
import org.apache.struts2.result.HttpHeaderResult;
import org.apache.struts2.rest.handler.JacksonJsonHandler;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN;
import static jakarta.servlet.http.HttpServletResponse.SC_NOT_MODIFIED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RestActionInvocationTest {

    RestActionInvocation restActionInvocation;
    MockHttpServletRequest request;
    MockHttpServletResponse response;

    @Before
    public void setUp() throws Exception {

        restActionInvocation = new RestActionInvocationTester();
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        ServletActionContext.setRequest(request);
        ServletActionContext.setResponse(response);

    }

    /**
     * Test the correct action results: null, String, HttpHeaders, Result
     * @throws Exception
     */
    @Test
    public void testSaveResult() throws Exception {

        Object methodResult = "index";
        ActionConfig actionConfig = restActionInvocation.getProxy().getConfig();
        assertEquals("index", restActionInvocation.saveResult(actionConfig, methodResult));

        setUp();
        methodResult = new DefaultHttpHeaders("show");
        assertEquals("show", restActionInvocation.saveResult(actionConfig, methodResult));
        assertEquals(methodResult, restActionInvocation.httpHeaders);

        setUp();
        methodResult = new HttpHeaderResult(HttpServletResponse.SC_ACCEPTED);
        assertEquals(null, restActionInvocation.saveResult(actionConfig, methodResult));
        assertEquals(methodResult, restActionInvocation.createResult());

        setUp();
        try {
            methodResult = new Object();
            restActionInvocation.saveResult(actionConfig, methodResult);

            // ko
            assertFalse(true);

        } catch (ConfigurationException c) {
            // ok, object not allowed
        }
    }

    /**
     * Test the target selection: exception, error messages, model and null
     * @throws Exception
     */
    @Test
    public void testSelectTarget() throws Exception {

        // Exception
        Exception e = new Exception();
        restActionInvocation.getStack().set("exception", e);
        restActionInvocation.selectTarget();
        assertEquals(null, restActionInvocation.target);
        assertTrue(restActionInvocation.hasErrors);

        // Exception in devMode
        setUp();
        restActionInvocation.setDevMode("true");
        restActionInvocation.getStack().set("exception", e);
        restActionInvocation.selectTarget();
        assertEquals(e, restActionInvocation.target);

        // Error messages
        setUp();
        String actionMessage = "Error!";
        RestActionSupport action = (RestActionSupport)restActionInvocation.getAction();
        action.addActionError(actionMessage);
        Map<String, Object> errors = new HashMap<String, Object>();
        List<String> list = new ArrayList<String>();
        list.add(actionMessage);
        errors.put("actionErrors", list);
        restActionInvocation.selectTarget();
        assertEquals(errors, restActionInvocation.target);

        // Model with get and no content in post, put, delete
        setUp();
        RestAction restAction = (RestAction)restActionInvocation.getAction();
        List<String> model = new ArrayList<String>();
        model.add("Item");
        restAction.model = model;
        request.setMethod("GET");
        restActionInvocation.selectTarget();
        assertEquals(model, restActionInvocation.target);
        request.setMethod("POST");
        restActionInvocation.selectTarget();
        assertEquals(null, restActionInvocation.target);
        request.setMethod("PUT");
        restActionInvocation.selectTarget();
        assertEquals(null, restActionInvocation.target);
        request.setMethod("DELETE");
        restActionInvocation.selectTarget();
        assertEquals(null, restActionInvocation.target);

        // disable content restriction to GET only
        model = new ArrayList<String>();
        model.add("Item1");
        restAction.model = model;

        request.setMethod("POST");
        restActionInvocation.setRestrictToGet("false");
        restActionInvocation.selectTarget();
        assertEquals(model, restActionInvocation.target);
        assertEquals(model.get(0), "Item1");
    }

    @Test
    public void testSelectTargetKeepsTheModelOnHead() throws Exception {
        List<String> model = seedModel();

        request.setMethod("GET");
        restActionInvocation.selectTarget();
        assertEquals(model, restActionInvocation.target);

        request.setMethod("HEAD");
        restActionInvocation.selectTarget();
        assertEquals(model, restActionInvocation.target);
    }

    @Test
    public void testHeadIsAnsweredLikeGetApartFromTheBody() throws Exception {
        request.setMethod("GET");
        seedModel();
        restActionInvocation.processResult();
        int getStatus = response.getStatus();
        String getETag = response.getHeader("ETag");
        String getContentType = response.getContentType();

        setUp();
        request.setMethod("HEAD");
        seedModel();
        restActionInvocation.processResult();

        assertEquals(getStatus, response.getStatus());
        assertEquals(getETag, response.getHeader("ETag"));
        assertEquals(getContentType, response.getContentType());
    }

    private List<String> seedModel() {
        List<String> model = new ArrayList<>();
        model.add("Item");
        ((RestAction) restActionInvocation.getAction()).model = model;
        return model;
    }

    /**
     * Test the not modified status code.
     * @throws Exception
     */
    @Test
    public void testResultNotModified() throws Exception {

        request.addHeader("If-None-Match", "123");
        request.setMethod("GET");

        RestAction restAction = (RestAction)restActionInvocation.getAction();
        List<String> model = new ArrayList<String>() {
            @Override
            public int hashCode() {
                return 123;
            }
        };
        model.add("Item");
        restAction.model = model;

        restActionInvocation.processResult();
        assertEquals(SC_NOT_MODIFIED, response.getStatus());

    }

    /**
     * Test the default error result.
     * @throws Exception
     */
    @Test
    public void testDefaultErrorResult() throws Exception {

        // Exception
        Exception e = new Exception();
        restActionInvocation.getStack().set("exception", e);
        request.setMethod("GET");

        RestAction restAction = (RestAction)restActionInvocation.getAction();
        List<String> model = new ArrayList<String>();
        model.add("Item");
        restAction.model = model;

        restActionInvocation.setDefaultErrorResultName("default-error");
        ResultConfig resultConfig = new ResultConfig.Builder("default-error",
                "org.apache.struts2.result.HttpHeaderResult")
                .addParam("status", "123").build();
        ActionConfig actionConfig = new ActionConfig.Builder("org.apache.rest",
                "RestAction", "org.apache.rest.RestAction")
                .addResultConfig(resultConfig)
                .build();
        ((MockActionProxy)restActionInvocation.getProxy()).setConfig(actionConfig);

        restActionInvocation.processResult();
        assertEquals(123, response.getStatus());

    }

    @Test
    public void testExceptionIsNotSerializedIntoTheResponse() throws Exception {
        String body = renderException();

        assertThat(body).doesNotContain("db.internal");
        assertThat(body).doesNotContain("stackTrace");
        assertThat(body).doesNotContain("java.sql.SQLException");
        assertThat(body).doesNotContain(RestActionInvocationTest.class.getName());
    }

    @Test
    public void testExceptionIsSerializedIntoTheResponseInDevMode() throws Exception {
        restActionInvocation.setDevMode("true");

        String body = renderException();

        assertThat(body).contains("db.internal");
    }

    private String renderException() throws Exception {
        DefaultContentTypeHandlerManager handlerManager = new DefaultContentTypeHandlerManager();
        handlerManager.handlersByExtension.put("json", new JacksonJsonHandler());
        restActionInvocation.setMimeTypeHandlerSelector(handlerManager);
        request.setMethod("GET");
        request.setRequestURI("/dogs.json");
        Exception e = new IllegalStateException("Could not load dog",
                new java.sql.SQLException("Connection refused: db.internal:5432 user app_rw"));
        restActionInvocation.getStack().set("exception", e);

        restActionInvocation.processResult();
        return response.getContentAsString();
    }

    /**
     * WW-5718: an interceptor that short-circuits with an HTTP status as the result code
     * ({@code FetchMetadataInterceptor} returns {@code "403"}) must not be answered with 200
     * and the unexecuted model once the REST stack carries it.
     */
    @Test
    public void testHttpStatusResultCodeWithoutMappedResultIsAnsweredWithThatStatus() throws Exception {
        DefaultContentTypeHandlerManager handlerManager = new DefaultContentTypeHandlerManager();
        handlerManager.handlersByExtension.put("json", new JacksonJsonHandler());
        restActionInvocation.setMimeTypeHandlerSelector(handlerManager);
        request.setMethod("GET");
        request.setRequestURI("/dogs.json");
        ((RestAction) restActionInvocation.getAction()).model = List.of("Item");
        restActionInvocation.setResultCode("403");

        restActionInvocation.processResult();

        assertEquals(SC_FORBIDDEN, response.getStatus());
        assertThat(response.getContentAsString()).doesNotContain("Item");
    }

    @Test
    public void testNoResult() throws Exception {

        RestAction restAction = (RestAction)restActionInvocation.getAction();
        List<String> model = new ArrayList<String>();
        model.add("Item");
        restAction.model = model;
        request.setMethod("GET");
        restActionInvocation.setResultCode("index");

        try {
            restActionInvocation.processResult();

            // ko
            assertFalse(true);

        } catch (ConfigurationException c) {
            // ok, no result
        }

    }

    /**
     * Test the global execution
     * @throws Exception
     */
    @Test
    public void testInvoke() throws Exception {

        // Default index method return 'success'
        ((MockActionProxy)restActionInvocation.getProxy()).setMethod("index");

        // Define result 'success'
        ResultConfig resultConfig = new ResultConfig.Builder("success", "org.apache.struts2.result.HttpHeaderResult")
                .addParam("status", "123").build();
        ActionConfig actionConfig = new ActionConfig.Builder("org.apache.rest", "RestAction", "org.apache.rest.RestAction")
                .addResultConfig(resultConfig)
                .build();
        ((MockActionProxy)restActionInvocation.getProxy()).setConfig(actionConfig);

        request.setMethod("GET");

        restActionInvocation.setOgnlUtil(ActionContext.getContext().getContainer().getInstance(OgnlUtil.class));
        restActionInvocation.invoke();

        assertEquals(123, response.getStatus());
    }


    class RestActionInvocationTester extends RestActionInvocation {
        RestActionInvocationTester() {
            super(new HashMap<>(), true);
            List<InterceptorMapping> interceptorMappings = new ArrayList<>();
            MockInterceptor mockInterceptor = new MockInterceptor();
            mockInterceptor.setFoo("interceptor");
            mockInterceptor.setExpectedFoo("interceptor");
            interceptorMappings.add(new InterceptorMapping("interceptor", mockInterceptor));
            interceptors = interceptorMappings.iterator();
            MockActionProxy actionProxy = new MockActionProxy();
            ActionConfig actionConfig = new ActionConfig.Builder(
                    "org.apache.rest", "RestAction", "org.apache.rest.RestAction").build();
            actionProxy.setConfig(actionConfig);
            proxy = actionProxy;
            action = new RestAction();
            setMimeTypeHandlerSelector(new DefaultContentTypeHandlerManager());
            unknownHandlerManager = new DefaultUnknownHandlerManager();
            try {
                XWorkTestCaseHelper.setUp();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            invocationContext = ActionContext.getContext();
            container = ActionContext.getContext().getContainer();
            stack = ActionContext.getContext().getValueStack();
            objectFactory = container.getInstance(ObjectFactory.class);

        }

    }

    static class RestAction extends RestActionSupport implements ModelDriven<List<String>> {

        List<String> model;

        @Override
        public List<String> getModel() {
            return model;
        }

    }
}
