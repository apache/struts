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
package org.apache.struts2.dispatcher.mapper;

import org.apache.struts2.ActionContext;
import org.apache.struts2.config.Configuration;
import org.apache.struts2.config.ConfigurationManager;
import org.apache.struts2.config.RuntimeConfiguration;
import org.apache.struts2.config.entities.ActionConfig;
import org.apache.struts2.config.entities.PackageConfig;
import org.apache.struts2.inject.Container;
import org.apache.struts2.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.RequestUtils;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.util.PrefixTrie;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

import static org.apache.commons.lang3.StringUtils.normalizeSpace;

/**
 * <!-- START SNIPPET: javadoc -->
 * <p>
 * Default action mapper implementation, using the standard *.[ext] (where ext
 * usually "action") pattern. The extension is looked up from the Struts
 * configuration key <b>struts.action.extension</b>.
 * </p>
 *
 * <p>
 * To help with dealing with buttons and other related requirements, this
 * mapper (and other {@link ActionMapper}s, we hope) has the ability to name a
 * button with some predefined prefix and have that button name alter the
 * execution behaviour. The four prefixes are:
 * </p>
 *
 * <ul>
 * <li>Method prefix - <i>method:default</i></li>
 * <li>Action prefix - <i>action:dashboard</i></li>
 * </ul>
 *
 * <p>
 * In addition to these four prefixes, this mapper also understands the
 * action naming pattern of <i>foo!bar</i> in either the extension form (eg:
 * foo!bar.action) or in the prefix form (eg: action:foo!bar). This syntax tells
 * this mapper to map to the action named <i>foo</i> and the method <i>bar</i>.
 * </p>
 * <!-- END SNIPPET: javadoc -->
 * <b>Method Prefix</b>
 * <!-- START SNIPPET: method -->
 * <p>
 * With method-prefix, instead of calling baz action's execute() method (by
 * default if it isn't overriden in struts.xml to be something else), the baz
 * action's anotherMethod() will be called. A very elegant way determine which
 * button is clicked. Alternatively, one would have submit button set a
 * particular value on the action when clicked, and the execute() method decides
 * on what to do with the setted value depending on which button is clicked.
 * </p>
 * <!-- END SNIPPET: method -->
 *
 * <pre>
 *  &lt;!-- START SNIPPET: method-example --&gt;
 *  &lt;s:form action=&quot;baz&quot;&gt;
 *      &lt;s:textfield label=&quot;Enter your name&quot; name=&quot;person.name&quot;/&gt;
 *      &lt;s:submit value=&quot;Create person&quot;/&gt;
 *      &lt;s:submit method=&quot;anotherMethod&quot; value=&quot;Cancel&quot;/&gt;
 *  &lt;/s:form&gt;
 *  &lt;!-- END SNIPPET: method-example --&gt;
 * </pre>
 * <b>Action prefix</b>
 * <!-- START SNIPPET: action -->
 * <p>
 * With action-prefix, instead of executing baz action's execute() method (by
 * default if it isn't overridden in struts.xml to be something else), the
 * anotherAction action's execute() method (assuming again if it isn't overridden
 * with something else in struts.xml) will be executed.
 * </p>
 * <!-- END SNIPPET: action -->
 *
 * <pre>
 *  &lt;!-- START SNIPPET: action-example --&gt;
 *  &lt;s:form action=&quot;baz&quot;&gt;
 *      &lt;s:textfield label=&quot;Enter your name&quot; name=&quot;person.name&quot;/&gt;
 *      &lt;s:submit value=&quot;Create person&quot;/&gt;
 *      &lt;s:submit action=&quot;anotherAction&quot; value=&quot;Cancel&quot;/&gt;
 *  &lt;/s:form&gt;
 *  &lt;!-- END SNIPPET: action-example --&gt;
 * </pre>
 */
public class DefaultActionMapper implements ActionMapper {

