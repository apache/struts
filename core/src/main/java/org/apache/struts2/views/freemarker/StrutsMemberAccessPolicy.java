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
package org.apache.struts2.views.freemarker;

import freemarker.ext.beans.ClassMemberAccessPolicy;
import freemarker.ext.beans.MemberAccessPolicy;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import ognl.OgnlContext;
import org.apache.struts2.ognl.SecurityMemberAccessConfig;
import org.apache.struts2.util.StrutsUtil;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.location.Locatable;
import org.apache.struts2.util.location.Location;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.security.Principal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static java.util.Map.entry;

/**
 * Applies the classes and packages excluded from OGNL expressions to the members a FreeMarker template reaches, on top
 * of the policy it is given. The objects Struts itself puts in the template model belong to excluded packages, so the
 * methods a view needs from them are listed here.
 *
 * @since 7.6.0
 */
public class StrutsMemberAccessPolicy implements MemberAccessPolicy {

    private static final Map<Class<?>, Set<Signature>> VIEW_METHODS = Map.ofEntries(
            entry(Object.class, methods(Object.class, "equals", "getClass", "hashCode", "toString")),
            entry(Class.class, methods(Class.class, "getName", "getSimpleName")),
            entry(Throwable.class, methods(Throwable.class, "getCause", "getLocalizedMessage", "getMessage", "getStackTrace")),
            entry(Principal.class, methods(Principal.class, "getName")),
            entry(Locatable.class, methods(Locatable.class, "getLocation")),
            entry(Location.class, methods(Location.class, "getColumnNumber", "getDescription", "getLineNumber", "getSnippet",
                    "getURI")),
            entry(ValueStack.class, methods(ValueStack.class, "findString", "findValue", "getContext", "pop", "push",
                    "setValue")),
            entry(OgnlContext.class, methods(OgnlContext.class, "containsKey", "get", "isEmpty", "keySet", "size")),
            entry(StrutsUtil.class, methods(StrutsUtil.class, "buildUrl", "findString", "findValue", "getContext", "getText",
                    "include", "isTrue", "makeSelectList", "toInt", "toLong", "toString", "toStringSafe",
                    "translateVariables", "urlEncode")),
            entry(HttpServletRequest.class, methods(HttpServletRequest.class, "getAttribute", "getAttributeNames",
                    "getCharacterEncoding", "getContentType", "getContextPath", "getHeader", "getHeaderNames",
                    "getHeaders", "getLocale", "getLocales", "getMethod", "getParameter", "getParameterMap",
                    "getParameterNames", "getParameterValues", "getPathInfo", "getQueryString", "getRemoteUser",
                    "getRequestURI", "getRequestURL", "getScheme", "getServerName", "getServerPort", "getServletPath",
                    "getUserPrincipal", "isSecure", "isUserInRole")),
            entry(HttpServletResponse.class, methods(HttpServletResponse.class, "encodeRedirectURL", "encodeURL",
                    "getCharacterEncoding", "getContentType", "getLocale", "getStatus", "isCommitted")),
            entry(HttpSession.class, methods(HttpSession.class, "getAttribute", "getAttributeNames", "getCreationTime",
                    "getId", "getLastAccessedTime", "getMaxInactiveInterval", "isNew")));

    private final MemberAccessPolicy basePolicy;
    private final SecurityMemberAccessConfig config;

    public StrutsMemberAccessPolicy(MemberAccessPolicy basePolicy, SecurityMemberAccessConfig config) {
        this.basePolicy = basePolicy;
        this.config = config;
    }

    @Override
    public ClassMemberAccessPolicy forClass(Class<?> contextClass) {
        ClassMemberAccessPolicy base = basePolicy.forClass(contextClass);
        return new ClassMemberAccessPolicy() {
            @Override
            public boolean isMethodExposed(Method method) {
                return base.isMethodExposed(method) && permits(contextClass, method);
            }

            @Override
            public boolean isConstructorExposed(Constructor<?> constructor) {
                return base.isConstructorExposed(constructor) && permits(contextClass, constructor);
            }

            @Override
            public boolean isFieldExposed(Field field) {
                return base.isFieldExposed(field) && permits(contextClass, field);
            }
        };
    }

    @Override
    public boolean isToStringAlwaysExposed() {
        return basePolicy.isToStringAlwaysExposed();
    }

    /**
     * @param contextClass the class of the object the template holds, which may be a subclass of the declaring one
     */
    boolean permits(Class<?> contextClass, Member member) {
        if (member instanceof Method method && isViewMethod(contextClass, method)) {
            return true;
        }
        return !config.isExcluded(contextClass) && !config.isExcluded(member.getDeclaringClass());
    }

    private static boolean isViewMethod(Class<?> contextClass, Method method) {
        Signature signature = Signature.of(method);
        return VIEW_METHODS.entrySet().stream()
                .anyMatch(entry -> entry.getKey().isAssignableFrom(contextClass) && entry.getValue().contains(signature));
    }

    private static Set<Signature> methods(Class<?> type, String... names) {
        Set<String> wanted = Set.of(names);
        return Arrays.stream(type.getMethods())
                .filter(method -> wanted.contains(method.getName()))
                .map(Signature::of)
                .collect(Collectors.toUnmodifiableSet());
    }

    private record Signature(String name, List<Class<?>> parameterTypes) {
        static Signature of(Method method) {
            return new Signature(method.getName(), List.of(method.getParameterTypes()));
        }
    }
}
