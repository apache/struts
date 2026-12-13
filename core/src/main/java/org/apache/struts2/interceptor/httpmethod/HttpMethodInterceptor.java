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
package org.apache.struts2.interceptor.httpmethod;

import org.apache.commons.lang3.ClassUtils;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.action.Action;
import org.apache.struts2.inject.Inject;
import org.apache.struts2.interceptor.AbstractInterceptor;
import org.apache.struts2.interceptor.ResultResolution;
import org.apache.struts2.util.AnnotationUtils;
import org.apache.struts2.util.ProxyService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Interceptor is used to control with what http methods action can be called,
 * if request with not allowed method was performed, {@link #badRequestResultName}
 * will be returned or if action implements {@link HttpMethodAware}
 * and {@link HttpMethodAware#getBadRequestResultName()} returns non-null result name,
 * thus value will be used instead.
 * <p/>
 * To limit allowed http methods, annotate action class with {@link AllowedHttpMethod} and specify,
 * which methods are allowed. You can also use shorter versions {@link HttpGet}, {@link HttpHead},
 * {@link HttpPost}, {@link HttpPut}, {@link HttpDelete} and {@link HttpGetOrPost}
 * <p>
 * You can combine any of these annotations to achieve required allowed methods' filtering.
 * <p>
 * Method annotations apply to the invoked method, including the implicit {@code execute()} method.
 * Its annotation takes precedence; otherwise annotated declarations are looked up through the class
 * and interface hierarchy. Class annotations are looked up only when no method annotation is found.
 * For a proxied action the annotations are read from the class behind the proxy.
 * Restrictions apply to {@link HttpServletRequest#getMethod()}, not a {@code _method} parameter.
 * <p>
 * The allowed methods can also be declared on the action in XML with the {@code http-method} attribute.
 * When both the attribute and annotations are present, the request method must satisfy both.
 * <p>
 * If no result can be resolved under the bad request result name, the response is
 * {@code 405 Method Not Allowed} with an {@code Allow} header listing the accepted methods.
 *
 * @see HttpMethodAware
 * @see HttpMethod
 * @see AllowedHttpMethod
 * @see HttpGet
 * @see HttpHead
 * @see HttpPost
 * @see HttpPut
 * @see HttpDelete
 * @see HttpGetOrPost
 * @since 6.2.0
 */
public class HttpMethodInterceptor extends AbstractInterceptor {

    @SuppressWarnings({"unchecked"})
    private static final Class<? extends Annotation>[] HTTP_METHOD_ANNOTATIONS = new Class[]{
        AllowedHttpMethod.class,
        HttpGet.class,
        HttpHead.class,
        HttpPost.class,
        HttpGetOrPost.class,
        HttpPut.class,
        HttpDelete.class
    };

    private static final Logger LOG = LogManager.getLogger(HttpMethodInterceptor.class);

    private String badRequestResultName = "bad-request";
    private ProxyService proxyService;

    @Inject
    public void setProxyService(ProxyService proxyService) {
        this.proxyService = proxyService;
    }

    @Override
    public String intercept(ActionInvocation invocation) throws Exception {
        Object action = invocation.getAction();
        HttpServletRequest request = invocation.getInvocationContext().getServletRequest();

        if (action instanceof HttpMethodAware) {
            HttpMethod requestedHttpMethod = HttpMethod.parseOrNull(request.getMethod());
            LOG.debug("Action: {} implements: {}, setting request method: {} (parsed as: {})",
                action, HttpMethodAware.class.getSimpleName(), request.getMethod(), requestedHttpMethod);
            ((HttpMethodAware) (action)).setMethod(requestedHttpMethod);
        }

        Class<?> actionClass = proxyService.ultimateTargetClass(action);
        Method method = resolveInvokedMethod(invocation, actionClass);
        if (method != null) {
            AnnotatedElement methodElement = findNearestAnnotatedOverride(actionClass, method);
            if (methodElement != null) {
                LOG.debug("Action's method: {} annotated with: {}, checking if request: {} meets allowed methods!",
                    invocation.getProxy().getMethod(), AllowedHttpMethod.class.getSimpleName(), request.getMethod());
                return doIntercept(invocation, methodElement);
            }
        }
        AnnotatedElement classElement = findNearestAnnotatedType(actionClass);
        if (classElement != null) {
            LOG.debug("Action: {} annotated with: {}, checking if request: {} meets allowed methods!",
                action, AllowedHttpMethod.class.getSimpleName(), request.getMethod());
            return doIntercept(invocation, classElement);
        }

        Set<HttpMethod> configuredMethods = invocation.getProxy().getConfig().getHttpMethods();
        if (!configuredMethods.isEmpty()) {
            LOG.debug("Action: {} declares http-method: {}, checking if request: {} meets allowed methods!",
                action, configuredMethods, request.getMethod());
            return checkAllowedMethods(invocation, configuredMethods);
        }

        return invocation.invoke();
    }

    protected String doIntercept(ActionInvocation invocation, AnnotatedElement element) throws Exception {
        Set<HttpMethod> allowedMethods = EnumSet.noneOf(HttpMethod.class);
        allowedMethods.addAll(readAllowedMethods(element));

        Set<HttpMethod> configuredMethods = invocation.getProxy().getConfig().getHttpMethods();
        if (!configuredMethods.isEmpty()) {
            allowedMethods.retainAll(configuredMethods);
        }

        return checkAllowedMethods(invocation, allowedMethods);
    }

    private Method resolveInvokedMethod(ActionInvocation invocation, Class<?> actionClass) throws NoSuchMethodException {
        String methodName = invocation.getProxy().getMethod();
        if (methodName == null || methodName.isEmpty()) {
            return null;
        }
        try {
            return actionClass.getMethod(methodName);
        } catch (NoSuchMethodException e) {
            if (invocation.getProxy().isMethodSpecified()) {
                throw e;
            }
            // An absent implicit execute() can be handled by an UnknownHandler during invocation.
            return null;
        }
    }

    /** Resolves the invoked method first, then annotated declarations at each class and its interfaces. */
    private AnnotatedElement findNearestAnnotatedOverride(Class<?> actionClass, Method method) {
        if (!isPublicInstanceMethod(method)) {
            return null;
        }
        if (AnnotationUtils.isAnnotatedBy(method, HTTP_METHOD_ANNOTATIONS)) {
            return method;
        }
        for (Class<?> type = actionClass; type != null; type = type.getSuperclass()) {
            AnnotatedElement found = declaredOverrideAnnotatedIn(type, method);
            if (found != null) {
                return found;
            }
            for (Class<?> iface : interfacesAtLevel(type)) {
                found = declaredOverrideAnnotatedIn(iface, method);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private AnnotatedElement declaredOverrideAnnotatedIn(Class<?> type, Method method) {
        try {
            Method candidate = type.getDeclaredMethod(method.getName(), method.getParameterTypes());
            return isPublicInstanceMethod(candidate) && AnnotationUtils.isAnnotatedBy(candidate, HTTP_METHOD_ANNOTATIONS)
                ? candidate : null;
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private boolean isPublicInstanceMethod(Method method) {
        return Modifier.isPublic(method.getModifiers()) && !Modifier.isStatic(method.getModifiers());
    }

    /** Checks each class before its interfaces, including their superinterfaces, then its superclass. */
    private AnnotatedElement findNearestAnnotatedType(Class<?> actionClass) {
        for (Class<?> type = actionClass; type != null; type = type.getSuperclass()) {
            if (AnnotationUtils.isAnnotatedBy(type, HTTP_METHOD_ANNOTATIONS)) {
                return type;
            }
            for (Class<?> iface : interfacesAtLevel(type)) {
                if (AnnotationUtils.isAnnotatedBy(iface, HTTP_METHOD_ANNOTATIONS)) {
                    return iface;
                }
            }
        }
        return null;
    }

    private Set<Class<?>> interfacesAtLevel(Class<?> type) {
        Set<Class<?>> interfaces = new LinkedHashSet<>();
        for (Class<?> iface : type.getInterfaces()) {
            interfaces.add(iface);
            interfaces.addAll(ClassUtils.getAllInterfaces(iface));
        }
        return interfaces;
    }

    private String checkAllowedMethods(ActionInvocation invocation, Set<HttpMethod> allowedMethods) throws Exception {
        HttpServletRequest request = invocation.getInvocationContext().getServletRequest();
        String requestedMethod = request.getMethod();

        if (isAllowed(requestedMethod, allowedMethods)) {
            LOG.trace("Request method: {} matches allowed methods: {}, continuing invocation!", requestedMethod, allowedMethods);
            return invocation.invoke();
        } else {
            LOG.trace("Request method: {} doesn't match allowed methods: {}, rejecting request!", requestedMethod, allowedMethods);
            return rejectRequest(invocation, allowedMethods);
        }
    }

    private boolean isAllowed(String requestedMethod, Set<HttpMethod> allowedMethods) {
        HttpMethod method = HttpMethod.parseOrNull(requestedMethod);
        return method != null && allowedMethods.contains(method);
    }

    /**
     * @return the bad request result name when the action maps that result, otherwise {@link Action#NONE}
     * after sending {@code 405 Method Not Allowed} with an {@code Allow} header
     * @since 7.5.0
     */
    protected String rejectRequest(ActionInvocation invocation, Collection<HttpMethod> allowedMethods) throws IOException {
        String resultName = getBadRequestResultName(invocation);
        if (ResultResolution.canResolve(invocation, resultName)) {
            return resultName;
        }

        LOG.debug("No result mapped for: {}, sending: {} with allowed methods: {}",
            resultName, HttpServletResponse.SC_METHOD_NOT_ALLOWED, allowedMethods);
        HttpServletResponse response = invocation.getInvocationContext().getServletResponse();
        response.setHeader("Allow", allowedMethods.stream().map(HttpMethod::name).collect(Collectors.joining(", ")));
        response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        return Action.NONE;
    }

    protected List<HttpMethod> readAllowedMethods(AnnotatedElement element) {
        List<HttpMethod> allowedMethods = new ArrayList<>();
        if (AnnotationUtils.isAnnotatedBy(element, AllowedHttpMethod.class)) {
            allowedMethods.addAll(Arrays.asList(element.getAnnotation(AllowedHttpMethod.class).value()));
        }
        if (AnnotationUtils.isAnnotatedBy(element, HttpGet.class)) {
            allowedMethods.addAll(Arrays.asList(element.getAnnotation(HttpGet.class).value()));
        }
        if (AnnotationUtils.isAnnotatedBy(element, HttpHead.class)) {
            allowedMethods.addAll(Arrays.asList(element.getAnnotation(HttpHead.class).value()));
        }
        if (AnnotationUtils.isAnnotatedBy(element, HttpPost.class)) {
            allowedMethods.addAll(Arrays.asList(element.getAnnotation(HttpPost.class).value()));
        }
        if (AnnotationUtils.isAnnotatedBy(element, HttpPut.class)) {
            allowedMethods.addAll(Arrays.asList(element.getAnnotation(HttpPut.class).value()));
        }
        if (AnnotationUtils.isAnnotatedBy(element, HttpDelete.class)) {
            allowedMethods.addAll(Arrays.asList(element.getAnnotation(HttpDelete.class).value()));
        }
        if (AnnotationUtils.isAnnotatedBy(element, HttpGetOrPost.class)) {
            allowedMethods.addAll(Arrays.asList(element.getAnnotation(HttpGetOrPost.class).value()));
        }
        return Collections.unmodifiableList(allowedMethods);
    }

    protected String getBadRequestResultName(ActionInvocation invocation) {
        Object action = invocation.getAction();
        String resultName = badRequestResultName;
        if (action instanceof HttpMethodAware) {
            String actionResultName = ((HttpMethodAware) action).getBadRequestResultName();
            if (actionResultName != null) {
                resultName = actionResultName;
            }
        }
        LOG.trace("Bad request result name is: {}", resultName);
        return resultName;
    }

    public void setBadRequestResultName(String badRequestResultName) {
        this.badRequestResultName = badRequestResultName;
    }

}