    private static final Logger LOG = LogManager.getLogger(DefaultActionMapper.class);

    protected static final String METHOD_PREFIX = "method:";
    protected static final String ACTION_PREFIX = "action:";

    protected boolean allowDynamicMethodCalls = false;
    protected boolean allowSlashesInActionNames = false;
    protected boolean alwaysSelectFullNamespace = false;
    protected PrefixTrie prefixTrie;

    protected Pattern allowedNamespaceNames = Pattern.compile("[a-zA-Z0-9._/\\-]*");
    /**
     * @deprecated since 7.6.0, a namespace that is not allowed is refused instead of being replaced
     */
    @Deprecated(since = "7.6.0", forRemoval = true)
    protected String defaultNamespaceName = "/";

    protected Pattern allowedActionNames = Pattern.compile("[a-zA-Z0-9._!/\\-]*");
    protected String defaultActionName = "index";
    /**
     * When true, an action name that is not allowed gives no action mapping instead of being replaced by
     * {@link #defaultActionName}
     *
     * @since 7.7.0
     */
    protected boolean refuseNotAllowedActionNames = false;

    protected Pattern allowedMethodNames = Pattern.compile("[a-zA-Z_]*[0-9]*");
    protected String defaultMethodName = "execute";

    private boolean allowActionPrefix = false;

    protected List<String> extensions = List.of("action", "");

    private final AtomicReference<DeclaredExtensions> declaredExtensions = new AtomicReference<>();

    protected Container container;

    public DefaultActionMapper() {
        prefixTrie = new PrefixTrie() {
            {
                put(METHOD_PREFIX, (ParameterAction) (key, mapping) -> {
                    if (allowDynamicMethodCalls) {
                        mapping.setMethod(cleanupMethodName(key.substring(METHOD_PREFIX.length())));
                    }
                });

                put(ACTION_PREFIX, (ParameterAction) (key, mapping) -> {
                    if (allowActionPrefix) {
                        String name = key.substring(ACTION_PREFIX.length());
                        if (allowDynamicMethodCalls) {
                            int bang = name.indexOf('!');
                            if (bang != -1) {
                                String method = cleanupMethodName(name.substring(bang + 1));
                                mapping.setMethod(method);
                                name = name.substring(0, bang);
                            }
                        }
                        String actionName = cleanupActionName(name);
                        if (actionName == null) {
                            mapping.setName(null);
                            return;
                        }
                        if (allowSlashesInActionNames) {
                            if (actionName.startsWith("/")) {
                                actionName = actionName.substring(1);
                            }
                        }
                        if (!allowSlashesInActionNames) {
                            if (actionName.lastIndexOf('/') != -1) {
                                actionName = actionName.substring(actionName.lastIndexOf('/') + 1);
                            }
                        }
                        mapping.setName(actionName);
                    }
                });

            }
        };
    }

    /**
     * Adds a parameter action.  Should only be called during initialization
     *
     * @param prefix          The string prefix to trigger the action
     * @param parameterAction The parameter action to execute
     * @since 2.1.0
     */
    protected void addParameterAction(String prefix, ParameterAction parameterAction) {
        prefixTrie.put(prefix, parameterAction);
    }

    @Inject(StrutsConstants.STRUTS_ENABLE_DYNAMIC_METHOD_INVOCATION)
    public void setAllowDynamicMethodCalls(String enableDynamicMethodCalls) {
        this.allowDynamicMethodCalls = BooleanUtils.toBoolean(enableDynamicMethodCalls);
    }

    @Inject(StrutsConstants.STRUTS_ENABLE_SLASHES_IN_ACTION_NAMES)
    public void setSlashesInActionNames(String enableSlashesInActionNames) {
        this.allowSlashesInActionNames = BooleanUtils.toBoolean(enableSlashesInActionNames);
    }

