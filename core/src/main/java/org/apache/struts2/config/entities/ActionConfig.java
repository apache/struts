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
package org.apache.struts2.config.entities;

import org.apache.struts2.interceptor.httpmethod.HttpMethod;
import org.apache.struts2.util.location.Located;
import org.apache.struts2.util.location.Location;
import org.apache.commons.lang3.StringUtils;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;


/**
 * Contains everything needed to configure and execute an action:
 * <ul>
 * <li>methodName - the method name to execute on the action. If this is null, the Action will be cast to the Action
 * Interface and the execute() method called</li>
 * <li>clazz - the class name for the action</li>
 * <li>params - the params to be set for this action just before execution</li>
 * <li>results - the result map {String -&gt; View class}</li>
 * <li>resultParameters - params for results {String -&gt; Map}</li>
 * <li>typeConverter - the Ognl TypeConverter to use when getting/setting properties</li>
 * </ul>
 *
 * @author Mike
 * @author Rainer Hermanns
 * @version $Revision$
 */
public class ActionConfig extends Located implements Serializable {

    public static final String DEFAULT_METHOD = "execute";
    public static final String WILDCARD = "*";
    public static final String DEFAULT_METHOD_REGEX = "([A-Za-z0-9_$]*)";

    protected List<InterceptorMapping> interceptors; // a list of interceptorMapping Objects eg. List<InterceptorMapping>
    protected Map<String,String> params;
    protected Map<String, ResultConfig> results;
    protected List<ExceptionMappingConfig> exceptionMappings;
    protected String className;
    protected String methodName;
    protected String packageName;
    protected String name;
    protected boolean strictMethodInvocation = true;
    protected AllowedMethods allowedMethods;
    private Set<HttpMethod> httpMethods;
    private List<String> extensions = List.of();
    private boolean forwardTarget;

    protected ActionConfig(String packageName, String name, String className) {
        this.packageName = packageName;
        this.name = name;
        this.className = className;
        params = new LinkedHashMap<>();
        results = new LinkedHashMap<>();
        interceptors = new ArrayList<>();
        exceptionMappings = new ArrayList<>();
        httpMethods = EnumSet.noneOf(HttpMethod.class);
    }

    /**
     * Clones an ActionConfig, copying data into new maps and lists
     * @param orig The ActionConfig to clone
     * @since 2.1
     */
    protected ActionConfig(ActionConfig orig) {
        this.name = orig.name;
        this.className = orig.className;
        this.methodName = orig.methodName;
        this.packageName = orig.packageName;
        this.params = new LinkedHashMap<>(orig.params);
        this.interceptors = new ArrayList<>(orig.interceptors);
        this.results = new LinkedHashMap<>(orig.results);
        this.exceptionMappings = new ArrayList<>(orig.exceptionMappings);
        this.allowedMethods = orig.allowedMethods;
        this.httpMethods = EnumSet.noneOf(HttpMethod.class);
        this.httpMethods.addAll(orig.httpMethods);
        this.extensions = orig.extensions;
        this.forwardTarget = orig.forwardTarget;
        this.location = orig.location;
        this.strictMethodInvocation = orig.strictMethodInvocation;
    }

    public String getName() {
        return name;
    }

    public String getClassName() {
        return className;
    }

    public List<ExceptionMappingConfig> getExceptionMappings() {
        return exceptionMappings;
    }

    public List<InterceptorMapping> getInterceptors() {
        return interceptors;
    }

    public Set<String> getAllowedMethods() {
        return allowedMethods.list();
    }

    /**
     * @return HTTP methods this action accepts, empty when it accepts any
     * @since 7.5.0
     */
    public Set<HttpMethod> getHttpMethods() {
        return httpMethods;
    }

    /**
     * @return action extensions in declared order, empty when neither the action nor its package declares any
     * @since 7.5.0
     */
    public List<String> getExtensions() {
        return extensions;
    }

