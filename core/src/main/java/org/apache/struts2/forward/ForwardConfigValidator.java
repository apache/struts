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
package org.apache.struts2.forward;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.ObjectFactory;
import org.apache.struts2.config.Configuration;
import org.apache.struts2.config.ConfigurationException;
import org.apache.struts2.config.RuntimeConfiguration;
import org.apache.struts2.config.entities.ActionConfig;
import org.apache.struts2.config.entities.PackageConfig;
import org.apache.struts2.config.entities.ResultConfig;
import org.apache.struts2.interceptor.ForwardParametersInterceptor;
import org.apache.struts2.result.ActionForwardResult;
import org.apache.struts2.util.ProxyService;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Checks the {@code forward} results of a runtime configuration at startup: dynamic targets and invalid {@code pass}
 * names always fail, while missing or un-opted targets, a {@code pass} to a target without the {@code forwardParams}
 * interceptor and forward cycles are returned as problems for the caller to report.
 *
 * @since 7.6.0
 */
public class ForwardConfigValidator {

    private static final Logger LOG = LogManager.getLogger(ForwardConfigValidator.class);

    private static final String PARAM_NAMESPACE = "namespace";
    private static final String PARAM_METHOD = "method";
    private static final String PARAM_PASS = "pass";

    private final ObjectFactory objectFactory;
    private final ProxyService proxyService;
    private final Configuration configuration;

    /**
     * @param objectFactory loads target classes to check for {@link ForwardTarget}
     * @param proxyService  resolves the user-defined class behind a proxy class
     * @param configuration resolves the namespace of the package a target belongs to
     */
    public ForwardConfigValidator(ObjectFactory objectFactory, ProxyService proxyService, Configuration configuration) {
        this.objectFactory = objectFactory;
        this.proxyService = proxyService;
        this.configuration = configuration;
    }

    /**
     * @return the problems found other than a dynamic target, in configuration order
     * @throws ConfigurationException on a dynamic target or an invalid {@code pass} name
     */
    public List<String> validate(RuntimeConfiguration runtimeConfiguration) throws ConfigurationException {
        List<String> problems = new ArrayList<>();
        Map<String, Set<String>> edges = new TreeMap<>();
        runtimeConfiguration.getActionConfigs().forEach((namespace, actions) ->
                actions.values().forEach(source -> validateResults(runtimeConfiguration, namespace, source, edges, problems)));
        findCycles(edges).forEach(cycle -> problems.add("Forward results form a cycle: " + cycle));
        return problems;
    }

    private void validateResults(RuntimeConfiguration runtimeConfiguration, String namespace, ActionConfig source,
                                 Map<String, Set<String>> edges, List<String> problems) {
        String sourceNode = node(namespace, source.getName());
        source.getResults().values().stream()
                .filter(result -> ActionForwardResult.class.getName().equals(result.getClassName()))
                .forEach(result -> validateForwardResult(runtimeConfiguration, namespace, sourceNode, result, edges, problems));
    }

    private void validateForwardResult(RuntimeConfiguration runtimeConfiguration, String namespace, String sourceNode,
                                       ResultConfig result, Map<String, Set<String>> edges, List<String> problems) {
        Map<String, String> params = result.getParams();
        String actionName = params.get(ActionForwardResult.DEFAULT_PARAM);
        String targetNamespace = params.getOrDefault(PARAM_NAMESPACE, namespace);
        String location = "Forward result [" + result.getName() + "] of action [" + sourceNode + "]";
        List<String> passNames = requireStaticParams(params, location, result);

        ActionConfig target = actionName == null ? null : runtimeConfiguration.getMatchedActionConfig(targetNamespace, actionName);
        if (target == null) {
            problems.add(location + " targets [" + node(targetNamespace, actionName) + "], which does not exist");
            return;
        }
        String targetNode = node(packageNamespace(target, targetNamespace), target.getName());
        edges.computeIfAbsent(sourceNode, key -> new TreeSet<>()).add(targetNode);

        if (!ForwardTargets.isForwardTarget(target, loadClass(target.getClassName()))) {
            problems.add(location + " targets [" + targetNode
                    + "], which is not a forward target, mark it with @ForwardTarget or forward-target=\"true\"");
        }
        if (!passNames.isEmpty() && target.getInterceptors().stream()
                .noneMatch(mapping -> mapping.getInterceptor() instanceof ForwardParametersInterceptor)) {
            problems.add(location + " passes [" + String.join(", ", passNames) + "] to [" + targetNode
                    + "], whose interceptors do not include forwardParams");
        }
    }

    private static List<String> requireStaticParams(Map<String, String> params, String location, ResultConfig result) {
        String pass = params.get(PARAM_PASS);
        try {
            ForwardTargets.requireStatic(ActionForwardResult.DEFAULT_PARAM, params.get(ActionForwardResult.DEFAULT_PARAM));
            ForwardTargets.requireStatic(PARAM_NAMESPACE, params.get(PARAM_NAMESPACE));
            ForwardTargets.requireStatic(PARAM_METHOD, params.get(PARAM_METHOD));
            return pass == null ? List.of() : ForwardTargets.parsePass(pass);
        } catch (ConfigurationException e) {
            throw new ConfigurationException(location + ": " + e.getMessage(), e, result);
        }
    }

    private String packageNamespace(ActionConfig target, String fallback) {
        PackageConfig packageConfig = configuration.getPackageConfig(target.getPackageName());
        return packageConfig == null ? fallback : packageConfig.getNamespace();
    }

    private Class<?> loadClass(String className) {
        if (className == null || className.isEmpty() || className.contains("{")) {
            return null;
        }
        try {
            return proxyService.ultimateTargetClassOf(objectFactory.getClassInstance(className));
        } catch (ClassNotFoundException | LinkageError | RuntimeException e) {
            LOG.debug("Cannot load class [{}] of a forward target, relying on its configuration", className, e);
            return null;
        }
    }

    private static Set<String> findCycles(Map<String, Set<String>> edges) {
        Set<String> cycles = new LinkedHashSet<>();
        Set<String> visited = new HashSet<>();
        for (String node : edges.keySet()) {
            findCycles(node, edges, visited, new ArrayList<>(), cycles);
        }
        return cycles;
    }

    private static void findCycles(String node, Map<String, Set<String>> edges, Set<String> visited, List<String> path,
                            Set<String> cycles) {
        int onPath = path.indexOf(node);
        if (onPath >= 0) {
            cycles.add(describeCycle(path.subList(onPath, path.size())));
            return;
        }
        if (!visited.add(node)) {
            return;
        }
        path.add(node);
        for (String next : edges.getOrDefault(node, Set.of())) {
            findCycles(next, edges, visited, path, cycles);
        }
        path.remove(path.size() - 1);
    }

    private static String describeCycle(List<String> cycle) {
        int start = cycle.indexOf(cycle.stream().min(String::compareTo).orElseThrow());
        List<String> rotated = new ArrayList<>(cycle.subList(start, cycle.size()));
        rotated.addAll(cycle.subList(0, start));
        rotated.add(rotated.get(0));
        return String.join(" -> ", rotated);
    }

    private static String node(String namespace, String name) {
        return namespace + "/" + name;
    }
}