    @Inject(StrutsConstants.STRUTS_ALWAYS_SELECT_FULL_NAMESPACE)
    public void setAlwaysSelectFullNamespace(String alwaysSelectFullNamespace) {
        this.alwaysSelectFullNamespace = BooleanUtils.toBoolean(alwaysSelectFullNamespace);
    }

    @Inject(value = StrutsConstants.STRUTS_ALLOWED_NAMESPACE_NAMES, required = false)
    public void setAllowedNamespaceNames(String allowedNamespaceNames) {
        this.allowedNamespaceNames = Pattern.compile(allowedNamespaceNames);
    }

    /**
     * @param defaultNamespaceName no longer used
     * @deprecated since 7.6.0, a namespace that is not allowed is refused instead of being replaced
     */
    @Deprecated(since = "7.6.0", forRemoval = true)
    @SuppressWarnings("removal")
    @Inject(value = StrutsConstants.STRUTS_DEFAULT_NAMESPACE_NAME, required = false)
    public void setDefaultNamespaceName(String defaultNamespaceName) {
        this.defaultNamespaceName = defaultNamespaceName;
    }

    @Inject(value = StrutsConstants.STRUTS_ALLOWED_ACTION_NAMES, required = false)
    public void setAllowedActionNames(String allowedActionNames) {
        this.allowedActionNames = Pattern.compile(allowedActionNames);
    }

    @Inject(value = StrutsConstants.STRUTS_DEFAULT_ACTION_NAME, required = false)
    public void setDefaultActionName(String defaultActionName) {
        this.defaultActionName = defaultActionName;
    }

    /**
     * @param refuseNotAllowedActionNames {@code true} to give no action mapping for an action name that is not allowed
     * @since 7.7.0
     */
    @Inject(value = StrutsConstants.STRUTS_MAPPER_REFUSE_NOT_ALLOWED_ACTION_NAMES, required = false)
    public void setRefuseNotAllowedActionNames(String refuseNotAllowedActionNames) {
        this.refuseNotAllowedActionNames = BooleanUtils.toBoolean(refuseNotAllowedActionNames);
    }

    @Inject(value = StrutsConstants.STRUTS_ALLOWED_METHOD_NAMES, required = false)
    public void setAllowedMethodNames(String allowedMethodNames) {
        this.allowedMethodNames = Pattern.compile(allowedMethodNames);
    }

    @Inject(value = StrutsConstants.STRUTS_DEFAULT_METHOD_NAME, required = false)
    public void setDefaultMethodName(String defaultMethodName) {
        this.defaultMethodName = defaultMethodName;
    }

    @Inject(value = StrutsConstants.STRUTS_MAPPER_ACTION_PREFIX_ENABLED)
    public void setAllowActionPrefix(String allowActionPrefix) {
        this.allowActionPrefix = BooleanUtils.toBoolean(allowActionPrefix);
    }

    @Inject
    public void setContainer(Container container) {
        this.container = container;
    }

    @Inject(StrutsConstants.STRUTS_ACTION_EXTENSION)
    public void setExtensions(String extensions) {
        if (StringUtils.isNotEmpty(extensions)) {
            this.extensions = ActionExtensions.parse(extensions);
        } else {
            this.extensions = null;
        }
        this.declaredExtensions.set(null);
    }

    @Override
    public ActionMapping getMappingFromActionName(String actionName) {
        ActionMapping mapping = new ActionMapping();
        mapping.setName(actionName);
        return parseActionName(mapping);
    }

    @Override
    public boolean supportsDeclaredExtensions() {
        return true;
    }

    public boolean isSlashesInActionNames() {
        return allowSlashesInActionNames;
    }

