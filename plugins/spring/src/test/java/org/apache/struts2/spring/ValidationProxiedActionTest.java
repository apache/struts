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
import org.apache.struts2.XWorkJUnit4TestCase;
import org.apache.struts2.action.Action;
import org.apache.struts2.config.StrutsXmlConfigurationProvider;
import org.apache.struts2.config.providers.XmlConfigurationProvider;
import org.apache.struts2.interceptor.ValidationAware;
import org.junit.Before;
import org.junit.Test;
import org.springframework.aop.support.AopUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class ValidationProxiedActionTest extends XWorkJUnit4TestCase {

    @Before
    @Override
    public void setUp() throws Exception {
        super.setUp();
        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider("org/apache/struts2/spring/struts-validation-proxied-actions.xml");
        container.inject(provider);
        loadConfigurationProviders(provider);
    }

    @Test
    public void annotationValidatorsApplyBehindJdkProxy() throws Exception {
        ActionProxy proxy = proxyFor("jdkProxiedAnnotationAction");
        assertThat(AopUtils.isJdkDynamicProxy(proxy.getAction())).isTrue();

        assertRejected(proxy);
    }

    @Test
    public void xmlValidatorsApplyBehindJdkProxy() throws Exception {
        ActionProxy proxy = proxyFor("jdkProxiedXmlAction");
        assertThat(AopUtils.isJdkDynamicProxy(proxy.getAction())).isTrue();

        assertRejected(proxy);
    }

    @Test
    public void annotationValidatorsApplyBehindCglibProxy() throws Exception {
        ActionProxy proxy = proxyFor("cglibProxiedAnnotationAction");
        assertThat(AopUtils.isCglibProxy(proxy.getAction())).isTrue();

        assertRejected(proxy);
    }

    @Test
    public void xmlValidatorsApplyBehindCglibProxy() throws Exception {
        ActionProxy proxy = proxyFor("cglibProxiedXmlAction");
        assertThat(AopUtils.isCglibProxy(proxy.getAction())).isTrue();

        assertRejected(proxy);
    }

    @Test
    public void validInputReachesJdkProxiedAction() throws Exception {
        assertAccepted(proxyWithName("jdkProxiedAnnotationAction"));
        assertAccepted(proxyWithName("jdkProxiedXmlAction"));
    }

    @Test
    public void validInputReachesCglibProxiedAction() throws Exception {
        assertAccepted(proxyWithName("cglibProxiedAnnotationAction"));
        assertAccepted(proxyWithName("cglibProxiedXmlAction"));
    }

    @Test
    public void skipValidationAppliesBehindJdkProxy() throws Exception {
        ActionProxy proxy = proxyFor("jdkProxiedSkipValidationAction");
        assertThat(AopUtils.isJdkDynamicProxy(proxy.getAction())).isTrue();

        assertAccepted(proxy);
    }

    @Test
    public void skipValidationAppliesBehindCglibProxy() throws Exception {
        ActionProxy proxy = proxyFor("cglibProxiedSkipValidationAction");
        assertThat(AopUtils.isCglibProxy(proxy.getAction())).isTrue();

        assertAccepted(proxy);
    }

    private void assertRejected(ActionProxy proxy) throws Exception {
        assertThat(proxy.execute()).isEqualTo(Action.INPUT);
        assertThat(((ValidationAware) proxy.getAction()).getFieldErrors())
            .containsEntry("name", List.of("name is required"));
    }

    private void assertAccepted(ActionProxy proxy) throws Exception {
        assertThat(proxy.execute()).isEqualTo(Action.SUCCESS);
        assertThat(((ValidationAware) proxy.getAction()).hasErrors()).isFalse();
    }

    private ActionProxy proxyWithName(String actionName) {
        ActionProxy proxy = proxyFor(actionName);
        ((NamedAction) proxy.getAction()).setName("Jan");
        return proxy;
    }

    private ActionProxy proxyFor(String actionName) {
        return actionProxyFactory.createActionProxy(null, actionName, null, ActionContext.of().getContextMap());
    }
}
