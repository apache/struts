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
package org.apache.struts2.ognl.accessor;

import org.apache.struts2.conversion.impl.XWorkConverter;
import org.apache.struts2.util.reflection.ReflectionContextState;
import ognl.NoSuchPropertyException;
import ognl.ObjectPropertyAccessor;
import ognl.OgnlContext;
import ognl.OgnlException;
import ognl.OgnlRuntime;

/**
 * Resolves a name only to a getter, a setter or a public field while {@link ReflectionContextState#DENY_METHOD_EXECUTION}
 * is set. OGNL on its own also tries any method that has the same name as the property.
 */
public class ObjectAccessor extends ObjectPropertyAccessor {
    @Override
    public Object getProperty(OgnlContext context, Object target, Object name) throws OgnlException {
        Object obj = ReflectionContextState.isDenyMethodExecution(context)
                ? readGetterOrField(context, target, name)
                : super.getProperty(context, target, name);

        context.put(XWorkConverter.LAST_BEAN_CLASS_ACCESSED, target.getClass());
        context.put(XWorkConverter.LAST_BEAN_PROPERTY_ACCESSED, name.toString());
        ReflectionContextState.updateCurrentPropertyPath(context, name);
        return obj;
    }

    /**
     * @since 7.6.0
     */
    @Override
    public void setProperty(OgnlContext context, Object target, Object name, Object value) throws OgnlException {
        if (ReflectionContextState.isDenyMethodExecution(context)) {
            writeSetterOrField(context, target, name, value);
        } else {
            super.setProperty(context, target, name, value);
        }
    }

    private Object readGetterOrField(OgnlContext context, Object target, Object name) throws OgnlException {
        if (OgnlRuntime.hasGetMethod(context, target, target.getClass(), name.toString())) {
            return super.getProperty(context, target, name);
        }
        try {
            Object value = OgnlRuntime.getFieldValue(context, target, name.toString(), true);
            if (value != OgnlRuntime.NotFound) {
                return value;
            }
        } catch (NoSuchFieldException e) {
            throw new NoSuchPropertyException(target, name, e);
        }
        throw new NoSuchPropertyException(target, name);
    }

    private void writeSetterOrField(OgnlContext context, Object target, Object name, Object value) throws OgnlException {
        if (OgnlRuntime.hasSetMethod(context, target, target.getClass(), name.toString())) {
            super.setProperty(context, target, name, value);
        } else if (!writeField(context, target, name.toString(), value)) {
            throw new NoSuchPropertyException(target, name);
        }
    }

    private static boolean writeField(OgnlContext context, Object target, String name, Object value) throws OgnlException {
        try {
            return OgnlRuntime.setFieldValue(context, target, name, value, true);
        } catch (IllegalArgumentException e) {
            throw new OgnlException(name, e);
        }
    }
}
