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
import freemarker.ext.beans.DefaultMemberAccessPolicy;
import freemarker.ext.beans.MemberAccessPolicy;
import freemarker.template.Version;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.ognl.SecurityMemberAccess;
import org.apache.struts2.ognl.SecurityMemberAccessConfig;
import org.apache.struts2.util.StrutsUtil;
import org.apache.struts2.util.ValueStack;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * FreeMarker {@link MemberAccessPolicy} that composes FreeMarker's {@link DefaultMemberAccessPolicy}
 * with Struts' {@link SecurityMemberAccessConfig} exclusion rules (excluded classes, excluded
 * packages, excluded package patterns, default-package restrictions, and static field access).
 * <p>
 * Any member denied by FreeMarker's delegate policy remains denied; this policy only narrows access.
 * {@link ValueStack} methods required by Struts' built-in FreeMarker UI templates remain accessible
 * on {@link ValueStack} instances while keeping internal {@code OgnlValueStack} setters and
 * {@code getActionContext()} blocked. Similarly, read-only {@link Map} methods remain accessible on
 * {@code ognl.OgnlContext} so {@code debug.ftl} can inspect stack context keys without exposing
 * {@code OgnlContext} internals.
 *
 * @since 7.6.0
 */
public class StrutsFreemarkerMemberAccessPolicy implements MemberAccessPolicy {

    private static final Logger LOG = LogManager.getLogger(StrutsFreemarkerMemberAccessPolicy.class);

    private static final String OGNL_CONTEXT_CLASS = "ognl.OgnlContext";

    private static final Set<String> VALUE_STACK_ALLOWED_METHODS = Set.of(
            "findValue",
            "findString",
            "getContext",
            "peek",
            "pop",
            "push",
            "size",
            "getRoot",
            "set",
            "setValue",
            "setParameter",
            "getExprOverrides"
    );

    private static final Set<String> READ_ONLY_MAP_METHODS = Set.of(
            "get",
            "keySet",
            "values",
            "entrySet",
            "containsKey",
            "containsValue",
            "size",
            "isEmpty"
    );

    private static final Set<String> STRUTS_UTIL_ALLOWED_METHODS = Set.of(
            "isTrue",
            "findString",
            "urlEncode",
            "buildUrl",
            "getText",
            "getContext",
            "translateVariables",
            "makeSelectList",
            "toInt",
            "toLong",
            "toString",
            "toStringSafe"
    );

    private static final Set<String> HTTP_SERVLET_REQUEST_ALLOWED_METHODS = Set.of(
            "getAttribute",
            "getAttributeNames",
            "getCharacterEncoding",
            "getContentLength",
            "getContentLengthLong",
            "getContentType",
            "getContextPath",
            "getHeader",
            "getHeaderNames",
            "getHeaders",
            "getLocale",
            "getLocales",
            "getMethod",
            "getParameter",
            "getParameterMap",
            "getParameterNames",
            "getParameterValues",
            "getPathInfo",
            "getProtocol",
            "getQueryString",
            "getRemoteAddr",
            "getRemoteHost",
            "getRemoteUser",
            "getRequestURI",
            "getRequestURL",
            "getScheme",
            "getServerName",
            "getServerPort",
            "getServletPath",
            "isSecure",
            "isUserInRole"
    );

    private static final Set<String> HTTP_SERVLET_RESPONSE_ALLOWED_METHODS = Set.of(
            "encodeRedirectURL",
            "encodeURL",
            "getCharacterEncoding",
            "getContentType",
            "getLocale"
    );

    private static final Set<String> HTTP_SESSION_ALLOWED_METHODS = Set.of(
            "getAttribute",
            "getAttributeNames",
            "getCreationTime",
            "getId",
            "getLastAccessedTime",
            "getMaxInactiveInterval",
            "isNew"
    );

    private static final ClassMemberAccessPolicy DENY_ALL = new ClassMemberAccessPolicy() {
        @Override
        public boolean isMethodExposed(Method method) {
            return false;
        }

        @Override
        public boolean isConstructorExposed(Constructor<?> constructor) {
            return false;
        }

        @Override
        public boolean isFieldExposed(Field field) {
            return false;
        }
    };

    private final MemberAccessPolicy delegate;
    private final Set<String> excludedClasses;
    private final Set<String> excludedPackageNames;
    private final Set<Pattern> excludedPackageNamePatterns;
    private final Set<String> excludedPackageExemptClasses;
    private final boolean disallowDefaultPackageAccess;
    private final boolean allowStaticFieldAccess;

    public StrutsFreemarkerMemberAccessPolicy(
            SecurityMemberAccessConfig securityMemberAccessConfig,
            Version incompatibleImprovements) {
        this(securityMemberAccessConfig, DefaultMemberAccessPolicy.getInstance(incompatibleImprovements));
    }

    public StrutsFreemarkerMemberAccessPolicy(
            SecurityMemberAccessConfig securityMemberAccessConfig,
            MemberAccessPolicy delegate) {
        Objects.requireNonNull(securityMemberAccessConfig, "securityMemberAccessConfig must not be null");
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
        this.excludedClasses = securityMemberAccessConfig.getExcludedClasses();
        this.excludedPackageNames = securityMemberAccessConfig.getExcludedPackageNames();
        this.excludedPackageNamePatterns = securityMemberAccessConfig.getExcludedPackageNamePatterns();
        this.excludedPackageExemptClasses = securityMemberAccessConfig.getExcludedPackageExemptClasses();
        this.disallowDefaultPackageAccess = securityMemberAccessConfig.isDisallowDefaultPackageAccess();
        this.allowStaticFieldAccess = securityMemberAccessConfig.isAllowStaticFieldAccess();
    }

