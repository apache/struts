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

import jakarta.servlet.http.HttpServletResponse;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionProxy;
import org.apache.struts2.XWorkJUnit4TestCase;
import org.apache.struts2.action.Action;
import org.apache.struts2.config.StrutsXmlConfigurationProvider;
import org.apache.struts2.config.providers.XmlConfigurationProvider;
import org.junit.Before;
import org.junit.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class HttpMethodProxiedActionTest extends XWorkJUnit4TestCase {

    private MockHttpServletResponse response;

    @Before
    @Override
    public void setUp() throws Exception {
        super.setUp();
        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider("org/apache/struts2/spring/httpMethodProxiedActions-struts.xml");
        container.inject(provider);
        loadConfigurationProviders(provider);
        response = new MockHttpServletResponse();
    }

    @Test
    public void classAnnotationAppliesBehindJdkProxy() throws Exception {
        ActionProxy proxy = proxyFor("jdkProxiedPostOnlyAction", "GET");
        assertThat(AopUtils.isJdkDynamicProxy(proxy.getAction())).isTrue();

        assertRejected(proxy.execute());
    }

    @Test
    public void methodAnnotationAppliesBehindJdkProxy() throws Exception {
        ActionProxy proxy = proxyFor("jdkProxiedPostOnlyExecuteAction", "GET");
        assertThat(AopUtils.isJdkDynamicProxy(proxy.getAction())).isTrue();

        assertRejected(proxy.execute());
    }

    @Test
    public void classAnnotationAppliesBehindCglibProxy() throws Exception {
        ActionProxy proxy = proxyFor("cglibProxiedPostOnlyAction", "GET");
        assertThat(AopUtils.isCglibProxy(proxy.getAction())).isTrue();

        assertRejected(proxy.execute());
    }

    @Test
    public void methodAnnotationAppliesBehindCglibProxy() throws Exception {
        ActionProxy proxy = proxyFor("cglibProxiedPostOnlyExecuteAction", "GET");
        assertThat(AopUtils.isCglibProxy(proxy.getAction())).isTrue();

        assertRejected(proxy.execute());
    }

    @Test
    public void allowedMethodReachesJdkProxiedAction() throws Exception {
        assertThat(proxyFor("jdkProxiedPostOnlyAction", "POST").execute()).isEqualTo(Action.INPUT);
        assertThat(proxyFor("jdkProxiedPostOnlyExecuteAction", "POST").execute()).isEqualTo(Action.INPUT);
    }

    @Test
    public void allowedMethodReachesCglibProxiedAction() throws Exception {
        assertThat(proxyFor("cglibProxiedPostOnlyAction", "POST").execute()).isEqualTo(Action.INPUT);
        assertThat(proxyFor("cglibProxiedPostOnlyExecuteAction", "POST").execute()).isEqualTo(Action.INPUT);
    }

    private void assertRejected(String resultCode) {
        assertThat(resultCode).isEqualTo(Action.NONE);
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        assertThat(response.getHeader("Allow")).isEqualTo("POST");
    }

    private ActionProxy proxyFor(String actionName, String httpMethod) {
        Map<String, Object> extraContext = ActionContext.of()
            .withServletRequest(new MockHttpServletRequest(httpMethod, "/" + actionName))
            .withServletResponse(response)
            .getContextMap();
        return actionProxyFactory.createActionProxy(null, actionName, null, extraContext);
    }
}
