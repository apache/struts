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
package org.apache.struts2.rest.handler.jackson;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.DeserializationConfig;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.deser.BeanDeserializerBuilder;
import com.fasterxml.jackson.databind.deser.BeanDeserializerModifier;
import com.fasterxml.jackson.databind.deser.SettableBeanProperty;
import com.fasterxml.jackson.databind.introspect.AnnotatedMember;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.opensymphony.xwork2.util.ProxyUtil;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Keeps a request body from being bound to the properties that belong to a proxy and not to the class behind it.
 * Only the properties of proxy classes are checked, and each one when it is about to be set, because whether a
 * property belongs to the proxy depends on the object being updated.
 *
 * @since 6.14.0
 */
public final class ProxyPropertyModule {

    private static final Logger LOG = LogManager.getLogger(ProxyPropertyModule.class);

    private ProxyPropertyModule() {
    }

    public static SimpleModule module() {
        SimpleModule module = new SimpleModule("StrutsProxyProperties");
        module.setDeserializerModifier(new ProxyClassModifier());
        return module;
    }

    private static final class ProxyClassModifier extends BeanDeserializerModifier {

        private static final long serialVersionUID = 1L;

        @Override
        public BeanDeserializerBuilder updateBuilder(DeserializationConfig config, BeanDescription beanDesc,
                                                     BeanDeserializerBuilder builder) {
            if (!isProxyClass(beanDesc.getBeanClass())) {
                return builder;
            }
            List<SettableBeanProperty> properties = new ArrayList<>();
            for (Iterator<SettableBeanProperty> it = builder.getProperties(); it.hasNext(); ) {
                properties.add(it.next());
            }
            for (SettableBeanProperty property : properties) {
                builder.addOrReplaceProperty(new ProxyCheckedProperty(property), true);
            }
            return builder;
        }

        private static boolean isProxyClass(Class<?> type) {
            return Proxy.isProxyClass(type) || type.getName().contains("$$");
        }
    }

    private static final class ProxyCheckedProperty extends SettableBeanProperty.Delegating {

        private static final long serialVersionUID = 1L;

        private ProxyCheckedProperty(SettableBeanProperty delegate) {
            super(delegate);
        }

        @Override
        protected SettableBeanProperty withDelegate(SettableBeanProperty delegate) {
            return new ProxyCheckedProperty(delegate);
        }

        @Override
        public void deserializeAndSet(JsonParser parser, DeserializationContext context, Object instance)
                throws IOException {
            if (belongsToProxy(instance)) {
                parser.skipChildren();
                return;
            }
            delegate.deserializeAndSet(parser, context, instance);
        }

        @Override
        public Object deserializeSetAndReturn(JsonParser parser, DeserializationContext context, Object instance)
                throws IOException {
            if (belongsToProxy(instance)) {
                parser.skipChildren();
                return instance;
            }
            return delegate.deserializeSetAndReturn(parser, context, instance);
        }

        @Override
        public void set(Object instance, Object value) throws IOException {
            if (!belongsToProxy(instance)) {
                delegate.set(instance, value);
            }
        }

        @Override
        public Object setAndReturn(Object instance, Object value) throws IOException {
            return belongsToProxy(instance) ? instance : delegate.setAndReturn(instance, value);
        }

        private boolean belongsToProxy(Object instance) {
            AnnotatedMember annotated = delegate.getMember();
            if (annotated != null && ProxyUtil.isDeclaredOnlyByProxy(annotated.getMember(), instance)) {
                LOG.debug("Ignoring body property [{}], it belongs to the proxy around [{}]", getName(),
                        ProxyUtil.ultimateTargetClass(instance).getName());
                return true;
            }
            return false;
        }
    }
}