    /*
     * (non-Javadoc)
     *
     * @see org.apache.struts2.dispatcher.mapper.ActionMapper#getMapping(jakarta.servlet.http.HttpServletRequest)
     */
    @Override
    public ActionMapping getMapping(HttpServletRequest request, ConfigurationManager configManager) {
        ActionMapping mapping = new ActionMapping();
        String uri = RequestUtils.getUri(request);

        String declaredUri = stripDeclaredExtension(uri, mapping, configManager);
        uri = declaredUri != null ? declaredUri : dropExtension(uri, mapping);
        if (uri == null) {
            return null;
        }

        parseNameAndNamespace(uri, mapping, configManager);
        if (mapping.getNamespace() == null || (refuseNotAllowedActionNames && mapping.getName() == null)) {
            return null;
        }
        handleSpecialParameters(request, mapping);
        if (refuseNotAllowedActionNames && mapping.getName() == null) {
            return null;
        }
        extractMethodName(mapping, configManager);
        return parseActionName(mapping);
    }

    protected ActionMapping parseActionName(ActionMapping mapping) {
        if (mapping.getName() == null) {
            return null;
        }
        if (allowDynamicMethodCalls) {
            // handle "name!method" convention.
            String name = mapping.getName();
            int exclamation = name.lastIndexOf('!');
            if (exclamation != -1) {
                mapping.setName(name.substring(0, exclamation));

                mapping.setMethod(name.substring(exclamation + 1));
            }
        }
        return mapping;
    }

    /**
     * Special parameters, as described in the class-level comment, are searched
     * for and handled.
     *
     * @param request The request
     * @param mapping The action mapping
     */
    public void handleSpecialParameters(HttpServletRequest request, ActionMapping mapping) {
        // handle special parameter prefixes.
        Set<String> uniqueParameters = new HashSet<>();
        Map<String, String[]> parameterMap = request.getParameterMap();
        for (String key : parameterMap.keySet()) {

            // Strip off the image button location info, if found
            if (key.endsWith(".x") || key.endsWith(".y")) {
                key = key.substring(0, key.length() - 2);
            }

            // Ensure a parameter doesn't get processed twice
            ParameterAction parameterAction = (ParameterAction) prefixTrie.get(key);
            if (parameterAction != null) {
                parameterAction.execute(key, mapping);
                uniqueParameters.add(key);
                break;
            }
        }
    }

    /**
     * Parses the name and namespace from the uri, leaves the mapping untouched when the namespace is not allowed
     *
     * @param uri           The uri
     * @param mapping       The action mapping to populate
     * @param configManager configuration manager
     */
    protected void parseNameAndNamespace(String uri, ActionMapping mapping, ConfigurationManager configManager) {
        String actionNamespace, actionName;
        int lastSlash = uri.lastIndexOf('/');
        if (lastSlash == -1) {
            actionNamespace = "";
            actionName = uri;
        } else if (lastSlash == 0) {
            // ww-1046, assume it is the root namespace, it will fallback to
            // default
            // namespace anyway if not found in root namespace.
            actionNamespace = "/";
            actionName = uri.substring(lastSlash + 1);
        } else if (alwaysSelectFullNamespace) {
            // Simply select the namespace as everything before the last slash
            actionNamespace = uri.substring(0, lastSlash);
            actionName = uri.substring(lastSlash + 1);
        } else {
            // Try to find the namespace in those defined, defaulting to ""
            Configuration config = configManager.getConfiguration();
            String prefix = uri.substring(0, lastSlash);
            actionNamespace = "";
            boolean rootAvailable = false;
            // Find the longest matching namespace, defaulting to the default
            for (PackageConfig cfg : config.getPackageConfigs().values()) {
                String ns = cfg.getNamespace();
                if (ns != null && prefix.startsWith(ns) && (prefix.length() == ns.length() || prefix.charAt(ns.length()) == '/')) {
                    if (ns.length() > actionNamespace.length()) {
                        actionNamespace = ns;
                    }
                }
                if ("/".equals(ns)) {
                    rootAvailable = true;
                }
            }

            actionName = uri.substring(actionNamespace.length() + 1);

            // Still none found, use root namespace if found
            if (rootAvailable && actionNamespace.isEmpty()) {
                actionNamespace = "/";
            }
        }

        if (!allowSlashesInActionNames) {
            int pos = actionName.lastIndexOf('/');
            if (pos > -1 && pos < actionName.length() - 1) {
                actionName = actionName.substring(pos + 1);
            }
        }

        String allowedNamespace = cleanupNamespaceName(actionNamespace);
        if (allowedNamespace == null) {
            return;
        }
        mapping.setNamespace(allowedNamespace);
        mapping.setName(cleanupActionName(actionName));
    }

