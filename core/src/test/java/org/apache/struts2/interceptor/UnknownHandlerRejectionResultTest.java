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

import jakarta.servlet.http.HttpServletResponse;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.ActionProxy;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.apache.struts2.UnknownHandler;
import org.apache.struts2.action.Action;
import org.apache.struts2.config.StrutsXmlConfigurationProvider;
import org.apache.struts2.config.entities.ActionConfig;
import org.apache.struts2.result.Result;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sends a request {@code HttpMethodInterceptor} rejects through {@code struts-unknown-handler-rejection.xml}, whose
 * unknown handler stack puts a handler offering a view for any result code ahead of one with a page dedicated to
 * the rejection.
 */
public class UnknownHandlerRejectionResultTest extends StrutsJUnit4InternalTestCase {

    private static final Result ACTION_VIEW = new NamedResult("action view");
    private static final Result REJECTION_PAGE = new NamedResult("rejection page");

    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    public void statusIsSentWhenAnEarlierHandlerOffersTheActionView() throws Exception {
        ActionProxy proxy = rejectedGetOf("PostOnlyWithView");

        assertThat(proxy.execute()).isEqualTo(Action.NONE);

        assertThat(proxy.getInvocation().getResult()).isNull();
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
    }

    @Test
    public void dedicatedPageIsRenderedWhenNoEarlierHandlerOffersAResult() throws Exception {
        ActionProxy proxy = rejectedGetOf("PostOnly");

        assertThat(proxy.execute()).isEqualTo("bad-request");

        assertThat(proxy.getInvocation().getResult()).isSameAs(REJECTION_PAGE);
    }

    private ActionProxy rejectedGetOf(String actionName) {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(
                "org/apache/struts2/config/providers/struts-unknown-handler-rejection.xml"));

        Map<String, Object> extraContext = ActionContext.of()
                .withServletRequest(new MockHttpServletRequest("GET", "/" + actionName))
                .withServletResponse(response)
                .getContextMap();

        return actionProxyFactory.createActionProxy("", actionName, null, extraContext, true, false);
    }

    public static class ActionViewHandler implements UnknownHandler {
        @Override
        public ActionConfig handleUnknownAction(String namespace, String actionName) {
            return null;
        }

        @Override
        public Result handleUnknownResult(ActionContext actionContext, String actionName, ActionConfig actionConfig,
                                          String resultCode) {
            return actionName.endsWith("WithView") ? ACTION_VIEW : null;
        }

        @Override
        public Object handleUnknownActionMethod(Object action, String methodName) {
            return null;
        }
    }

    public static class RejectionPageHandler implements UnknownHandler {
        @Override
        public ActionConfig handleUnknownAction(String namespace, String actionName) {
            return null;
        }

        @Override
        public Result handleUnknownResult(ActionContext actionContext, String actionName, ActionConfig actionConfig,
                                          String resultCode) {
            return handleDedicatedResult(actionContext, actionName, actionConfig, resultCode);
        }

        @Override
        public Result handleDedicatedResult(ActionContext actionContext, String actionName, ActionConfig actionConfig,
                                            String resultCode) {
            return "bad-request".equals(resultCode) ? REJECTION_PAGE : null;
        }

        @Override
        public Object handleUnknownActionMethod(Object action, String methodName) {
            return null;
        }
    }

    private record NamedResult(String name) implements Result {
        @Override
        public void execute(ActionInvocation invocation) {
        }
    }
}
