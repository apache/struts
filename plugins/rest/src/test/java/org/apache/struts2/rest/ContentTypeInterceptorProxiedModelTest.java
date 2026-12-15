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
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.ActionSupport;
import org.apache.struts2.ModelDriven;
import org.apache.struts2.dispatcher.mapper.ActionMapping;
import org.apache.struts2.interceptor.parameter.StrutsParameterAuthorizer;
import org.apache.struts2.ognl.DefaultOgnlBeanInfoCacheFactory;
import org.apache.struts2.ognl.DefaultOgnlExpressionCacheFactory;
import org.apache.struts2.ognl.OgnlUtil;
import org.apache.struts2.ognl.StrutsOgnlGuard;
import org.apache.struts2.ognl.StrutsProxyCacheFactory;
import org.apache.struts2.rest.handler.ContentTypeHandler;
import org.apache.struts2.rest.handler.JacksonJsonHandler;
import org.apache.struts2.rest.handler.JacksonXmlHandler;
import org.apache.struts2.util.CompoundRoot;
import org.apache.struts2.util.StrutsProxyService;
import org.apache.struts2.util.ValueStack;
import org.junit.After;
import org.junit.Test;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.target.SingletonTargetSource;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.apache.struts2.ognl.OgnlCacheFactory.CacheType.LRU;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class ContentTypeInterceptorProxiedModelTest {

    private static final String JSON =
            "{\"item\":\"fromBody\",\"exposeProxy\":true,\"preFiltered\":true,\"targetSource\":null}";
    private static final String JSON_OWN_PROPERTY = "{\"item\":\"fromBody\"}";
    private static final String XML =
            "<cart><item>fromBody</item><exposeProxy>true</exposeProxy><preFiltered>true</preFiltered></cart>";
    private static final String XML_OWN_PROPERTY = "<cart><item>fromBody</item></cart>";

    @After
    public void tearDown() {
        ActionContext.clear();
    }

    @Test
    public void jacksonJsonBindsThePlainModelsOwnProperty() throws Exception {
        var model = new Cart();

        intercept(new JacksonJsonHandler(), model, JSON_OWN_PROPERTY, "application/json");

        assertThat(model.getItem()).isEqualTo("fromBody");
    }

    @Test
    public void jacksonJsonBindsTheProxiedModelsOwnProperty() throws Exception {
        var model = proxied(new Cart());

        intercept(new JacksonJsonHandler(), model, JSON, "application/json");

        assertThat(model.getItem()).isEqualTo("fromBody");
    }

    @Test
    public void jacksonJsonLeavesTheProxySettingsAlone() throws Exception {
        var model = proxied(new Cart());

        intercept(new JacksonJsonHandler(), model, JSON, "application/json");

        assertProxySettingsUnchanged(model);
    }

    @Test
    public void jacksonXmlBindsThePlainModelsOwnProperty() throws Exception {
        var model = new Cart();

        intercept(new JacksonXmlHandler(), model, XML_OWN_PROPERTY, "application/xml");

        assertThat(model.getItem()).isEqualTo("fromBody");
    }

    @Test
    public void jacksonXmlBindsTheProxiedModelsOwnProperty() throws Exception {
        var model = proxied(new Cart());

        intercept(new JacksonXmlHandler(), model, XML, "application/xml");

        assertThat(model.getItem()).isEqualTo("fromBody");
    }

    @Test
    public void jacksonXmlLeavesTheProxySettingsAlone() throws Exception {
        var model = proxied(new Cart());

        intercept(new JacksonXmlHandler(), model, XML, "application/xml");

        assertProxySettingsUnchanged(model);
    }

    private static void assertProxySettingsUnchanged(Cart model) {
        var proxy = (Advised) model;
        assertThat(proxy.isExposeProxy()).isFalse();
        assertThat(proxy.isPreFiltered()).isFalse();
        assertThat(proxy.getTargetSource()).isInstanceOf(SingletonTargetSource.class);
    }

    private static void intercept(ContentTypeHandler handler, Cart model, String body, String contentType)
            throws Exception {
        var action = new CartAction(model);
        var ognlUtil = new OgnlUtil(
                new DefaultOgnlExpressionCacheFactory<>("1000", LRU.toString()),
                new DefaultOgnlBeanInfoCacheFactory<>("1000", LRU.toString()),
                new StrutsOgnlGuard());
        var authorizer = new StrutsParameterAuthorizer();
        authorizer.setOgnlUtil(ognlUtil);
        authorizer.setProxyService(new StrutsProxyService(new StrutsProxyCacheFactory<>("1000", "basic")));
        authorizer.setRequireAnnotations(Boolean.TRUE.toString());

        var selector = mock(ContentTypeHandlerManager.class);
        when(selector.getHandlerForRequest(any())).thenReturn(handler);
        var interceptor = new ContentTypeInterceptor();
        interceptor.setParameterAuthorizer(authorizer);
        interceptor.setRequireAnnotations(Boolean.TRUE.toString());
        interceptor.setContentTypeHandlerSelector(selector);

        var request = new MockHttpServletRequest();
        request.setContent(body.getBytes());
        request.setContentType(contentType);
        var root = new CompoundRoot();
        root.add(model);
        root.add(action);
        var stack = mock(ValueStack.class);
        when(stack.peek()).thenReturn(model);
        when(stack.getRoot()).thenReturn(root);
        ActionContext.of().withActionMapping(new ActionMapping()).withServletRequest(request)
                .withValueStack(stack).bind();
        var invocation = mock(ActionInvocation.class);
        when(invocation.getAction()).thenReturn(action);

        interceptor.intercept(invocation);
    }

    private static Cart proxied(Cart target) {
        var factory = new ProxyFactory(target);
        factory.setProxyTargetClass(true);
        return (Cart) factory.getProxy();
    }

    public static class Cart {
        private String item;

        public String getItem() {
            return item;
        }

        public void setItem(String item) {
            this.item = item;
        }
    }

    public static class CartAction extends ActionSupport implements ModelDriven<Cart> {
        private final transient Cart model;

        public CartAction(Cart model) {
            this.model = model;
        }

        @Override
        public Cart getModel() {
            return model;
        }
    }
}