    /**
     * Checks namespace name against allowed pattern
     *
     * @param rawNamespace name extracted from URI
     * @return the namespace name, or {@code null} when it is not allowed and the request must not be mapped
     */
    protected String cleanupNamespaceName(final String rawNamespace) {
        if (allowedNamespaceNames.matcher(rawNamespace).matches()) {
            return rawNamespace;
        }
        if (LOG.isWarnEnabled()) {
            LOG.warn(
                "{} did not match allowed namespace names {} - the request will not be mapped to an action!",
                normalizeSpace(rawNamespace), allowedNamespaceNames
            );
        }
        return null;
    }

    /**
     * Checks action name against allowed pattern if not matched returns default action name, or {@code null} when
     * {@link StrutsConstants#STRUTS_MAPPER_REFUSE_NOT_ALLOWED_ACTION_NAMES} is enabled
     *
     * @param rawActionName action name extracted from URI
     * @return safe action name, or {@code null} when it is not allowed and the request must not be mapped
     */
    protected String cleanupActionName(final String rawActionName) {
        if (allowedActionNames.matcher(rawActionName).matches()) {
            return rawActionName;
        }
        if (refuseNotAllowedActionNames) {
            if (LOG.isWarnEnabled()) {
                LOG.warn(
                    "{} did not match allowed action names {} - the request will not be mapped to an action!",
                    normalizeSpace(rawActionName), allowedActionNames
                );
            }
            return null;
        }
        LOG.warn("{} did not match allowed action names {} - default action {} will be used!", normalizeSpace(rawActionName), allowedActionNames, defaultActionName);
        return defaultActionName;
    }

    /**
     * Checks method name (when DMI is enabled) against allowed pattern if not matched returns default action name
     *
     * @param rawMethodName method name extracted from URI
     * @return safe method name
     */
    protected String cleanupMethodName(final String rawMethodName) {
        if (allowedMethodNames.matcher(rawMethodName).matches()) {
            return rawMethodName;
        } else {
            LOG.warn("{} did not match allowed method names {} - default method {} will be used!", normalizeSpace(rawMethodName), allowedMethodNames, defaultMethodName);
            return defaultMethodName;
        }
    }

    /**
     * Reads defined method name for a given action from configuration
     *
     * @param mapping              current instance of {@link ActionMapping}
     * @param configurationManager current instance of {@link ConfigurationManager}
     */
    protected void extractMethodName(ActionMapping mapping, ConfigurationManager configurationManager) {
        if (mapping.getMethod() != null && allowDynamicMethodCalls) {
            LOG.debug("DMI is enabled and method has been already mapped based on bang operator");
            return;
        }
        String methodName = null;
        for (PackageConfig cfg : configurationManager.getConfiguration().getPackageConfigs().values()) {
            if (cfg.getNamespace().equals(mapping.getNamespace())) {
                ActionConfig actionCfg = cfg.getActionConfigs().get(mapping.getName());
                if (actionCfg != null) {
                    methodName = actionCfg.getMethodName();
                    LOG.trace("Using method: {} for action mapping: {}", methodName, mapping);
                } else {
                    LOG.debug("No action config for action mapping: {}", mapping);
                }
                break;
            }
        }

        mapping.setMethod(methodName);
    }