    /**
     * @return true when the action opted in as a target of the {@code forward} result
     * @since 7.6.0
     */
    public boolean isForwardTarget() {
        return forwardTarget;
    }

    /**
     * Returns name of the action method
     *
     * @return name of the method to execute
     */
    public String getMethodName() {
        return methodName;
    }

    /**
     * @return Returns the packageName.
     */
    public String getPackageName() {
        return packageName;
    }

    public Map<String, String> getParams() {
        return params;
    }

    public Map<String, ResultConfig> getResults() {
        return results;
    }

    public boolean isAllowedMethod(String method) {
        return method.equals(methodName != null ? methodName : DEFAULT_METHOD) || allowedMethods.isAllowed(method);
    }

    public boolean isStrictMethodInvocation() {
        return strictMethodInvocation;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }

        if (!(o instanceof ActionConfig actionConfig)) {
            return false;
        }

        if (!Objects.equals(className, actionConfig.className)) {
            return false;
        }

        if (!Objects.equals(name, actionConfig.name)) {
            return false;
        }

        if (!Objects.equals(interceptors, actionConfig.interceptors)) {
            return false;
        }

        if (!Objects.equals(methodName, actionConfig.methodName)) {
            return false;
        }

        if (!Objects.equals(params, actionConfig.params)) {
            return false;
        }

        if (!Objects.equals(results, actionConfig.results)) {
            return false;
        }

        if (!Objects.equals(allowedMethods, actionConfig.allowedMethods)) {
            return false;
        }

        if (!Objects.equals(httpMethods, actionConfig.httpMethods)) {
            return false;
        }

        if (forwardTarget != actionConfig.forwardTarget) {
            return false;
        }

