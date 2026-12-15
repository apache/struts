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
package org.apache.struts2.rest.handler;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.opensymphony.xwork2.ActionInvocation;
import org.junit.Test;
import org.springframework.aop.MethodBeforeAdvice;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.target.SingletonTargetSource;

import java.io.StringReader;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

public class ContentTypeHandlerProxiedTargetTest {

    private static final String JSON =
            "{\"item\":\"fromBody\",\"exposeProxy\":true,\"preFiltered\":true,\"targetSource\":null}";
    private static final String JSON_OWN_PROPERTY = "{\"item\":\"fromBody\"}";
    private static final String XML =
            "<cart><item>fromBody</item><exposeProxy>true</exposeProxy><preFiltered>true</preFiltered></cart>";
    private static final String XML_OWN_PROPERTY = "<cart><item>fromBody</item></cart>";
    private static final String JUNEAU_XML_OWN_PROPERTY = "<object><item>fromBody</item></object>";

    @Test
    public void jacksonJsonBindsThePlainTargetsOwnProperty() throws Exception {
        Cart target = new Cart();

        bind(new JacksonJsonHandler(), target, JSON_OWN_PROPERTY);

        assertThat(target.getItem()).isEqualTo("fromBody");
    }

    @Test
    public void jacksonJsonBindsOnlyTheOwnPropertyOfAClassProxy() throws Exception {
        Cart target = classProxy();

        bind(new JacksonJsonHandler(), target, JSON);

        assertThat(target.getItem()).isEqualTo("fromBody");
        assertProxySettingsUnchanged(target);
    }

    @Test
    public void jacksonJsonBindsOnlyTheOwnPropertyOfAnInterfaceProxy() throws Exception {
        Item target = interfaceProxy();

        bind(new JacksonJsonHandler(), target, JSON);

        assertThat(target.getItem()).isEqualTo("fromBody");
        assertProxySettingsUnchanged(target);
    }

    @Test
    public void jacksonXmlBindsThePlainTargetsOwnProperty() throws Exception {
        Cart target = new Cart();

        bind(new JacksonXmlHandler(), target, XML_OWN_PROPERTY);

        assertThat(target.getItem()).isEqualTo("fromBody");
    }

    @Test
    public void jacksonXmlBindsOnlyTheOwnPropertyOfAClassProxy() throws Exception {
        Cart target = classProxy();

        bind(new JacksonXmlHandler(), target, XML);

        assertThat(target.getItem()).isEqualTo("fromBody");
        assertProxySettingsUnchanged(target);
    }

    @Test
    public void jacksonXmlBindsOnlyTheOwnPropertyOfAnInterfaceProxy() throws Exception {
        Item target = interfaceProxy();

        bind(new JacksonXmlHandler(), target, XML);

        assertThat(target.getItem()).isEqualTo("fromBody");
        assertProxySettingsUnchanged(target);
    }

    @Test
    public void jacksonJsonBindsAListOfAClassProxyAsItDoesForAPlainTarget() throws Exception {
        String body = "{\"tags\":[\"first\",\"second\"]}";
        Cart plain = new Cart();
        Cart proxy = classProxy();

        bind(new JacksonJsonHandler(), plain, body);
        bind(new JacksonJsonHandler(), proxy, body);

        assertThat(plain.getTags()).containsExactly("first", "second");
        assertThat(proxy.getTags()).containsExactly("first", "second");
    }

    @Test
    public void jacksonXmlBindsAListOfAClassProxyAsItDoesForAPlainTarget() throws Exception {
        String body = "<cart><tags><tags>first</tags><tags>second</tags></tags></cart>";
        Cart plain = new Cart();
        Cart proxy = classProxy();

        bind(new JacksonXmlHandler(), plain, body);
        bind(new JacksonXmlHandler(), proxy, body);

        assertThat(plain.getTags()).containsExactly("first", "second");
        assertThat(proxy.getTags()).containsExactly("first", "second");
    }

    @Test
    public void jacksonJsonLeavesTheFieldsOfAClassProxyAlone() throws Exception {
        AtomicInteger adviceCalls = new AtomicInteger();
        ProxyFactory factory = new ProxyFactory(new FieldBoundCart());
        factory.setProxyTargetClass(true);
        factory.addAdvice((MethodBeforeAdvice) (method, args, advised) -> adviceCalls.incrementAndGet());
        FieldBoundCart target = (FieldBoundCart) factory.getProxy();

        bind(new JacksonJsonHandler(), target,
                "{\"item\":\"fromBody\",\"CGLIB$BOUND\":true,\"CGLIB$CALLBACK_0\":null}");

        adviceCalls.set(0);
        assertThat(target.getItem()).isEqualTo("fromBody");
        assertThat(adviceCalls.get()).isEqualTo(1);
    }

    @Test
    public void juneauXmlBindsThePlainTargetsOwnProperty() throws Exception {
        Cart target = new Cart();

        bind(new JuneauXmlHandler(), target, JUNEAU_XML_OWN_PROPERTY);

        assertThat(target.getItem()).isEqualTo("fromBody");
    }

    @Test
    public void juneauXmlBindsTheOwnPropertyOfAClassProxyAndLeavesTheProxyUsable() throws Exception {
        Cart target = classProxy();

        bind(new JuneauXmlHandler(), target, JUNEAU_XML_OWN_PROPERTY);

        assertThat(target.getItem()).isEqualTo("fromBody");
        assertProxySettingsUnchanged(target);
    }

    @Test
    public void juneauXmlBindsTheOwnPropertyOfAnInterfaceProxy() throws Exception {
        Item target = interfaceProxy();

        bind(new JuneauXmlHandler(), target, JUNEAU_XML_OWN_PROPERTY);

        assertThat(target.getItem()).isEqualTo("fromBody");
        assertProxySettingsUnchanged(target);
    }

    private static void bind(ContentTypeHandler handler, Object target, String body) throws Exception {
        handler.toObject(mock(ActionInvocation.class), new StringReader(body), target);
    }

    private static void assertProxySettingsUnchanged(Object target) {
        Advised proxy = (Advised) target;
        assertThat(proxy.isExposeProxy()).isFalse();
        assertThat(proxy.isPreFiltered()).isFalse();
        assertThat(proxy.getTargetSource()).isInstanceOf(SingletonTargetSource.class);
    }

    private static Cart classProxy() {
        ProxyFactory factory = new ProxyFactory(new Cart());
        factory.setProxyTargetClass(true);
        return (Cart) factory.getProxy();
    }

    private static Item interfaceProxy() {
        return (Item) new ProxyFactory(new Cart()).getProxy();
    }

    @JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
    public static class FieldBoundCart {
        private String item;

        public String getItem() {
            return item;
        }

        public void setItem(String item) {
            this.item = item;
        }
    }

    public interface Item {
        String getItem();

        void setItem(String item);
    }

    public static class Cart implements Item {
        private String item;
        private List<String> tags;

        @Override
        public String getItem() {
            return item;
        }

        @Override
        public void setItem(String item) {
            this.item = item;
        }

        public List<String> getTags() {
            return tags;
        }

        public void setTags(List<String> tags) {
            this.tags = tags;
        }
    }
}
