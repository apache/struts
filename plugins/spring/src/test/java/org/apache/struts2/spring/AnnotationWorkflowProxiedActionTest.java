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

import org.apache.struts2.ActionProxy;
import org.apache.struts2.XWorkJUnit4TestCase;
import org.apache.struts2.action.Action;
import org.apache.struts2.config.StrutsXmlConfigurationProvider;
import org.apache.struts2.config.providers.XmlConfigurationProvider;
import org.junit.Before;
import org.junit.Test;
import org.springframework.aop.support.AopUtils;

import static org.assertj.core.api.Assertions.assertThat;

public class AnnotationWorkflowProxiedActionTest extends XWorkJUnit4TestCase {

    @Before
    @Override
    public void setUp() throws Exception {
        super.setUp();
        XmlConfigurationProvider provider = new StrutsXmlConfigurationProvider(
            "org/apache/struts2/spring/annotationWorkflowProxiedActions-struts.xml");
        container.inject(provider);
        loadConfigurationProviders(provider);
    }

    @Test
    public void lifecycleAnnotationsRunBehindJdkProxy() throws Exception {
        ActionProxy proxy = actionProxyFactory.createActionProxy(null, "jdkProxiedWorkflowAction", null, null);
        assertThat(AopUtils.isJdkDynamicProxy(proxy.getAction())).isTrue();

        assertThat(proxy.execute()).isEqualTo(Action.INPUT);
        AnnotatedWorkflowAction action = (AnnotatedWorkflowAction) proxy.getAction();
        assertThat(action.getEvents()).containsExactly("before", "beforeResult", "after");
    }

    @Test
    public void beforeShortCircuitAppliesBehindJdkProxy() throws Exception {
        ActionProxy proxy = actionProxyFactory.createActionProxy(null, "jdkProxiedShortCircuitAction", null, null);
        assertThat(AopUtils.isJdkDynamicProxy(proxy.getAction())).isTrue();

        assertThat(proxy.execute()).isEqualTo(Action.LOGIN);
        AnnotatedWorkflowAction action = (AnnotatedWorkflowAction) proxy.getAction();
        assertThat(action.getEvents()).containsExactly("before", "beforeResult");
    }

    @Test
    public void lifecycleAnnotationsRunBehindCglibProxy() throws Exception {
        ActionProxy proxy = actionProxyFactory.createActionProxy(null, "cglibProxiedWorkflowAction", null, null);
        assertThat(AopUtils.isCglibProxy(proxy.getAction())).isTrue();

        assertThat(proxy.execute()).isEqualTo(Action.INPUT);
        AnnotatedWorkflowAction action = (AnnotatedWorkflowAction) proxy.getAction();
        assertThat(action.getEvents()).containsExactly("before", "beforeResult", "after");
    }

    @Test
    public void beforeShortCircuitAppliesBehindCglibProxy() throws Exception {
        ActionProxy proxy = actionProxyFactory.createActionProxy(null, "cglibProxiedShortCircuitAction", null, null);
        assertThat(AopUtils.isCglibProxy(proxy.getAction())).isTrue();

        assertThat(proxy.execute()).isEqualTo(Action.LOGIN);
        AnnotatedWorkflowAction action = (AnnotatedWorkflowAction) proxy.getAction();
        assertThat(action.getEvents()).containsExactly("before", "beforeResult");
    }
}
