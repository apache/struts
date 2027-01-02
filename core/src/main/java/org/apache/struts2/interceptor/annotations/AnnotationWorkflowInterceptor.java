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
package org.apache.struts2.interceptor.annotations;

import org.apache.commons.lang3.reflect.MethodUtils;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.inject.Inject;
import org.apache.struts2.StrutsException;
import org.apache.struts2.interceptor.AbstractInterceptor;
import org.apache.struts2.interceptor.PreResultListener;
import org.apache.struts2.util.ProxyService;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * <!-- START SNIPPET: javadoc -->
 * <p>Invokes any annotated methods on the action. Specifically, it supports the following
 * annotations:</p>
 * <ul>
 * <li> &#64;{@link Before} - will be invoked before the action method. If the returned value is not null, it is
 * returned as the action result code</li>
 * <li> &#64;{@link BeforeResult} - will be invoked after the action method but before the result execution</li>
 * <li> &#64;{@link After} - will be invoked after the action method and result execution</li>
 * </ul>
 *
 * <p>There can be multiple methods marked with the same annotations, but the order of their execution
 * is not guaranteed. However, the annotated methods on the superclass chain are guaranteed to be invoked before the
 * annotated method in the current class in the case of a {@link Before} annotations and after, if the annotations is
 * {@link After}.</p>
 * <!-- END SNIPPET: javadoc -->
 *
 * <pre>
 * <!-- START SNIPPET: javacode -->
 *  public class BaseAnnotatedAction {
 *  	protected String log = "";
 *
 *  	&#64;Before
 *  	public String baseBefore() {
 *  		log = log + "baseBefore-";
 *  		return null;
 *  	}
 *  }
 *
 *  public class AnnotatedAction extends BaseAnnotatedAction {
 *  	&#64;Before
 *  	public String before() {
 *  		log = log + "before";
 *  		return null;
 *  	}
 *
 *  	public String execute() {
 *  		log = log + "-execute";
 *  		return Action.SUCCESS;
 *  	}
 *
 *  	&#64;BeforeResult
 *  	public void beforeResult() throws Exception {
 *  		log = log +"-beforeResult";
 *  	}
 *
 *  	&#64;After
 *  	public void after() {
 *  		log = log + "-after";
 *  	}
 *  }
 * <!-- END SNIPPET: javacode -->
 *  </pre>
 *
 * <!-- START SNIPPET: example -->
 * <p>With the interceptor applied and the action executed on <code>AnnotatedAction</code> the log
 * instance variable will contain <code>baseBefore-before-execute-beforeResult-after</code>.</p>
 * <!-- END SNIPPET: example -->
 *
 * <p>Configure a stack in xwork.xml that replaces the PrepareInterceptor with the AnnotationWorkflowInterceptor:</p>
 * <pre>
 * <!-- START SNIPPET: stack -->
 * &lt;interceptor-stack name="annotatedStack"&gt;
 * 	&lt;interceptor-ref name="staticParams"/&gt;
 * 	&lt;interceptor-ref name="params"/&gt;
 * 	&lt;interceptor-ref name="conversionError"/&gt;
 * 	&lt;interceptor-ref name="annotationWorkflow"/&gt;
 * &lt;/interceptor-stack&gt;
 *  <!-- END SNIPPET: stack -->
 * </pre>
 *
 * @author Zsolt Szasz, zsolt at lorecraft dot com
 * @author Rainer Hermanns
 * @author Dan Oxlade, dan d0t oxlade at gmail d0t c0m
 */
public class AnnotationWorkflowInterceptor extends AbstractInterceptor implements PreResultListener {

    private ProxyService proxyService;

    /**
     * @since 7.6.0
     */
    @Inject
    public void setProxyService(ProxyService proxyService) {
        this.proxyService = proxyService;
    }

    /**
     * Discovers annotated methods on the action and calls them according to the workflow
     *
     * @see org.apache.struts2.interceptor.Interceptor#intercept(ActionInvocation)
     */
    public String intercept(ActionInvocation invocation) throws Exception {
        final Object action = invocation.getAction();
        final Class<?> actionClass = proxyService.ultimateTargetClass(action);
        invocation.addPreResultListener(this);
        List<Method> methods = new ArrayList<>(MethodUtils.getMethodsListWithAnnotation(actionClass, Before.class,
                true, true));
        if (!methods.isEmpty()) {
            // methods are only sorted by priority
            methods.sort((method1, method2) -> comparePriorities(
                    MethodUtils.getAnnotation(method1, Before.class, true, true).priority(),
                    MethodUtils.getAnnotation(method2, Before.class, true, true).priority()));
            for (Method m : methods) {
                final String resultCode = (String) MethodUtils.invokeMethod(action, true, m.getName());
                if (resultCode != null) {
                    // shortcircuit execution
                    return resultCode;
                }
            }
        }

        String invocationResult = invocation.invoke();

        // invoke any @After methods
        methods = new ArrayList<>(MethodUtils.getMethodsListWithAnnotation(actionClass, After.class, true, true));

        if (!methods.isEmpty()) {
            // methods are only sorted by priority
            methods.sort((method1, method2) -> comparePriorities(
                    MethodUtils.getAnnotation(method1, After.class, true, true).priority(),
                    MethodUtils.getAnnotation(method2, After.class, true, true).priority()));
            for (Method m : methods) {
                MethodUtils.invokeMethod(action, true, m.getName());
            }
        }

        return invocationResult;
    }

    protected static int comparePriorities(int val1, int val2) {
        return Integer.compare(val2, val1);
    }

    /**
     * Invokes any &#64;BeforeResult annotated methods
     *
     * @see org.apache.struts2.interceptor.PreResultListener#beforeResult(ActionInvocation, String)
     */
    public void beforeResult(ActionInvocation invocation, String resultCode) {
        Object action = invocation.getAction();
        List<Method> methods = new ArrayList<>(MethodUtils.getMethodsListWithAnnotation(proxyService.ultimateTargetClass(action),
                BeforeResult.class, true, true));

        if (!methods.isEmpty()) {
            // methods are only sorted by priority
            methods.sort((method1, method2) -> comparePriorities(
                    MethodUtils.getAnnotation(method1, BeforeResult.class, true, true).priority(),
                    MethodUtils.getAnnotation(method2, BeforeResult.class, true, true).priority()));
            for (Method m : methods) {
                try {
                    MethodUtils.invokeMethod(action, true, m.getName());
                } catch (Exception e) {
                    throw new StrutsException(e);
                }
            }
        }
    }

}
