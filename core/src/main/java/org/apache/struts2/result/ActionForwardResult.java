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
import org.apache.struts2.dispatcher.AttributeMap;
import org.apache.struts2.dispatcher.DispatcherConstants;
import org.apache.struts2.forward.ForwardContext;
import org.apache.struts2.forward.ForwardTargets;
import org.apache.struts2.inject.Inject;
import org.apache.struts2.util.ProxyService;
import org.apache.struts2.util.ValueStackFactory;

import java.util.Map;
import java.util.Objects;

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

    private String actionName;
    private String namespace;
    private String method;
    private String pass;
    private int maxDepth;

    private ActionProxyFactory actionProxyFactory;
    private ValueStackFactory valueStackFactory;
    private ProxyService proxyService;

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
     * @param pass the values handed off to the target
     * @since 7.6.0
     */
    public void setPass(String pass) {
        this.pass = pass;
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
        ActionInvocation sourceInvocation = sourceContext.getActionInvocation();
        try {
            ActionProxy targetProxy = actionProxyFactory.createActionProxy(
                    targetNamespace, actionName, method, createTargetContext(sourceContext, depth), true, true);
            Class<?> targetClass = proxyService.ultimateTargetClass(targetProxy.getAction());
            if (!ForwardTargets.isForwardTarget(targetProxy.getConfig(), targetClass)) {
                throw new StrutsException("Action [" + targetNamespace + "/" + actionName
                        + "] is not a forward target, mark it with @ForwardTarget or forward-target=\"true\"");
            }
            proxy = targetProxy;
            executeWithTargetStackOnRequest(sourceContext.getServletRequest());
        } finally {
            sourceContext.withActionInvocation(sourceInvocation);
        }
    }

    private Map<String, Object> createTargetContext(ActionContext source, int depth) {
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
                && Objects.equals(method, that.method);
    }

    @Override
    public int hashCode() {
        return Objects.hash(actionName, namespace, method);
    }
}