    @Override
    public ClassMemberAccessPolicy forClass(Class<?> contextClass) {
        if (ValueStack.class.isAssignableFrom(contextClass)) {
            return allowOnlyMethods(contextClass, VALUE_STACK_ALLOWED_METHODS);
        }
        if (StrutsUtil.class.isAssignableFrom(contextClass)) {
            return allowOnlyMethods(contextClass, STRUTS_UTIL_ALLOWED_METHODS);
        }
        if (OGNL_CONTEXT_CLASS.equals(contextClass.getName()) && Map.class.isAssignableFrom(contextClass)) {
            return allowOnlyMethods(contextClass, READ_ONLY_MAP_METHODS);
        }
        if (HttpServletRequest.class.isAssignableFrom(contextClass)) {
            return allowOnlyMethods(contextClass, HTTP_SERVLET_REQUEST_ALLOWED_METHODS);
        }
        if (HttpServletResponse.class.isAssignableFrom(contextClass)) {
            return allowOnlyMethods(contextClass, HTTP_SERVLET_RESPONSE_ALLOWED_METHODS);
        }
        if (HttpSession.class.isAssignableFrom(contextClass)) {
            return allowOnlyMethods(contextClass, HTTP_SESSION_ALLOWED_METHODS);
        }

        if (isClassBlocked(contextClass)) {
            LOG.debug("Blocking FreeMarker member access to excluded class [{}]", contextClass.getName());
            return DENY_ALL;
        }

        ClassMemberAccessPolicy delegateClassPolicy = delegate.forClass(contextClass);
        return new ClassMemberAccessPolicy() {
            @Override
            public boolean isMethodExposed(Method method) {
                return delegateClassPolicy.isMethodExposed(method)
                        && !isClassBlocked(method.getDeclaringClass());
            }

            @Override
            public boolean isConstructorExposed(Constructor<?> constructor) {
                return delegateClassPolicy.isConstructorExposed(constructor)
                        && !isClassBlocked(constructor.getDeclaringClass());
            }

            @Override
            public boolean isFieldExposed(Field field) {
                if (!allowStaticFieldAccess && Modifier.isStatic(field.getModifiers())) {
                    return false;
                }
                return delegateClassPolicy.isFieldExposed(field)
                        && !isClassBlocked(field.getDeclaringClass());
            }
        };
    }

    private ClassMemberAccessPolicy allowOnlyMethods(Class<?> contextClass, Set<String> allowedMethodNames) {
        ClassMemberAccessPolicy delegateClassPolicy = delegate.forClass(contextClass);
        return new ClassMemberAccessPolicy() {
            @Override
            public boolean isMethodExposed(Method method) {
                return delegateClassPolicy.isMethodExposed(method)
                        && allowedMethodNames.contains(method.getName());
            }

            @Override
            public boolean isConstructorExposed(Constructor<?> constructor) {
                return false;
            }

            @Override
            public boolean isFieldExposed(Field field) {
                return false;
            }
        };
    }

    @Override
    public boolean isToStringAlwaysExposed() {
        return false;
    }

    protected boolean isClassBlocked(Class<?> clazz) {
        if (clazz == null || clazz == Object.class) {
            return false;
        }
        if (isExcludedClassHierarchy(clazz)) {
            return true;
        }
        if (!excludedPackageExemptClasses.contains(clazz.getName()) && isPackageExcluded(clazz)) {
            return true;
        }
        return disallowDefaultPackageAccess
                && !clazz.isArray()
                && !clazz.isPrimitive()
                && SecurityMemberAccess.toPackageName(clazz).isEmpty();
    }

    private boolean isExcludedClassHierarchy(Class<?> clazz) {
        if (excludedClasses.isEmpty()) {
            return false;
        }
        Deque<Class<?>> queue = new ArrayDeque<>();
        Set<Class<?>> visited = new HashSet<>();
        queue.add(clazz);
        while (!queue.isEmpty()) {
            Class<?> current = queue.poll();
            if (current == null || current == Object.class || !visited.add(current)) {
                continue;
            }
            if (excludedClasses.contains(current.getName())) {
                return true;
            }
            Class<?> superclass = current.getSuperclass();
            if (superclass != null && superclass != Object.class) {
                queue.add(superclass);
            }
            for (Class<?> iface : current.getInterfaces()) {
                queue.add(iface);
            }
        }
        return false;
    }

    private boolean isPackageExcluded(Class<?> clazz) {
        if (SecurityMemberAccess.isClassBelongsToPackages(clazz, excludedPackageNames)) {
            return true;
        }
        if (excludedPackageNamePatterns.isEmpty()) {
            return false;
        }
        String packageName = SecurityMemberAccess.toPackageName(clazz);
        for (Pattern pattern : excludedPackageNamePatterns) {
            if (pattern.matcher(packageName).matches()) {
                return true;
            }
        }
        return false;
    }
}