    /**
     * Strips an extension that only package or action {@code extension} attributes declare, but only when the
     * remaining URI matches an action (exactly or by wildcard, never through a {@code default-action-ref}) that itself
     * declares extensions. When only those attributes declare the empty extension, an extensionless URI matching such
     * an action is returned as is.
     *
     * @param uri           the request URI
     * @param mapping       the action mapping to store the extension in
     * @param configManager configuration manager
     * @return the URI without the extension, or {@code null} when no declared-only extension claims it
     * @since 7.5.0
     */
    protected String stripDeclaredExtension(String uri, ActionMapping mapping, ConfigurationManager configManager) {
        RuntimeConfiguration runtimeConfiguration = configManager.getConfiguration().getRuntimeConfiguration();
        if (runtimeConfiguration == null) {
            return null;
        }
        DeclaredExtensions declared = declaredExtensions(runtimeConfiguration);
        for (String ext : declared.declaredOnly) {
            String suffix = "." + ext;
            if (uri.endsWith(suffix)) {
                String candidate = uri.substring(0, uri.length() - suffix.length());
                if (declaresExtensions(candidate, runtimeConfiguration, configManager)) {
                    mapping.setExtension(ext);
                    return candidate;
                }
            }
        }
        if (declared.emptyDeclaredOnly && hasNoExtension(uri) && declaresExtensions(uri, runtimeConfiguration, configManager)) {
            return uri;
        }
        return null;
    }

    private boolean declaresExtensions(String candidate, RuntimeConfiguration runtimeConfiguration, ConfigurationManager configManager) {
        ActionMapping probe = new ActionMapping();
        parseNameAndNamespace(candidate, probe, configManager);
        if (!keepsRequestedName(candidate, probe)) {
            return false;
        }
        parseActionName(probe);
        ActionConfig config = runtimeConfiguration.getMatchedActionConfig(probe.getNamespace(), probe.getName());
        return config != null && !config.getExtensions().isEmpty();
    }

    private boolean keepsRequestedName(String uri, ActionMapping probe) {
        String name = probe.getName();
        if (!allowSlashesInActionNames) {
            return uri.substring(uri.lastIndexOf('/') + 1).equals(name);
        }
        String namespace = "/".equals(probe.getNamespace()) ? "" : probe.getNamespace();
        return uri.equals(name) || uri.equals(namespace + "/" + name);
    }

    private DeclaredExtensions declaredExtensions(RuntimeConfiguration runtimeConfiguration) {
        DeclaredExtensions cached = declaredExtensions.get();
        if (cached != null && cached.runtimeConfiguration == runtimeConfiguration) {
            return cached;
        }
        Set<String> declared = new HashSet<>();
        for (Map<String, ActionConfig> actionConfigs : runtimeConfiguration.getActionConfigs().values()) {
            for (ActionConfig actionConfig : actionConfigs.values()) {
                if (!actionConfig.getExtensions().isEmpty()) {
                    declared.addAll(actionConfig.getExtensions());
                }
            }
        }
        boolean emptyDeclaredOnly = declared.remove("") && extensions != null && !extensions.contains("");
        if (extensions != null) {
            extensions.forEach(declared::remove);
        }
        List<String> declaredOnly = declared.stream()
            .sorted(Comparator.comparingInt(String::length).reversed().thenComparing(Comparator.naturalOrder()))
            .toList();
        DeclaredExtensions computed = new DeclaredExtensions(runtimeConfiguration, declaredOnly, emptyDeclaredOnly);
        declaredExtensions.set(computed);
        return computed;
    }

    private static final class DeclaredExtensions {
        private final RuntimeConfiguration runtimeConfiguration;
        private final List<String> declaredOnly;
        private final boolean emptyDeclaredOnly;

        private DeclaredExtensions(RuntimeConfiguration runtimeConfiguration, List<String> declaredOnly, boolean emptyDeclaredOnly) {
            this.runtimeConfiguration = runtimeConfiguration;
            this.declaredOnly = declaredOnly;
            this.emptyDeclaredOnly = emptyDeclaredOnly;
        }
    }

