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

import org.apache.commons.lang3.ClassUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.conversion.TypeConverter;
import org.apache.struts2.conversion.impl.XWorkConverter;
import org.apache.struts2.forward.ForwardContext;
import org.apache.struts2.forward.ForwardParameter;
import org.apache.struts2.inject.Inject;
import org.apache.struts2.ognl.OgnlUtil;
import org.apache.struts2.util.ProxyService;

import java.beans.IntrospectionException;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;

/**
 * Applies the values handed off by the {@code forward} result to the target action. A value is set only through a
 * top-level setter of the action annotated with {@link ForwardParameter}; anything else is dropped with a warning.
 * Place it after {@code params}, so a handed-off value wins over a request parameter of the same name.
 *
 * @since 7.6.0
 */
public class ForwardParametersInterceptor extends AbstractInterceptor {

    private static final Logger LOG = LogManager.getLogger(ForwardParametersInterceptor.class);

    private transient OgnlUtil ognlUtil;
    private transient TypeConverter typeConverter;
    private transient ProxyService proxyService;

    @Inject
    public void setOgnlUtil(OgnlUtil ognlUtil) {
        this.ognlUtil = ognlUtil;
    }

    @Inject
    public void setTypeConverter(XWorkConverter typeConverter) {
        this.typeConverter = typeConverter;
    }

    @Inject
    public void setProxyService(ProxyService proxyService) {
        this.proxyService = proxyService;
    }

    @Override
    public String intercept(ActionInvocation invocation) throws Exception {
        Map<String, Object> context = invocation.getInvocationContext().getContextMap();
        if (context.remove(ForwardContext.HANDOFF) instanceof Map<?, ?> handoff && !handoff.isEmpty()) {
            Object action = invocation.getAction();
            Class<?> targetClass = proxyService.ultimateTargetClass(action);
            for (Map.Entry<?, ?> entry : handoff.entrySet()) {
                apply(context, action, targetClass, String.valueOf(entry.getKey()), entry.getValue());
            }
        }
        return invocation.invoke();
    }

    private void apply(Map<String, Object> context, Object action, Class<?> targetClass, String name, Object value)
            throws ReflectiveOperationException, IntrospectionException {
        Optional<Method> writeMethod = findAnnotatedWriteMethod(targetClass, name);
        if (writeMethod.isEmpty()) {
            LOG.warn("Dropping handed-off value [{}], [{}] has no setter for it annotated with @ForwardParameter",
                    name, targetClass.getName());
            return;
        }
        Method setter = writeMethod.get();
        Class<?> type = setter.getParameterTypes()[0];
        if (isAssignable(value, type)) {
            setter.invoke(action, value);
            return;
        }
        Object converted = value == null ? null : typeConverter.convertValue(context, action, setter, name, value, type);
        if (converted == null || converted == TypeConverter.NO_CONVERSION_POSSIBLE) {
            LOG.warn("Dropping handed-off value [{}], it cannot be converted to [{}] of [{}]",
                    name, type.getName(), targetClass.getName());
            return;
        }
        setter.invoke(action, converted);
    }

    private Optional<Method> findAnnotatedWriteMethod(Class<?> targetClass, String name) throws IntrospectionException {
        return Arrays.stream(ognlUtil.getBeanInfo(targetClass).getPropertyDescriptors())
                .filter(descriptor -> descriptor.getName().equals(name))
                .map(PropertyDescriptor::getWriteMethod)
                .filter(method -> method != null && method.isAnnotationPresent(ForwardParameter.class))
                .findFirst();
    }

    private static boolean isAssignable(Object value, Class<?> type) {
        return value == null ? !type.isPrimitive() : ClassUtils.isAssignable(value.getClass(), type);
    }
}
