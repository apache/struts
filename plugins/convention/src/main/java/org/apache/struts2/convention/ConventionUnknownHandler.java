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
package org.apache.struts2.convention;

import jakarta.servlet.ServletContext;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.action.Action;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionSupport;
import org.apache.struts2.ObjectFactory;
import org.apache.struts2.StrutsException;
import org.apache.struts2.UnknownHandler;
import org.apache.struts2.config.Configuration;
import org.apache.struts2.config.ConfigurationException;
import org.apache.struts2.config.entities.ActionConfig;
import org.apache.struts2.config.entities.InterceptorMapping;
import org.apache.struts2.config.entities.PackageConfig;
import org.apache.struts2.config.entities.ResultConfig;
import org.apache.struts2.config.entities.ResultTypeConfig;
import org.apache.struts2.config.providers.InterceptorBuilder;
import org.apache.struts2.dispatcher.StaticContentLoader;
import org.apache.struts2.forward.ForwardTargets;
import org.apache.struts2.inject.Container;
import org.apache.struts2.inject.Inject;
import org.apache.struts2.result.Result;
import org.apache.struts2.util.ClassLoaderUtil;
import org.apache.struts2.util.ProxyService;
import org.apache.struts2.util.TextParseUtil;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * <p>
 * This class is the default unknown handler for all of the Convention
 * plugin integration with XWork. This handles instances when a URL doesn't
 * have an action associated with it but does a viable result and also the
 * instance where an action returns a result code that isn't already
 * configured but there is a viable result for the code.
 * </p>
 *
 * <p>
 * This class also handles all of the index actions using redirects
 * and actions in nested packages. For example, if there is an action
 * <strong>/foo/index</strong> and the URL <strong>/foo</strong> is used,
 * this will render the index action in the /foo namespace.
 * </p>
 */
public class ConventionUnknownHandler implements UnknownHandler {

    private static final Logger LOG = LogManager.getLogger(ConventionUnknownHandler.class);

    protected Configuration configuration;
    protected ObjectFactory objectFactory;
    private final ProxyService proxyService;
    protected ServletContext servletContext;
    protected ResultMapBuilder resultMapBuilder;
    protected String defaultParentPackageName;
    protected PackageConfig parentPackage;

    private boolean redirectToSlash;
    private ConventionsService conventionsService;
    private String nameSeparator;

    protected Set<String> allowedMethods;

    /**
     * Constructs the unknown handler.
     *
     * @param configuration            The XWork configuration.
     * @param objectFactory            The XWork object factory used to create result instances.
     * @param servletContext           The servlet context used to help build the action configurations.
     * @param container                The Xwork container
     * @param defaultParentPackageName The default XWork package that the unknown handler will use as
     *                                 the parent package for new actions and results.
     * @param redirectToSlash          A boolean parameter that controls whether or not this will handle
     *                                 unknown actions in the same manner as Apache, Tomcat and other web servers. This
     *                                 handling will send back a redirect for URLs such as /foo to /foo/ if there doesn't
     *                                 exist an action that responds to /foo.
     * @param nameSeparator            The character used as word separator in the action names. "-" by default
     */
    @Inject
    public ConventionUnknownHandler(Configuration configuration, ObjectFactory objectFactory,
                                    ServletContext servletContext, Container container,
                                    @Inject(ConventionConstants.CONVENTION_DEFAULT_PARENT_PACKAGE) String defaultParentPackageName,
                                    @Inject(ConventionConstants.CONVENTION_REDIRECT_TO_SLASH) String redirectToSlash,
                                    @Inject(ConventionConstants.CONVENTION_ACTION_NAME_SEPARATOR) String nameSeparator) {
        this.configuration = configuration;
        this.objectFactory = objectFactory;
        this.proxyService = container.getInstance(ProxyService.class);
        this.servletContext = servletContext;
        this.resultMapBuilder = container.getInstance(ResultMapBuilder.class, container.getInstance(String.class, ConventionConstants.CONVENTION_RESULT_MAP_BUILDER));
        this.conventionsService = container.getInstance(ConventionsService.class, container.getInstance(String.class, ConventionConstants.CONVENTION_CONVENTIONS_SERVICE));
        this.defaultParentPackageName = defaultParentPackageName;
        this.nameSeparator = nameSeparator;

        this.parentPackage = configuration.getPackageConfig(defaultParentPackageName);
        if (parentPackage == null) {
            throw new ConfigurationException("Unknown default parent package [" + defaultParentPackageName + "]");
        }

        this.redirectToSlash = Boolean.parseBoolean(redirectToSlash);

        allowedMethods = TextParseUtil.commaDelimitedStringToSet("execute,input,back,cancel,browse,index");
    }