    private static boolean hasNoExtension(String name) {
        int index = name.lastIndexOf('.');
        return index == -1 || name.indexOf('/', index) >= 0;
    }

    /**
     * Drops the extension from the action name, storing it in the mapping for later use
     *
     * @param name    The action name
     * @param mapping The action mapping to store the extension in
     * @return The action name without its extension
     */
    protected String dropExtension(String name, ActionMapping mapping) {
        if (extensions == null) {
            return name;
        }
        for (String ext : extensions) {
            if ("".equals(ext)) {
                // This should also handle cases such as /foo/bar-1.0/description. It is tricky to
                // distinquish /foo/bar-1.0 but perhaps adding a numeric check in the future could
                // work
                if (hasNoExtension(name)) {
                    return name;
                }
            } else {
                String extension = "." + ext;
                if (name.endsWith(extension)) {
                    name = name.substring(0, name.length() - extension.length());
                    mapping.setExtension(ext);
                    return name;
                }
            }
        }
        return null;
    }

    /**
     * @return null if no extension is specified.
     */
    protected String getDefaultExtension() {
        if (extensions == null) {
            return null;
        } else {
            return extensions.get(0);
        }
    }

    /*
     * (non-Javadoc)
     *
     * @see org.apache.struts2.dispatcher.mapper.ActionMapper#getUriFromActionMapping(org.apache.struts2.dispatcher.mapper.ActionMapping)
     */
    public String getUriFromActionMapping(ActionMapping mapping) {
        StringBuilder uri = new StringBuilder();

        handleNamespace(mapping, uri);
        handleName(mapping, uri);
        handleDynamicMethod(mapping, uri);
        handleExtension(mapping, uri);
        handleParams(mapping, uri);

        return uri.toString();
    }

    protected void handleNamespace(ActionMapping mapping, StringBuilder uri) {
        if (mapping.getNamespace() != null) {
            uri.append(mapping.getNamespace());
            if (!"/".equals(mapping.getNamespace())) {
                uri.append("/");
            }
        }
    }

    protected void handleName(ActionMapping mapping, StringBuilder uri) {
        String name = mapping.getName();
        if (name.indexOf('?') != -1) {
            name = name.substring(0, name.indexOf('?'));
        }
        uri.append(name);
    }

    protected void handleDynamicMethod(ActionMapping mapping, StringBuilder uri) {
        if (!allowDynamicMethodCalls) {
            LOG.debug("DMI is disabled, ignoring appending !method to the URI");
            return;
        }
        // See WW-3965
        if (StringUtils.isNotEmpty(mapping.getMethod())) {
            // handle "name!method" convention.
            String name = mapping.getName();
            if (!name.contains("!")) {
                // Append the method as no bang found
                uri.append("!").append(mapping.getMethod());
            } else if (name.endsWith("!")) {
                uri.append(mapping.getMethod());
            }
        }
    }

    protected void handleExtension(ActionMapping mapping, StringBuilder uri) {
        String extension = lookupExtension(mapping.getExtension());

        if (extension != null) {
            if (extension.isEmpty() || uri.indexOf('.' + extension) == -1) {
                if (!extension.isEmpty()) {
                    uri.append(".").append(extension);
                }
            }
        }
    }

    protected String lookupExtension(String extension) {
        if (extension == null) {
            // Look for the current extension, if available
            ActionContext context = ActionContext.getContext();
            if (context != null) {
                ActionMapping orig = context.getActionMapping();
                if (orig != null) {
                    extension = orig.getExtension();
                }
            }
            if (extension == null) {
                extension = getDefaultExtension();
            }
        }
        return extension;
    }

    protected void handleParams(ActionMapping mapping, StringBuilder uri) {
        String name = mapping.getName();
        String params = "";
        if (name.indexOf('?') != -1) {
            params = name.substring(name.indexOf('?'));
        }
        if (!params.isEmpty()) {
            uri.append(params);
        }
    }

}
