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
package org.apache.struts2.json;

import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionSupport;
import org.apache.struts2.ModelDriven;
import org.apache.struts2.junit.StrutsJUnit4TestCase;
import org.apache.struts2.mock.MockActionInvocation;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.ValueStackFactory;
import org.junit.Test;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.target.SingletonTargetSource;

import static org.assertj.core.api.Assertions.assertThat;

public class JSONInterceptorProxiedModelTest extends StrutsJUnit4TestCase<Object> {

    private static final String BODY =
            "{\"item\":\"fromBody\",\"exposeProxy\":true,\"preFiltered\":true,\"targetSource\":null}";

    @Test
    public void plainModelTakesItsOwnProperty() throws Exception {
        var model = new Cart();

        intercept(model, BODY);

        assertThat(model.getItem()).isEqualTo("fromBody");
    }

    @Test
    public void proxiedModelTakesItsOwnProperty() throws Exception {
        var model = proxied(new Cart());

        intercept(model, BODY);

        assertThat(model.getItem()).isEqualTo("fromBody");
    }

    @Test
    public void proxiedModelKeepsItsProxySettings() throws Exception {
        var model = proxied(new Cart());

        intercept(model, BODY);

        assertProxySettingsUnchanged(model);
    }

    private static void assertProxySettingsUnchanged(Cart model) {
        var proxy = (Advised) model;
        assertThat(proxy.isExposeProxy()).isFalse();
        assertThat(proxy.isPreFiltered()).isFalse();
        assertThat(proxy.getTargetSource()).isInstanceOf(SingletonTargetSource.class);
    }

    private void intercept(Cart model, String body) throws Exception {
        var action = new CartAction(model);
        ValueStack stack = container.getInstance(ValueStackFactory.class).createValueStack();
        ActionContext context = stack.getActionContext()
                .withContainer(container)
                .withServletRequest(request)
                .withServletResponse(response)
                .withValueStack(stack)
                .bind();
        stack.push(action);
        stack.push(model);
        var invocation = new MockActionInvocation();
        invocation.setAction(action);
        invocation.setInvocationContext(context);
        invocation.setStack(stack);
        request.setContent(body.getBytes());
        request.addHeader("Content-Type", "application/json");

        container.inject(JSONInterceptor.class).intercept(invocation);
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