    public ActionConfig handleUnknownAction(String namespace, String actionName)
            throws StrutsException {
        // Strip the namespace if it is just a slash
        if (namespace == null || "/".equals(namespace)) {
            namespace = "";
        }

        Map<String, ResultTypeConfig> resultsByExtension = conventionsService.getResultTypesByExtension(parentPackage);
        // The only trusted (non request-derived) component of pathPrefix: the configured result
        // location, without the request-derived namespace appended. Used to contain the resource
        // lookups below to the intended result root - see #canonicalize(String, String). Resolved
        // once and reused for both the prefix and the containment check below.
        String requiredRoot = conventionsService.determineResultPath((ActionConfig) null, parentPackage);
        String pathPrefix = determinePath(requiredRoot, namespace);
        ActionConfig actionConfig = null;

        // Try /idx/action.jsp if actionName is not empty, otherwise it will just be /.jsp
        if (!actionName.equals("")) {
            Resource resource = findResource(resultsByExtension, requiredRoot, pathPrefix, actionName);
            if (resource != null) {
                actionConfig = buildActionConfig(resource.path, resultsByExtension.get(resource.ext));
            }
        }

        if (actionConfig == null) {
            Resource resource = findResource(resultsByExtension, requiredRoot, pathPrefix, actionName, "/index");

            // If the URL is /foo and there is an action we can redirect to, send the redirect to /foo/.
            // However, if that action is not in the same namespace, it is the default, so I'm not going
            // to return that.
            if (!actionName.equals("") && redirectToSlash) {
                ResultTypeConfig redirectResultTypeConfig = parentPackage.getAllResultTypeConfigs().get("redirect");
                String redirectNamespace = namespace + "/" + actionName;
                 LOG.trace("Checking if there is an action named index in the namespace {}", redirectNamespace);

                actionConfig = configuration.getRuntimeConfiguration().getActionConfig(redirectNamespace, "index");
                if (actionConfig != null) {
                    LOG.trace("Found action config");

                    PackageConfig packageConfig = configuration.getPackageConfig(actionConfig.getPackageName());
                    if (redirectNamespace.equals(packageConfig.getNamespace())) {
                        LOG.trace("Action is not a default - redirecting");
                        return buildActionConfig(redirectNamespace + "/", redirectResultTypeConfig);
                    }

                    LOG.trace("Action was a default - NOT redirecting");
                }

                if (resource != null) {
                    return buildActionConfig(redirectNamespace + "/", redirectResultTypeConfig);
                }
            }

            if (resource != null) {
                // Otherwise, if the URL is /foo or /foo/ look for index pages in /foo/
                actionConfig = buildActionConfig(resource.path, resultsByExtension.get(resource.ext));
            }

            // try to find index action in current namespace or in default one
            if (actionConfig == null) {
                LOG.trace("Looking for action named [index] in namespace [{}] or in default namespace", namespace);
                actionConfig = configuration.getRuntimeConfiguration().getActionConfig(namespace, "index");
            }
        }

        return actionConfig;
    }

    /**
     * Finds a resource using the given path parts and all of the extensions in the map.
     *
     * @param resultsByExtension Map of extension to result type config objects.
     * @param requiredRoot       The trusted, non request-derived result root that the resolved
     *                           path must stay under - see {@link #canonicalize(String, String)}.
     * @param parts              The parts of the resource (request-derived, not trusted).
     * @return The resource path or null.
     */
    protected Resource findResource(Map<String, ResultTypeConfig> resultsByExtension, String requiredRoot, String... parts) {
        for (String ext : resultsByExtension.keySet()) {
            String canonicalPath = canonicalize(string(parts) + "." + ext, requiredRoot);
            if (canonicalPath == null) {
                LOG.debug("Skipping resource lookup: path escapes the configured result root [{}]", requiredRoot);
                continue;
            }
            LOG.trace("Checking for {}", canonicalPath);

            try {
                if (servletContext.getResource(canonicalPath) != null) {
                    return new Resource(canonicalPath, ext);
                }
            } catch (MalformedURLException e) {
                LOG.error("Unable to parse path to the web application resource {} skipping...", canonicalPath);
            }
        }

        return null;
    }

