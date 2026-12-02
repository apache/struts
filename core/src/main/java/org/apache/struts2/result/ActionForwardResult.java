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
package org.apache.struts2.result;

import jakarta.servlet.http.HttpServletRequest;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.ActionProxy;
import org.apache.struts2.ActionProxyFactory;
import org.apache.struts2.ServletActionContext;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsException;
import org.apache.struts2.config.ConfigurationException;
import org.apache.struts2.dispatcher.AttributeMap;
import org.apache.struts2.dispatcher.DispatcherConstants;
import org.apache.struts2.forward.ForwardContext;
import org.apache.struts2.forward.ForwardTargets;
import org.apache.struts2.inject.Inject;
import org.apache.struts2.interceptor.ForwardParametersInterceptor;
import org.apache.struts2.ognl.OgnlUtil;
import org.apache.struts2.util.ProxyService;
import org.apache.struts2.util.ValueStackFactory;

import java.beans.IntrospectionException;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Runs another action in the same request, with its own value stack, action context and interceptor stack;
 * the target's result renders. The target must be marked as a forward target, either with
 * {@link org.apache.struts2.forward.ForwardTarget} or with {@code forward-target="true"} on its {@code <action>}.
 * <p>
 * Parameters, all literal values (expressions are rejected):
 * <ul>
 *     <li><b>actionName</b> (default) - the name of the target action</li>
 *     <li><b>namespace</b> - the target's namespace, defaults to the current namespace</li>
 *     <li><b>method</b> - the target method, defaults to the one configured for the target</li>
 *     <li><b>pass</b> - comma-separated property names of the forwarding action whose values are handed off to the
 *     target; the target accepts them through setters annotated with
 *     {@link org.apache.struts2.forward.ForwardParameter}, applied by the {@code forwardParams} interceptor</li>
 * </ul>
 * The target binds the request parameters with its own interceptors; nothing else from the forwarding action,
 * including its errors and messages, is carried over. Nested forwards are limited by
 * {@value StrutsConstants#STRUTS_FORWARD_MAX_DEPTH}.
 *
 * @since 7.6.0
 */
public class ActionForwardResult implements NestedActionResult {

    private static final Logger LOG = LogManager.getLogger(ActionForwardResult.class);

    /**
     * @since 7.6.0
     */
    public static final String DEFAULT_PARAM = "actionName";

    private static final Pattern PROPERTY_NAME = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*");

    private String actionName;
    private String namespace;
    private String method;
    private List<String> pass = List.of();
    private int maxDepth;

    private ActionProxyFactory actionProxyFactory;
    private ValueStackFactory valueStackFactory;
    private ProxyService proxyService;
    private OgnlUtil ognlUtil;

    private ActionProxy proxy;

    /**
     * @since 7.6.0
     */
    @Inject
    public void setActionProxyFactory(ActionProxyFactory actionProxyFactory) {
        this.actionProxyFactory = actionProxyFactory;
    }

    /**
     * @since 7.6.0
     */
    @Inject
    public void setValueStackFactory(ValueStackFactory valueStackFactory) {
        this.valueStackFactory = valueStackFactory;
    }

    /**
     * @param proxyService resolves the target class behind a proxied action
     * @since 7.6.0
     */
    @Inject
    public void setProxyService(ProxyService proxyService) {
        this.proxyService = proxyService;
    }

    /**
     * @param ognlUtil introspects the forwarding action to read the handed-off values
     * @since 7.6.0
     */
    @Inject
    public void setOgnlUtil(OgnlUtil ognlUtil) {
        this.ognlUtil = ognlUtil;
    }

    /**
     * @param maxDepth the maximum number of nested forwards in one request
     * @since 7.6.0
     */
    @Inject(value = StrutsConstants.STRUTS_FORWARD_MAX_DEPTH)
    public void setMaxDepth(String maxDepth) {
        this.maxDepth = Integer.parseInt(maxDepth);
    }

    /**
     * @param actionName the target action name, a literal
     * @since 7.6.0
     */
    public void setActionName(String actionName) {
        this.actionName = actionName;
    }

    /**
     * @param namespace the target namespace, a literal; defaults to the current namespace
     * @since 7.6.0
     */
    public void setNamespace(String namespace) {
        this.namespace = namespace;
    }

    /**
     * @param method the target method, a literal; defaults to the one configured for the target
     * @since 7.6.0
     */
    public void setMethod(String method) {
        this.method = method;
    }

    /**
     * @param pass comma-separated simple property names of the forwarding action handed off to the target
     * @throws ConfigurationException if a name is not a simple property name
     * @since 7.6.0
     */
    public void setPass(String pass) {
        List<String> names = Arrays.stream(pass.split(","))
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .toList();
        for (String name : names) {
            if (!PROPERTY_NAME.matcher(name).matches()) {
                throw new ConfigurationException("Invalid property name [" + name + "] in pass, only simple property names are allowed");
            }
        }
        this.pass = names;
    }

    @Override
    public ActionProxy getProxy() {
        return proxy;
    }

    @Override
    public void execute(ActionInvocation invocation) throws Exception {
        ForwardTargets.requireStatic("actionName", actionName);
        ForwardTargets.requireStatic("namespace", namespace);
        ForwardTargets.requireStatic("method", method);
        String targetNamespace = namespace != null ? namespace : invocation.getProxy().getNamespace();

        ActionContext sourceContext = invocation.getInvocationContext();
        int depth = ForwardContext.currentDepth(sourceContext) + 1;
        if (depth > maxDepth) {
            throw new StrutsException("Forward depth limit [" + maxDepth + "] exceeded forwarding to "
                    + targetNamespace + "/" + actionName);
        }

        LOG.debug("Forwarding to action [{}/{}]", targetNamespace, actionName);
        Map<String, Object> handoff = collectHandoff(invocation.getAction());
        ActionInvocation sourceInvocation = sourceContext.getActionInvocation();
        try {
            ActionProxy targetProxy = actionProxyFactory.createActionProxy(
                    targetNamespace, actionName, method, createTargetContext(sourceContext, depth, handoff), true, true);
            Class<?> targetClass = proxyService.ultimateTargetClass(targetProxy.getAction());
            if (!ForwardTargets.isForwardTarget(targetProxy.getConfig(), targetClass)) {
                throw new StrutsException("Action [" + targetNamespace + "/" + actionName
                        + "] is not a forward target, mark it with @ForwardTarget or forward-target=\"true\"");
            }
            if (!handoff.isEmpty() && !hasForwardParametersInterceptor(targetProxy)) {
                throw new StrutsException("Action [" + targetNamespace + "/" + actionName
                        + "] receives handed-off values but its interceptor stack has no forwardParams interceptor");
            }
            proxy = targetProxy;
            executeWithTargetStackOnRequest(sourceContext.getServletRequest());
        } finally {
            sourceContext.withActionInvocation(sourceInvocation);
        }
    }

    private Map<String, Object> collectHandoff(Object sourceAction) throws Exception {
        Map<String, Object> handoff = new LinkedHashMap<>();
        if (pass.isEmpty()) {
            return handoff;
        }
        Class<?> sourceClass = proxyService.ultimateTargetClass(sourceAction);
        for (String name : pass) {
            Method readMethod = findReadMethod(sourceClass, name);
            if (readMethod == null) {
                throw new StrutsException("Cannot read property [" + name + "] to hand off from [" + sourceClass.getName() + "]");
            }
            handoff.put(name, readMethod.invoke(sourceAction));
        }
        return handoff;
    }

    private Method findReadMethod(Class<?> sourceClass, String name) throws IntrospectionException {
        return Arrays.stream(ognlUtil.getBeanInfo(sourceClass).getPropertyDescriptors())
                .filter(descriptor -> descriptor.getName().equals(name))
                .map(PropertyDescriptor::getReadMethod)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private static boolean hasForwardParametersInterceptor(ActionProxy targetProxy) {
        return targetProxy.getConfig().getInterceptors().stream()
                .anyMatch(mapping -> mapping.getInterceptor() instanceof ForwardParametersInterceptor);
    }

    private Map<String, Object> createTargetContext(ActionContext source, int depth, Map<String, Object> handoff) {
        Map<String, Object> context = ActionContext.of()
                .withValueStack(valueStackFactory.createValueStack())
                .withParameters(source.getParameters())
                .withSession(source.getSession())
                .withApplication(source.getApplication())
                .withLocale(source.getLocale())
                .withServletRequest(source.getServletRequest())
                .withServletResponse(source.getServletResponse())
                .withServletContext(source.getServletContext())
                .withContainer(source.getContainer())
                .withActionMapping(source.getActionMapping())
                .withPageContext(source.getPageContext())
                .with(DispatcherConstants.REQUEST, source.get(DispatcherConstants.REQUEST))
                .with(DispatcherConstants.SESSION, source.get(DispatcherConstants.SESSION))
                .with(DispatcherConstants.APPLICATION, source.get(DispatcherConstants.APPLICATION))
                .with(ForwardContext.DEPTH, depth)
                .getContextMap();
        context.put(DispatcherConstants.ATTRIBUTES, new AttributeMap(context));
        if (!handoff.isEmpty()) {
            context.put(ForwardContext.HANDOFF, handoff);
        }
        return context;
    }

    private void executeWithTargetStackOnRequest(HttpServletRequest request) throws Exception {
        if (request == null) {
            proxy.execute();
            return;
        }
        Object sourceStack = request.getAttribute(ServletActionContext.STRUTS_VALUESTACK_KEY);
        request.setAttribute(ServletActionContext.STRUTS_VALUESTACK_KEY, proxy.getInvocation().getStack());
        try {
            proxy.execute();
        } finally {
            request.setAttribute(ServletActionContext.STRUTS_VALUESTACK_KEY, sourceStack);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        ActionForwardResult that = (ActionForwardResult) o;
        return Objects.equals(actionName, that.actionName)
                && Objects.equals(namespace, that.namespace)
                && Objects.equals(method, that.method)
                && Objects.equals(pass, that.pass);
    }

    @Override
    public int hashCode() {
        return Objects.hash(actionName, namespace, method, pass);
    }
}