        return extensions.equals(actionConfig.extensions);
    }

    @Override
    public int hashCode() {
        int result;
        result = (interceptors != null ? interceptors.hashCode() : 0);
        result = 31 * result + (params != null ? params.hashCode() : 0);
        result = 31 * result + (results != null ? results.hashCode() : 0);
        result = 31 * result + (exceptionMappings != null ? exceptionMappings.hashCode() : 0);
        result = 31 * result + (className != null ? className.hashCode() : 0);
        result = 31 * result + (methodName != null ? methodName.hashCode() : 0);
        result = 31 * result + (packageName != null ? packageName.hashCode() : 0);
        result = 31 * result + (name != null ? name.hashCode() : 0);
        result = 31 * result + (allowedMethods != null ? allowedMethods.hashCode() : 0);
        result = 31 * result + (httpMethods != null ? httpMethods.hashCode() : 0);
        result = 31 * result + extensions.hashCode();
        result = 31 * result + (forwardTarget ? 1 : 0);
        return result;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("{ActionConfig ");
        sb.append(name).append(" (");
        sb.append(className);
        if (methodName != null) {
            sb.append(".").append(methodName).append("()");
        }
        sb.append(")");
        sb.append(" - ").append(location);
        sb.append(" - ").append(allowedMethods);
        if (!httpMethods.isEmpty()) {
            sb.append(" - ").append(httpMethods);
        }
        if (!extensions.isEmpty()) {
            sb.append(" - extensions ").append(extensions);
        }
        if (forwardTarget) {
            sb.append(" - forward target");
        }
        sb.append("}");
        return sb.toString();
    }

    /**
     * The builder for this object.  An instance of this object is the only way to construct a new instance.  The
     * purpose is to enforce the immutability of the object.  The methods are structured in a way to support chaining.
     * After setting any values you need, call the {@link #build()} method to create the object.
     */
    public static class Builder implements InterceptorListHolder{

        protected ActionConfig target;
        protected Set<String> allowedMethods;
        private String methodRegex;

        public Builder(ActionConfig toClone) {
            target = new ActionConfig(toClone);
            allowedMethods = toClone.getAllowedMethods();
        }

        public Builder(String packageName, String name, String className) {
            target = new ActionConfig(packageName, name, className);
            allowedMethods = new HashSet<>();
        }

        public Builder packageName(String name) {
            target.packageName = name;
            return this;
        }

        public Builder name(String name) {
            target.name = name;
            return this;
        }

        public Builder className(String name) {
            target.className = name;
            return this;
        }

        public Builder defaultClassName(String name) {
            if (StringUtils.isEmpty(target.className)) {
                target.className = name;
            }
            return this;
        }

        public Builder methodName(String method) {
            target.methodName = method;
            addAllowedMethod(method);
            return this;
        }

        public Builder addExceptionMapping(ExceptionMappingConfig exceptionMapping) {
            target.exceptionMappings.add(exceptionMapping);
            return this;
        }

        public Builder addExceptionMappings(Collection<? extends ExceptionMappingConfig> mappings) {
            target.exceptionMappings.addAll(mappings);
            return this;
        }

        public Builder exceptionMappings(Collection<? extends ExceptionMappingConfig> mappings) {
            target.exceptionMappings.clear();
            target.exceptionMappings.addAll(mappings);
            return this;
        }

        @Override
        public Builder addInterceptor(InterceptorMapping interceptor) {
            target.interceptors.add(interceptor);
            return this;
        }

        @Override
        public Builder addInterceptors(List<InterceptorMapping> interceptors) {
            target.interceptors.addAll(interceptors);
            return this;
        }

        public Builder interceptors(List<InterceptorMapping> interceptors) {
            target.interceptors.clear();
            target.interceptors.addAll(interceptors);
            return this;
        }

        public Builder addParam(String name, String value) {
            target.params.put(name, value);
            return this;
        }

        public Builder addParams(Map<String,String> params) {
            target.params.putAll(params);
            return this;
        }

        public Builder addResultConfig(ResultConfig resultConfig) {
            target.results.put(resultConfig.getName(), resultConfig);
            return this;
        }

        public Builder addResultConfigs(Collection<ResultConfig> configs) {
            for (ResultConfig rc : configs) {
                target.results.put(rc.getName(), rc);
            }
            return this;
        }

        public Builder addResultConfigs(Map<String,ResultConfig> configs) {
            target.results.putAll(configs);
            return this;
        }

        public Builder addAllowedMethod(String methodName) {
            if (methodName != null) {
                allowedMethods.add(methodName);
            }
            return this;
        }

        public Builder addAllowedMethod(Collection<String> methods) {
            allowedMethods.addAll(methods);
            return this;
        }

        /**
         * @since 7.5.0
         */
        public Builder addHttpMethods(Collection<HttpMethod> methods) {
            target.httpMethods.addAll(methods);
            return this;
        }

        /**
         * @since 7.5.0
         */
        public Builder extensions(List<String> extensions) {
            target.extensions = extensions != null ? List.copyOf(extensions) : List.of();
            return this;
        }

        /**
         * Marks the action as a target of the {@code forward} result.
         *
         * @since 7.6.0
         */
        public Builder forwardTarget() {
            target.forwardTarget = true;
            return this;
        }

        public Builder location(Location loc) {
            target.location = loc;
            return this;
        }

        public Builder setStrictMethodInvocation(boolean strictMethodInvocation) {
            target.strictMethodInvocation = strictMethodInvocation;
            return this;
        }

        public Builder setDefaultMethodRegex(String methodRegex) {
            this.methodRegex = methodRegex;
            return this;
        }

        public ActionConfig build() {
            target.params = Collections.unmodifiableMap(target.params);
            target.results = Collections.unmodifiableMap(target.results);
            target.interceptors = Collections.unmodifiableList(target.interceptors);
            target.exceptionMappings = Collections.unmodifiableList(target.exceptionMappings);
            target.httpMethods = Collections.unmodifiableSet(target.httpMethods);
            target.allowedMethods = AllowedMethods.build(target.strictMethodInvocation, allowedMethods, methodRegex != null ? methodRegex : DEFAULT_METHOD_REGEX);

            ActionConfig result = target;
            target = new ActionConfig(target);
            return result;
        }

    }
}