    /**
     * Normalises a path the same way {@link #canonicalize(String)} always has (collapsing
     * repeated slashes), but, unlike that method, resolves {@code .}/{@code ..} segments out of
     * it - see {@link StaticContentLoader.Validator#canonicalisePath(String)} - and rejects the
     * path outright if the resolved result does not stay under {@code requiredRoot}.
     *
     * <p>{@code requiredRoot} must be the trusted, config-driven result location alone (e.g. the
     * value of {@code struts.convention.result.path} or a {@code @ResultPath} override) -
     * <b>without</b> the request-derived namespace/action name appended, otherwise an attacker who
     * controls enough {@code ..} segments to consume the namespace portion could also consume part
     * of the supposedly-trusted root and still pass the containment check below.</p>
     *
     * @param path         the full candidate resource path (trusted root + request-derived parts)
     * @param requiredRoot the trusted result root the resolved path must stay under
     * @return the canonicalised, contained path, or {@code null} if {@code path} is null or would
     *         resolve outside of {@code requiredRoot}
     */
    protected String canonicalize(final String path, final String requiredRoot) {
        if (path == null) {
            return null;
        }

        Optional<String> canonical = StaticContentLoader.Validator.canonicalisePath(path);
        if (canonical.isEmpty()) {
            LOG.debug("Rejecting convention result path, escapes above the webapp root: {}", path);
            return null;
        }

        String resolved = "/" + canonical.get();
        String root = requiredRoot.startsWith("/") ? requiredRoot : "/" + requiredRoot;
        String rootWithSlash = root.endsWith("/") ? root : root + "/";
        boolean contained = resolved.equals(root) || resolved.startsWith(rootWithSlash);
        if (!contained) {
            LOG.debug("Rejecting convention result path, escapes configured result root [{}]: {}", requiredRoot, path);
            return null;
        }

        return resolved;
    }

    /**
     * @deprecated kept only for source/binary compatibility with code built against earlier
     * versions of this (protected, overridable) method; collapses repeated slashes but, unlike
     * {@link #canonicalize(String, String)}, does not resolve or reject {@code .}/{@code ..}
     * segments. Not used by this class any more - every internal caller now supplies the
     * request-derived path's trusted root and goes through {@link #canonicalize(String, String)}.
     */
    @Deprecated
    protected String canonicalize(final String path) {
        if (path == null) {
            return null;
        }

        return path.replaceAll("/+", "/");
    }

    protected ActionConfig buildActionConfig(String path, ResultTypeConfig resultTypeConfig) {
        Map<String, ResultConfig> results = new HashMap<>();
        HashMap<String, String> params = new HashMap<>();
        if (resultTypeConfig.getParams() != null) {
            params.putAll(resultTypeConfig.getParams());
        }
        params.put(resultTypeConfig.getDefaultResultParam(), path);

        PackageConfig pkg = configuration.getPackageConfig(defaultParentPackageName);
        List<InterceptorMapping> interceptors = InterceptorBuilder.constructInterceptorReference(pkg, pkg.getFullDefaultInterceptorRef(), Collections.emptyMap(), null, objectFactory);
        ResultConfig config = new ResultConfig.Builder(Action.SUCCESS, resultTypeConfig.getClassName()).
                addParams(params).build();
        results.put(Action.SUCCESS, config);

        return new ActionConfig.Builder(defaultParentPackageName, "execute", ActionSupport.class.getName()).
                addInterceptors(interceptors).
                addResultConfigs(results).
                addAllowedMethod(pkg.getGlobalAllowedMethods()).
                build();
    }

