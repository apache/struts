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
package org.apache.struts2.spring;

import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionProxy;
import org.apache.struts2.ActionProxyFactory;
import org.apache.struts2.StrutsException;
import org.apache.struts2.action.Action;
import org.apache.struts2.dispatcher.Dispatcher;
import org.apache.struts2.dispatcher.HttpParameters;
import org.apache.struts2.util.StrutsTestCaseHelper;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.XmlWebApplicationContext;

import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs actions behind Spring proxies through the default interceptor stack.
 */
public class WorkflowAnnotationsProxiedActionTest {

    private final MockServletContext servletContext = new MockServletContext();
    private final XmlWebApplicationContext applicationContext = new XmlWebApplicationContext();

    private Dispatcher dispatcher;

    @Before
    public void setUp() {
        applicationContext.setServletContext(servletContext);
        applicationContext.setConfigLocation("classpath:org/apache/struts2/spring/struts-workflow-annotations-proxied-action-spring.xml");
        applicationContext.refresh();
        servletContext.setAttribute(WebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE, applicationContext);
        dispatcher = StrutsTestCaseHelper.initDispatcher(servletContext, Map.of(
                "config", "struts-default.xml,struts-plugin.xml,org/apache/struts2/spring/struts-workflow-annotations-proxied-action.xml",
                "struts.allowlist.enable", "true"));
    }

    @After
    public void tearDown() {
        StrutsTestCaseHelper.tearDown(dispatcher);
        applicationContext.close();
    }

    @Test
    public void annotatedMethodsOfPlainActionAreCalled() throws Exception {
        ActionProxy proxy = proxyFor("plain-action");
        assertThat(AopUtils.isAopProxy(proxy.getAction())).isFalse();

        assertThat(proxy.execute()).isEqualTo(Action.SUCCESS);
        assertThat(callsOf(proxy)).containsExactly("baseBefore", "before", "execute", "beforeResult", "after", "baseAfter");
    }

    @Test
    public void annotatedMethodsBehindJdkProxyAreCalledOnceWithAdvice() throws Exception {
        ActionProxy proxy = proxyFor("jdk-proxied-action");
        assertThat(AopUtils.isJdkDynamicProxy(proxy.getAction())).isTrue();

        assertAnnotatedMethodsAreCalledOnceWithAdvice(proxy);
    }

    @Test
    public void annotatedMethodsBehindCglibProxyAreCalledOnceWithAdvice() throws Exception {
        ActionProxy proxy = proxyFor("cglib-proxied-action");
        assertThat(AopUtils.isCglibProxy(proxy.getAction())).isTrue();

        assertAnnotatedMethodsAreCalledOnceWithAdvice(proxy);
    }

    @Test
    public void resultOfBeforeMethodKeepsActionFromRunning() throws Exception {
        for (String actionName : List.of("plain-stopping-action", "jdk-proxied-stopping-action", "cglib-proxied-stopping-action")) {
            ActionProxy proxy = proxyFor(actionName);

            assertThat(proxy.execute()).as(actionName).isEqualTo("stopped");
            assertThat(callsOf(proxy)).as(actionName).contains("before").doesNotContain("execute", "after");
        }
    }

    @Test
    public void exceptionOfBeforeMethodKeepsActionFromRunning() {
        for (String actionName : List.of("plain-failing-action", "jdk-proxied-failing-action", "cglib-proxied-failing-action")) {
            ActionProxy proxy = proxyFor(actionName);

            assertThatThrownBy(proxy::execute).as(actionName)
                    .isExactlyInstanceOf(InvocationTargetException.class).hasRootCauseMessage("thrown by before");
            assertThat(callsOf(proxy)).as(actionName).contains("before").doesNotContain("execute", "after");
        }
    }

    @Test
    public void exceptionOfBeforeResultMethodIsStrutsException() {
        for (String actionName : List.of("plain-failing-before-result-action", "jdk-proxied-failing-before-result-action",
                "cglib-proxied-failing-before-result-action")) {
            ActionProxy proxy = proxyFor(actionName);

            assertThatThrownBy(proxy::execute).as(actionName)
                    .isExactlyInstanceOf(StrutsException.class).hasRootCauseMessage("thrown by beforeResult");
            assertThat(callsOf(proxy)).as(actionName).contains("execute", "beforeResult").doesNotContain("after");
        }
    }

    private void assertAnnotatedMethodsAreCalledOnceWithAdvice(ActionProxy proxy) throws Exception {
        assertThat(proxy.execute()).isEqualTo(Action.SUCCESS);
        assertThat(callsOf(proxy)).containsExactly(
                "baseBefore", "advice:before", "before",
                "execute",
                "advice:beforeResult", "beforeResult",
                "advice:after", "after", "baseAfter");
    }

    private List<String> callsOf(ActionProxy proxy) {
        return ((CallRecorder) proxy.getAction()).getCalls();
    }

    private ActionProxy proxyFor(String actionName) {
        Map<String, Object> extraContext = ActionContext.of()
                .withParameters(HttpParameters.create().build())
                .withServletContext(servletContext)
                .withServletRequest(new MockHttpServletRequest(servletContext, "GET", "/" + actionName))
                .withServletResponse(new MockHttpServletResponse())
                .getContextMap();
        ActionProxy proxy = dispatcher.getContainer().getInstance(ActionProxyFactory.class)
                .createActionProxy("/", actionName, null, extraContext);
        proxy.setExecuteResult(false);
        return proxy;
    }
}
