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
package org.apache.struts2.interceptor.parameter;

import org.apache.struts2.ActionSupport;
import org.apache.struts2.ModelDriven;
import org.apache.struts2.inject.Container;
import org.springframework.aop.framework.ProxyFactory;

import java.util.Map;

/**
 * Actions and models shared by the tests of the interceptors that bind request values.
 */
public final class MemberBindingFixtures {

    private MemberBindingFixtures() {
    }

    static GuardedParameterBinding bindingWithoutResolvedMemberCheck(Container container) {
        var binding = container.inject(StrutsGuardedParameterBinding.class);
        binding.setEnforceOnResolvedMember("false");
        return binding;
    }

    public static Invoice proxyOf(Invoice invoice) {
        var factory = new ProxyFactory(invoice);
        factory.setProxyTargetClass(true);
        return (Invoice) factory.getProxy();
    }

    public abstract static class SanityAction extends ActionSupport {
        String sanity;

        public String getSanity() {
            return sanity;
        }

        @StrutsParameter
        public void setSanity(String sanity) {
            this.sanity = sanity;
        }
    }

    public static class Order {
        public String customer;
    }

    public static class PlainOrderAction extends SanityAction {
        String customer = "guest";

        public String getCustomer() {
            return customer;
        }

        public void setCustomer(String customer) {
            this.customer = customer;
        }
    }

    public static class OrderAction extends PlainOrderAction implements ModelDriven<Order> {
        private final Order model = new Order();

        @Override
        public Order getModel() {
            return model;
        }
    }

    public static class Invoice {
        private String customer;

        public String getCustomer() {
            return customer;
        }

        public void setCustomer(String customer) {
            this.customer = customer;
        }
    }

    public static class InvoiceAction extends PlainOrderAction implements ModelDriven<Invoice> {
        private final Invoice model;

        public InvoiceAction(Invoice model) {
            this.model = model;
        }

        @Override
        public Invoice getModel() {
            return model;
        }
    }

    public static class AccountAction extends SanityAction implements ModelDriven<Map<String, Object>> {
        private final Map<String, Object> model;
        String owner = "alice";

        public AccountAction(Map<String, Object> model) {
            this.model = model;
        }

        public String getOwner() {
            return owner;
        }

        public void setOwner(String owner) {
            this.owner = owner;
        }

        @Override
        public Map<String, Object> getModel() {
            return model;
        }
    }

    public static class Panel {
        private String title = "title";

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }
    }

    public static class DashboardAction extends SanityAction {
        private final Panel top = new Panel();
        final Panel bottom = new Panel();
        String owner = "alice";

        @StrutsParameter(depth = 1)
        public Panel getTop() {
            return top;
        }

        @StrutsParameter(depth = 1)
        public Panel getBottom() {
            return bottom;
        }

        public String getOwner() {
            return owner;
        }

        public void setOwner(String owner) {
            this.owner = owner;
        }
    }
}