    private Result scanResultsByExtension(String ns, String actionName, String pathPrefix, String requiredRoot,
                                          String resultCode, ActionContext actionContext) {
        Map<String, ResultTypeConfig> resultsByExtension = conventionsService.getResultTypesByExtension(parentPackage);
        Result result = null;
        for (String ext : resultsByExtension.keySet()) {
            if (LOG.isTraceEnabled()) {
                String fqan = ns + "/" + actionName;
                LOG.trace("Trying to locate the correct result for the FQ action [{}]"
                        + " with an file extension of [{}] in the directory [{}] " + "and a result code of [{}]",
                        fqan, ext, pathPrefix, resultCode);
            }

            String path = string(pathPrefix, actionName, nameSeparator, resultCode, ".", ext);
            result = findResult(path, requiredRoot, resultCode, ext, actionContext, resultsByExtension);
            if (result != null) {
                break;
            }

            path = string(pathPrefix, actionName, ".", ext);
            result = findResult(path, requiredRoot, resultCode, ext, actionContext, resultsByExtension);
            if (result != null) {
                break;
            }

            // Issue #6 - Scan for result-code as page name
            path = string(pathPrefix, resultCode, ".", ext);
            result = findResult(path, requiredRoot, resultCode, ext, actionContext, resultsByExtension);
            if (result != null) {
                break;
            }

        }
        return result;
    }

    public Result handleUnknownResult(ActionContext actionContext, String actionName,
                                      ActionConfig actionConfig, String resultCode) throws StrutsException {

        PackageConfig pkg = configuration.getPackageConfig(actionConfig.getPackageName());
        String ns = pkg.getNamespace();
        // Trusted root alone (no request-derived namespace) - see #canonicalize(String, String).
        // Resolved once and reused for both the prefix and the containment check below.
        String requiredRoot = conventionsService.determineResultPath(actionConfig, pkg);
        String pathPrefix = determinePath(requiredRoot, ns);

        Result result = scanResultsByExtension(ns, actionName, pathPrefix, requiredRoot, resultCode, actionContext);

        if (result == null) {
            // Try /idx/action/index.jsp
            Map<String, ResultTypeConfig> resultsByExtension = conventionsService.getResultTypesByExtension(pkg);
            for (String ext : resultsByExtension.keySet()) {
                if (LOG.isTraceEnabled()) {
                    String fqan = ns + "/" + actionName;
                    LOG.trace("Checking for [{}/index.{}]", fqan, ext);
                }

                String path = string(pathPrefix, actionName, "/index", nameSeparator, resultCode, ".", ext);
                result = findResult(path, requiredRoot, resultCode, ext, actionContext, resultsByExtension);
                if (result != null) {
                    break;
                }

                path = string(pathPrefix, actionName, "/index.", ext);
                result = findResult(path, requiredRoot, resultCode, ext, actionContext, resultsByExtension);
                if (result != null) {
                    break;
                }
            }
        }

        if (result == null && resultCode != null) {
            //try to find an action to chain to. If the source action is "foo" and
            //the result is "bar", we will try to find an action called "foo-bar"
            //in the same package
            String chainedTo = actionName + nameSeparator + resultCode;
            ActionConfig chainedToConfig = pkg.getActionConfigs().get(chainedTo);
            if (chainedToConfig != null) {
                Map<String, ResultTypeConfig> resultTypes = pkg.getAllResultTypeConfigs();
                String transferType = isForwardTarget(chainedToConfig) && resultTypes.containsKey("forward")
                        ? "forward" : "chain";
                LOG.trace("Action [{}] used as {} result for [{}] and result [{}]", chainedTo, transferType, actionName, resultCode);
                result = buildResult(chainedTo, resultCode, resultTypes.get(transferType), actionContext);
            }
        }

        return result;
    }

    private boolean isForwardTarget(ActionConfig actionConfig) {
        try {
            Class<?> actionClass = proxyService.ultimateTargetClassOf(objectFactory.getClassInstance(actionConfig.getClassName()));
            return ForwardTargets.isForwardTarget(actionConfig, actionClass);
        } catch (ClassNotFoundException | LinkageError | RuntimeException e) {
            LOG.debug("Cannot load class [{}] of action [{}], relying on its configuration",
                    actionConfig.getClassName(), actionConfig.getName(), e);
            return actionConfig.isForwardTarget();
        }
    }

    protected Result findResult(String path, String requiredRoot, String resultCode, String ext, ActionContext actionContext,
                                Map<String, ResultTypeConfig> resultsByExtension) {
        String canonicalPath = canonicalize(path, requiredRoot);
        if (canonicalPath == null) {
            LOG.debug("Skipping result lookup: path escapes the configured result root [{}]", requiredRoot);
            return null;
        }

        try {
            LOG.trace("Checking ServletContext for {}", canonicalPath);

            URL resource = servletContext.getResource(canonicalPath);
            if (resource != null && resource.getPath().endsWith(canonicalPath)) {
                LOG.trace("Found resource {}", resource);
                return buildResult(canonicalPath, resultCode, resultsByExtension.get(ext), actionContext);
            }

            LOG.trace("Checking ClassLoader for {}", canonicalPath);

            String classLoaderPath = canonicalPath.startsWith("/") ? canonicalPath.substring(1) : canonicalPath;
            resource = ClassLoaderUtil.getResource(classLoaderPath, getClass());
            if (resource != null && resource.getPath().endsWith(classLoaderPath)) {
                LOG.trace("Found resource {}", resource);
                return buildResult(canonicalPath, resultCode, resultsByExtension.get(ext), actionContext);
            }
        } catch (MalformedURLException e) {
            LOG.error("Unable to parse template path: {} skipping...", canonicalPath);
        }

        return null;
    }

    protected Result buildResult(String path, String resultCode, ResultTypeConfig config, ActionContext invocationContext) {
        String resultClass = config.getClassName();

        Map<String, String> params = new LinkedHashMap<>();
        if (config.getParams() != null) {
            params.putAll(config.getParams());
        }
        params.put(config.getDefaultResultParam(), path);

        ResultConfig resultConfig = new ResultConfig.Builder(resultCode, resultClass).addParams(params).build();
        try {
            return objectFactory.buildResult(resultConfig, invocationContext.getContextMap());
        } catch (Exception e) {
            throw new StrutsException("Unable to build convention result", e, resultConfig);
        }
    }

    protected String string(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            sb.append(part);
        }
        return sb.toString();
    }

    /**
     * Determines the result path prefix that the request URL is for, minus the action name. This includes
     * the base result location and the namespace, with all the slashes handled.
     *
     * @param actionConfig (Optional) The might be a ConventionActionConfig, from which we can get the
     *                     default base result location of that specific action.
     * @param packageConfig The package whose scoped result path applies: the action's package, or the default
     *                      parent package when there is no action.
     * @param namespace    The current URL namespace.
     * @return The path prefix and never null.
     */
    protected String determinePath(ActionConfig actionConfig, PackageConfig packageConfig, String namespace) {
        return determinePath(conventionsService.determineResultPath(actionConfig, packageConfig), namespace);
    }

    /**
     * Combines an already-resolved, trusted result root with the (request-derived, untrusted)
     * namespace. Split out of {@link #determinePath(ActionConfig, PackageConfig, String)} so that
     * callers which also need the bare, trusted root for containment checking (see
     * {@link #canonicalize(String, String)}) can resolve it from {@link #conventionsService} once
     * and reuse it both here and in the lookup that follows, rather than calling the (possibly
     * expensive, and in tests single-stubbed) {@code determineResultPath} service a second time.
     *
     * @param finalPrefix the trusted result root, as returned by
     *                     {@code conventionsService.determineResultPath(...)}
     * @param namespace    The current URL namespace.
     * @return The path prefix and never null.
     */
    protected String determinePath(String finalPrefix, String namespace) {
        if (!finalPrefix.endsWith("/")) {
            finalPrefix += "/";
        }

        if (StringUtils.equals(namespace,"/" )) {
            namespace = "";
        }

        if (namespace.length() > 0) {
            if (namespace.startsWith("/")) {
                namespace = namespace.substring(1);
            }

            if (!namespace.endsWith("/")) {
                namespace += "/";
            }
        }

        return finalPrefix + namespace;
    }

    /**
     * Not used
     */
    public Object handleUnknownActionMethod(Object action, String methodName) {
        return null;
    }

    public static class Resource {
        final String path;
        final String ext;

        public Resource(String path, String ext) {
            this.path = path;
            this.ext = ext;
        }
    }

}
