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
package org.apache.struts2;

import org.apache.struts2.components.date.DateFormatter;

/**
 * This class provides a central location for framework configuration keys
 * used to retrieve and store Struts configuration settings.
 */
public final class StrutsConstants {

    /**
     * Whether Struts is in development mode or not
     */
    public static final String STRUTS_DEVMODE = "struts.devMode";

    /**
     * Whether the localization messages should automatically be reloaded
     */
    public static final String STRUTS_I18N_RELOAD = "struts.i18n.reload";

    /**
     * The encoding to use for localization messages
     */
    public static final String STRUTS_I18N_ENCODING = "struts.i18n.encoding";

    /**
     * Whether the default bundles should be searched for messages first.  Can be used to modify the
     * standard processing order for message lookup in TextProvider implementations.
     * <p>
     * Note: This control flag may not be meaningful to all provider implementations, and should be false by default.
     * </p>
     *
     * @since 6.0.0
     */
    public static final String STRUTS_I18N_SEARCH_DEFAULTBUNDLES_FIRST = "struts.i18n.search.defaultbundles.first";

    /**
     * Whether to reload the XML configuration or not
     */
    public static final String STRUTS_CONFIGURATION_XML_RELOAD = "struts.configuration.xml.reload";

    /**
     * The URL extension to use to determine if the request is meant for a Struts action
     */
    public static final String STRUTS_ACTION_EXTENSION = "struts.action.extension";

    /**
     * Comma separated list of patterns (java.util.regex.Pattern) to be excluded from Struts2-processing
     */
    public static final String STRUTS_ACTION_EXCLUDE_PATTERN = "struts.action.excludePattern";

    /**
     * A custom separator used to split list of patterns (java.util.regex.Pattern) to be excluded from Struts2-processing
     */
    public static final String STRUTS_ACTION_EXCLUDE_PATTERN_SEPARATOR = "struts.action.excludePattern.separator";

    /**
     * Whether to use the response encoding (JSP page encoding) for s:include tag processing (false - use STRUTS_I18N_ENCODING - by default)
     */
    public static final String STRUTS_TAG_INCLUDETAG_USERESPONSEENCODING = "struts.tag.includetag.useResponseEncoding";

    /**
     * The HTTP port used by Struts URLs
     */
    public static final String STRUTS_URL_HTTP_PORT = "struts.url.http.port";

    /**
     * The HTTPS port used by Struts URLs
     */
    public static final String STRUTS_URL_HTTPS_PORT = "struts.url.https.port";

    /**
     * The default includeParams method to generate Struts URLs
     */
    public static final String STRUTS_URL_INCLUDEPARAMS = "struts.url.includeParams";

    public static final String STRUTS_URL_RENDERER = "struts.urlRenderer";

    /**
     * The org.apache.struts2.ObjectFactory implementation class
     */
    public static final String STRUTS_OBJECTFACTORY = "struts.objectFactory";
    public static final String STRUTS_OBJECTFACTORY_ACTIONFACTORY = "struts.objectFactory.actionFactory";
    public static final String STRUTS_OBJECTFACTORY_RESULTFACTORY = "struts.objectFactory.resultFactory";
    public static final String STRUTS_OBJECTFACTORY_CONVERTERFACTORY = "struts.objectFactory.converterFactory";
    public static final String STRUTS_OBJECTFACTORY_INTERCEPTORFACTORY = "struts.objectFactory.interceptorFactory";
    public static final String STRUTS_OBJECTFACTORY_VALIDATORFACTORY = "struts.objectFactory.validatorFactory";
    public static final String STRUTS_OBJECTFACTORY_UNKNOWNHANDLERFACTORY = "struts.objectFactory.unknownHandlerFactory";

    /**
     * The org.apache.struts2.util.FileManager implementation class
     */
    public static final String STRUTS_FILE_MANAGER_FACTORY = "struts.fileManagerFactory";

    /**
     * The org.apache.struts2.util.fs.FileManager implementation class
     */
    public static final String STRUTS_FILE_MANAGER = "struts.fileManager";

    /**
     * The org.apache.struts2.util.ObjectTypeDeterminer implementation class
     */
    public static final String STRUTS_OBJECTTYPEDETERMINER = "struts.objectTypeDeterminer";

    /**
     * The package containing actions that use Rife continuations
     */
    public static final String STRUTS_CONTINUATIONS_PACKAGE = "struts.continuations.package";

    /**
     * The org.apache.struts2.config.Configuration implementation class
     */
    public static final String STRUTS_CONFIGURATION = "struts.configuration";

    /**
     * The default locale for the Struts application
     */
    public static final String STRUTS_LOCALE = "struts.locale";

    /**
     * When enabled, request-derived locales (from {@code Accept-Language}, used when {@code struts.locale} is
     * unset) are restricted to the JVM's available-locale set; unavailable values fall back to the default.
     *
     * @since 7.3.0
     */
    public static final String STRUTS_LOCALE_VALIDATE_REQUEST = "struts.locale.validateRequestLocale";

    /**
     * Whether to use a Servlet request parameter workaround necessary for some versions of WebLogic
     */
    public static final String STRUTS_DISPATCHER_PARAMETERSWORKAROUND = "struts.dispatcher.parametersWorkaround";

    /**
     * The org.apache.struts2.views.freemarker.FreemarkerManager implementation class
     */
    public static final String STRUTS_FREEMARKER_MANAGER_CLASSNAME = "struts.freemarker.manager.classname";

    /**
     * Update freemarker templates cache in seconds
     */
    public static final String STRUTS_FREEMARKER_TEMPLATES_CACHE_UPDATE_DELAY = "struts.freemarker.templatesCache.updateDelay";

    /**
     * Cache model instances at BeanWrapper level
     */
    public static final String STRUTS_FREEMARKER_BEANWRAPPER_CACHE = "struts.freemarker.beanwrapperCache";

    /**
     * Maximum strong sizing for MruCacheStorage for freemarker
     */
    public static final String STRUTS_FREEMARKER_MRU_MAX_STRONG_SIZE = "struts.freemarker.mru.max.strong.size";

    /**
     * The Velocity configuration file path
     */
    public static final String STRUTS_VELOCITY_CONFIGFILE = "struts.velocity.configfile";

    /**
     * The location of the Velocity toolbox
     */
    public static final String STRUTS_VELOCITY_TOOLBOXLOCATION = "struts.velocity.toolboxlocation";

    /**
     * List of Velocity context names
     */
    public static final String STRUTS_VELOCITY_CONTEXTS = "struts.velocity.contexts";

    /**
     * The directory containing UI templates.  All templates must reside in this directory.
     */
    public static final String STRUTS_UI_TEMPLATEDIR = "struts.ui.templateDir";

    /**
     * The default UI template theme
     */
    public static final String STRUTS_UI_THEME = "struts.ui.theme";

    /**
     * Token to use to indicate start of theme to be expanded.
     */
    public static final String STRUTS_UI_THEME_EXPANSION_TOKEN = "struts.ui.theme.expansion.token";

    /**
     * A path to static content, by default and from historical point of view it's /static.
     */
    public static final String STRUTS_UI_STATIC_CONTENT_PATH = "struts.ui.staticContentPath";

    /**
     * Whether the html5 theme emits HTML5 constraint attributes derived from the action's validators.
     * Defaults to {@code false}; the default is expected to flip in a future major release.
     *
     * @since 7.4.0
     */
    public static final String STRUTS_UI_HTML5_CONSTRAINTS = "struts.ui.html5.constraints";

    /**
     * Whether WebJars support is enabled (serving and URL building)
     */
    public static final String STRUTS_WEBJARS_ENABLED = "struts.webjars.enabled";

    /**
     * Optional comma-separated allowlist of WebJar names permitted to be served (empty = all)
     */
    public static final String STRUTS_WEBJARS_ALLOWLIST = "struts.webjars.allowlist";

    /**
     * A global flag to enable/disable html body escaping in tags, can be overwritten per tag
     */
    public static final String STRUTS_UI_ESCAPE_HTML_BODY = "struts.ui.escapeHtmlBody";

    /**
     * A global flag to HTML-escape the values of param tags nested in the text tag, can be overwritten per tag
     *
     * @since 7.6.0
     */
    public static final String STRUTS_UI_ESCAPE_HTML_PARAMS = "struts.ui.escapeHtmlParams";

    /**
     * The {@link org.apache.struts2.components.HtmlConstraintProvider} implementation used to derive
     * HTML5 constraint attributes from an action's validators.
     *
     * @since 7.4.0
     */
    public static final String STRUTS_HTML_CONSTRAINT_PROVIDER = "struts.htmlConstraintProvider";

    /**
     * The maximum size of a multipart request (file upload)
     */
    public static final String STRUTS_MULTIPART_MAX_SIZE = "struts.multipart.maxSize";

    /**
     * The maximum size of all uploaded files.
     * Used only with {@link org.apache.struts2.dispatcher.multipart.JakartaStreamMultiPartRequest}
     */
    public static final String STRUTS_MULTIPART_MAX_SIZE_OF_FILES = "struts.multipart.maxSizeOfFiles";

    /**
     * The maximum number of files allowed in a multipart request
     */
    public static final String STRUTS_MULTIPART_MAX_FILES = "struts.multipart.maxFiles";

    /**
     * The maximum number of non-file form fields (parameters) allowed in a multipart request.
     */
    public static final String STRUTS_MULTIPART_MAX_PARAMETER_COUNT = "struts.multipart.maxParameterCount";

    /**
     * The maximum length of a string parameter in a multipart request.
     */
    public static final String STRUTS_MULTIPART_MAX_STRING_LENGTH = "struts.multipart.maxStringLength";

    /**
     * The maximum size per file in a multipart request
     */
    public static final String STRUTS_MULTIPART_MAX_FILE_SIZE = "struts.multipart.maxFileSize";

    /**
     * The directory to use for storing uploaded files
     */
    public static final String STRUTS_MULTIPART_SAVE_DIR = "struts.multipart.saveDir";

    /**
     * Declares the buffer size to be used during streaming multipart content to disk.
     * Used only with {@link org.apache.struts2.dispatcher.multipart.JakartaStreamMultiPartRequest}
     */
    public static final String STRUTS_MULTIPART_BUFFER_SIZE = "struts.multipart.bufferSize";

    /**
     * The org.apache.struts2.dispatcher.multipart.MultiPartRequest parser implementation
     * for a multipart request (file upload)
     */
    public static final String STRUTS_MULTIPART_PARSER = "struts.multipart.parser";

    /**
     * A global switch to disable support for multipart requests
     */
    public static final String STRUTS_MULTIPART_ENABLED = "struts.multipart.enabled";

    public static final String STRUTS_MULTIPART_VALIDATION_REGEX = "struts.multipart.validationRegex";

    /**
     * How Spring should autowire.  Valid values are 'name', 'type', 'auto', and 'constructor'
     */
    public static final String STRUTS_OBJECTFACTORY_SPRING_AUTOWIRE = "struts.objectFactory.spring.autoWire";

    /**
     * Whether the autowire strategy chosen by STRUTS_OBJECTFACTORY_SPRING_AUTOWIRE is always respected.
     * Defaults to true, which ensures the configured autowire strategy (AUTOWIRE_BY_NAME by default) is
     * consistently used. This prevents issues where Spring's AUTOWIRE_CONSTRUCTOR strategy could inject
     * unintended beans (e.g., String beans) into constructors.
     * <p>
     * Set to false to restore legacy behavior that mixes injection strategies, but be aware this can
     * cause issues like WW-3647 where String beans are incorrectly injected into result class constructors.
     *
     * @see <a href="https://issues.apache.org/jira/browse/WW-3647">WW-3647</a>
     * @since 2.1.3
     */
    public static final String STRUTS_OBJECTFACTORY_SPRING_AUTOWIRE_ALWAYS_RESPECT = "struts.objectFactory.spring.autoWire.alwaysRespect";

    /**
     * Whether Spring should use its class cache or not
     */
    public static final String STRUTS_OBJECTFACTORY_SPRING_USE_CLASS_CACHE = "struts.objectFactory.spring.useClassCache";

    /**
     * Uses different logic to construct beans, see https://issues.apache.org/jira/browse/WW-4110
     */
    @Deprecated
    public static final String STRUTS_OBJECTFACTORY_SPRING_ENABLE_AOP_SUPPORT = "struts.objectFactory.spring.enableAopSupport";

    /**
     * Location of additional configuration properties files to load
     */
    public static final String STRUTS_CUSTOM_PROPERTIES = "struts.custom.properties";

    /**
     * Location of additional localization properties files to load
     */
    public static final String STRUTS_CUSTOM_I18N_RESOURCES = "struts.custom.i18n.resources";

    /**
     * A name of a bean implementing org.apache.struts2.dispatcher.mapper.ActionMapper interface
     */
    public static final String STRUTS_MAPPER_CLASS = "struts.mapper.class";

    /**
     * A prefix based action mapper that is capable of delegating to other
     * {@link org.apache.struts2.dispatcher.mapper.ActionMapper}s based on the request's prefix
     * You can specify different prefixes that will be handled by different mappers
     */
    public static final String PREFIX_BASED_MAPPER_CONFIGURATION = "struts.mapper.prefixMapping";

    /**
     * Whether the Struts filter should serve static content or not
     */
    public static final String STRUTS_SERVE_STATIC_CONTENT = "struts.serve.static";

    /**
     * If static content served by the Struts filter should set browser caching header properties or not
     */
    public static final String STRUTS_SERVE_STATIC_BROWSER_CACHE = "struts.serve.static.browserCache";

    /**
     * Allows one to disable dynamic method invocation from the URL
     */
    public static final String STRUTS_ENABLE_DYNAMIC_METHOD_INVOCATION = "struts.enable.DynamicMethodInvocation";

    /**
     * Whether slashes in action names are allowed or not
     */
    public static final String STRUTS_ENABLE_SLASHES_IN_ACTION_NAMES = "struts.enable.SlashesInActionNames";

    /**
     * Prefix used by {@link org.apache.struts2.dispatcher.mapper.CompositeActionMapper} to identify
     * its containing {@link org.apache.struts2.dispatcher.mapper.ActionMapper} class.
     */
    public static final String STRUTS_MAPPER_COMPOSITE = "struts.mapper.composite";

    public static final String STRUTS_ACTIONPROXYFACTORY = "struts.actionProxyFactory";

    public static final String STRUTS_FREEMARKER_WRAPPER_ALT_MAP = "struts.freemarker.wrapper.altMap";

    /**
     * Controls FreeMarker whitespace stripping during template compilation.
     * When enabled (default), removes indentation and trailing whitespace from lines containing only FTL tags.
     *
     * @since 7.2.0
     */
    public static final String STRUTS_FREEMARKER_WHITESPACE_STRIPPING = "struts.freemarker.whitespaceStripping";

    /**
     * Controls whether the compress tag is enabled globally.
     * When disabled, the compress tag will not compress output regardless of other settings.
     *
     * @since 7.2.0
     */
    public static final String STRUTS_COMPRESS_ENABLED = "struts.tag.compress.enabled";

    /**
     * Maximum size (in bytes) of body content that can be compressed. Content exceeding this limit will be skipped without compression.
     *
     * @since 7.2.0
     */
    public static final String STRUTS_COMPRESS_MAX_SIZE = "struts.tag.compress.maxSize";

    /**
     * Maximum length of body content to include in log messages. Content longer than this will be truncated with length indicator.
     *
     * @since 7.2.0
     */
    public static final String STRUTS_COMPRESS_LOG_MAX_LENGTH = "struts.tag.compress.log.maxLength";

    /**
     * Extension point for the Struts CompoundRootAccessor
     */
    public static final String STRUTS_COMPOUND_ROOT_ACCESSOR = "struts.compoundRootAccessor";

    /**
     * Extension point for the Struts MethodAccessor
     */
    public static final String STRUTS_METHOD_ACCESSOR = "struts.methodAccessor";

    /**
     * The name of the xwork converter implementation
     */
    public static final String STRUTS_XWORKCONVERTER = "struts.xworkConverter";

    public static final String STRUTS_ALWAYS_SELECT_FULL_NAMESPACE = "struts.mapper.alwaysSelectFullNamespace";
    /**
     * Fallback to empty namespace when request namespace didn't match any in action configuration
     */
    public static final String STRUTS_ACTION_CONFIG_FALLBACK_TO_EMPTY_NAMESPACE = "struts.actionConfig.fallbackToEmptyNamespace";

    /**
     * The {@link org.apache.struts2.locale.LocaleProviderFactory} implementation class
     */
    public static final String STRUTS_LOCALE_PROVIDER_FACTORY = "struts.localeProviderFactory";

    /**
     * The name of the parameter to create when mapping an id (used by some action mappers)
     */
    public static final String STRUTS_ID_PARAMETER_NAME = "struts.mapper.idParameterName";

    /**
     * The name of the parameter to determine whether static field access will be allowed in OGNL expressions or not
     */
    public static final String STRUTS_ALLOW_STATIC_FIELD_ACCESS = "struts.ognl.allowStaticFieldAccess";

    public static final String STRUTS_DISALLOW_CUSTOM_OGNL_MAP = "struts.ognl.disallowCustomOgnlMap";

    public static final String STRUTS_MEMBER_ACCESS = "struts.securityMemberAccess";

    /**
     * @deprecated since 7.6.0, use {@link #STRUTS_OGNL_NODE_GUARD}
     */
    @Deprecated(since = "7.6.0", forRemoval = true)
    public static final String STRUTS_OGNL_GUARD = "struts.ognlGuard";

    /**
     * Selects the {@link org.apache.struts2.ognl.OgnlNodeGuard} asked about each node of an OGNL expression;
     * when not set, {@link org.apache.struts2.ognl.StrutsNodeGuard} is used
     *
     * @since 7.6.0
     */
    public static final String STRUTS_OGNL_NODE_GUARD = "struts.ognl.nodeGuard";

    /**
     * Selects the {@link org.apache.struts2.ognl.OgnlGuardLevel} whose node types are refused in every OGNL
     * expression, on top of {@link #STRUTS_OGNL_EXCLUDED_NODE_TYPES}
     *
     * @since 7.6.0
     */
    public static final String STRUTS_OGNL_GUARD_LEVEL = "struts.ognl.guardLevel";

    /**
     * Whether an expression the selected {@link #STRUTS_OGNL_GUARD_LEVEL} refuses is logged and evaluated instead of
     * being refused
     *
     * @since 7.6.0
     */
    public static final String STRUTS_OGNL_GUARD_LEVEL_REPORT = "struts.ognl.guardLevel.report";

    /**
     * Selects the {@link org.apache.struts2.ognl.ParameterNodeGuard} asked about each node of a parameter or cookie
     * name before it is bound; when not set, {@link org.apache.struts2.ognl.StrutsParameterNodeGuard} is used
     *
     * @since 7.6.0
     */
    public static final String STRUTS_OGNL_PARAMETER_NODE_GUARD = "struts.ognl.parameterNodeGuard";

    /**
     * The org.apache.struts2.validator.ActionValidatorManager implementation class
     */
    public static final String STRUTS_ACTIONVALIDATORMANAGER = "struts.actionValidatorManager";

    /** @see org.apache.struts2.validator.DefaultActionValidatorManager */
    public static final String STRUTS_VALIDATORS_SKIP_VALIDATORS_ON_CONVERSION_ERROR = "struts.validators.skipValidatorsOnConversionError";

    /**
     * Whether a validator param that cannot be converted to its property type fails building the validator, instead of
     * being logged and left unset. Defaults to false; planned to become the default in 8.0.0 (WW-5892).
     *
     * @see org.apache.struts2.factory.DefaultValidatorFactory
     * @since 7.6.0
     */
    public static final String STRUTS_VALIDATORS_FAIL_ON_UNCONVERTIBLE_PARAM = "struts.validators.failOnUnconvertibleParam";

    /**
     * The {@link org.apache.struts2.util.ValueStackFactory} implementation class
     */
    public static final String STRUTS_VALUESTACKFACTORY = "struts.valueStackFactory";

    /**
     * The {@link org.apache.struts2.util.reflection.ReflectionProvider} implementation class
     */
    public static final String STRUTS_REFLECTIONPROVIDER = "struts.reflectionProvider";

    /**
     * The {@link org.apache.struts2.util.reflection.ReflectionContextFactory} implementation class
     */
    public static final String STRUTS_REFLECTIONCONTEXTFACTORY = "struts.reflectionContextFactory";

    /**
     * The {@link org.apache.struts2.util.PatternMatcher} implementation class
     */
    public static final String STRUTS_PATTERNMATCHER = "struts.patternMatcher";

    /**
     * The {@link org.apache.struts2.dispatcher.StaticContentLoader} implementation class
     */
    public static final String STRUTS_STATIC_CONTENT_LOADER = "struts.staticContentLoader";

    /**
     * The {@link org.apache.struts2.webjars.WebJarUrlProvider} implementation class
     */
    public static final String STRUTS_WEBJARS_URL_PROVIDER = "struts.webjars.urlProvider";

    /**
     * The {@link org.apache.struts2.UnknownHandlerManager} implementation class
     */
    public static final String STRUTS_UNKNOWN_HANDLER_MANAGER = "struts.unknownHandlerManager";

    /**
     * Throw RuntimeException when a property is not found, or the evaluation of the expression fails
     */
    public static final String STRUTS_EL_THROW_EXCEPTION = "struts.el.throwExceptionOnFailure";

    /**
     * Specifies an OGNL expression cache factory implementation.  A default implementation is provided, but
     * could be replaced by a custom one if desired.
     *
     * @since 6.0.0
     */
    public static final String STRUTS_OGNL_EXPRESSION_CACHE_FACTORY = "struts.ognl.expressionCacheFactory";

    /**
     * Specifies an OGNL BeanInfo cache factory implementation.  A default implementation is provided, but
     * could be replaced by a custom one if desired.
     *
     * @since 6.0.0
     */
    public static final String STRUTS_OGNL_BEANINFO_CACHE_FACTORY = "struts.ognl.beanInfoCacheFactory";

    /**
     * Specifies the type of cache to use for BeanInfo objects.
     *
     * @see StrutsConstants#STRUTS_OGNL_EXPRESSION_CACHE_TYPE
     * @since 6.4.0
     */
    public static final String STRUTS_OGNL_BEANINFO_CACHE_TYPE = "struts.ognl.beanInfoCacheType";

    /**
     * Specifies the maximum cache size for BeanInfo objects. This should be configured based on the cache type chosen
     * and application-specific needs.
     *
     * @since 6.0.0
     */
    public static final String STRUTS_OGNL_BEANINFO_CACHE_MAXSIZE = "struts.ognl.beanInfoCacheMaxSize";

    /**
     * Logs properties that are not found (very verbose)
     *
     * @since 6.0.0
     */
    public static final String STRUTS_OGNL_LOG_MISSING_PROPERTIES = "struts.ognl.logMissingProperties";

    /**
     * Determines whether lookups on the ValueStack should fallback to looking in the context if the OGNL expression
     * fails or returns null.
     *
     * @since 6.4.0
     */
    public static final String STRUTS_OGNL_VALUE_STACK_FALLBACK_TO_CONTEXT = "struts.ognl.valueStackFallbackToContext";

    /**
     * Enables caching of parsed OGNL expressions
     *
     * @since 6.0.0
     */
    public static final String STRUTS_OGNL_ENABLE_EXPRESSION_CACHE = "struts.ognl.enableExpressionCache";

    /**
     * Specifies the type of cache to use for parsed OGNL expressions. Valid values defined in
     * {@link org.apache.struts2.ognl.OgnlCacheFactory.CacheType}.
     * <ul>
     *     <li>For the W-TinyLfu cache, the eviction policy is detailed
     *     <a href="https://github.com/ben-manes/caffeine/wiki/Efficiency#window-tinylfu">here.</a></li>
     *     <li>For the basic cache, exceeding the maximum cache size will cause the entire cache to flush.</li>
     *     <li>For the LRU cache, once the maximum cache size is reached, the least-recently-used entry will be removed.
     *     </li>
     * </ul>
     *
     * @since 6.4.0
     */
    public static final String STRUTS_OGNL_EXPRESSION_CACHE_TYPE = "struts.ognl.expressionCacheType";

    /**
     * Specifies the maximum number of parsed OGNL expressions in the cache. This should be configured based on the
     * cache type chosen and application-specific needs. It counts entries, not their size: see
     * {@link #STRUTS_OGNL_EXPRESSION_CACHE_MAX_KEY_LENGTH} for the length of each cached expression.
     *
     * @since 6.0.0
     */
    public static final String STRUTS_OGNL_EXPRESSION_CACHE_MAXSIZE = "struts.ognl.expressionCacheMaxSize";

    /**
     * The maximum length of an OGNL expression, the key of the expression cache, that is stored in the cache. A longer
     * expression is parsed each time it is evaluated, without being cached. An empty value removes the limit.
     *
     * @since 7.6.0
     */
    public static final String STRUTS_OGNL_EXPRESSION_CACHE_MAX_KEY_LENGTH = "struts.ognl.expressionCacheMaxKeyLength";

    /**
     * Specifies the type of cache to use for the localized-text provider caches. Valid values defined in
     * {@link org.apache.struts2.ognl.OgnlCacheFactory.CacheType}.
     *
     * @since 7.3.0
     */
    public static final String STRUTS_I18N_CACHE_TYPE = "struts.i18n.cacheType";

    /**
     * Specifies the maximum size of each localized-text provider cache. Configure based on the cache type
     * chosen and application-specific needs.
     *
     * @since 7.3.0
     */
    public static final String STRUTS_I18N_CACHE_MAXSIZE = "struts.i18n.cacheMaxSize";

    /**
     * Specifies the type of cache to use for proxy detection. Valid values defined in
     * {@link org.apache.struts2.ognl.OgnlCacheFactory.CacheType}.
     *
     * @since 7.2.0
     */
    public static final String STRUTS_PROXY_CACHE_TYPE = "struts.proxy.cacheType";

    /**
     * Specifies the maximum cache size for proxy detection caches.
     *
     * @since 7.2.0
     */
    public static final String STRUTS_PROXY_CACHE_MAXSIZE = "struts.proxy.cacheMaxSize";

    /**
     * The {@link org.apache.struts2.ognl.ProxyCacheFactory} implementation class.
     *
     * @since 7.2.0
     */
    public static final String STRUTS_PROXY_CACHE_FACTORY = "struts.proxy.cacheFactory";

    /**
     * The {@link org.apache.struts2.util.ProxyService} implementation class.
     *
     * @since 7.2.0
     */
    public static final String STRUTS_PROXYSERVICE = "struts.proxyService";

    /**
     * The {@link org.apache.struts2.interceptor.parameter.ParameterAuthorizer} implementation class.
     *
     * @since 7.2.0
     */
    public static final String STRUTS_PARAMETER_AUTHORIZER = "struts.parameterAuthorizer";

    /**
     * The {@link org.apache.struts2.interceptor.parameter.ParameterAllowlister} implementation class.
     * Override to provide a custom allowlister for non-OGNL parameter targets.
     *
     * @since 7.2.0
     */
    public static final String STRUTS_PARAMETER_ALLOWLISTER = "struts.parameterAllowlister";

    /**
     * Name of the Struts bean implementing {@link org.apache.struts2.config.ScopedConstantProvider}, selected by
     * {@link org.apache.struts2.config.StrutsBeanSelectionProvider}.
     *
     * @since 7.5.0
     */
    public static final String STRUTS_SCOPED_CONSTANT_PROVIDER = "struts.scopedConstantProvider";

    /**
     * Enables evaluation of OGNL expressions
     *
     * @since 6.0.0
     */
    public static final String STRUTS_OGNL_ENABLE_EVAL_EXPRESSION = "struts.ognl.enableEvalExpression";

    /**
     * The maximum length of an expression (OGNL)
     */
    public static final String STRUTS_OGNL_EXPRESSION_MAX_LENGTH = "struts.ognl.expressionMaxLength";

    /**
     * Parsed OGNL expressions which contain these node types will be blocked
     */
    public static final String STRUTS_OGNL_EXCLUDED_NODE_TYPES = "struts.ognl.excludedNodeTypes";

    /**
     * Disables {@link org.apache.struts2.dispatcher.StrutsRequestWrapper} request attribute value stack lookup (JSTL accessibility)
     */
    public static final String STRUTS_DISABLE_REQUEST_ATTRIBUTE_VALUE_STACK_LOOKUP = "struts.disableRequestAttributeValueStackLookup";

    /**
     * The{@link org.apache.struts2.views.util.UrlHelper} implementation class
     */
    public static final String STRUTS_URL_HELPER = "struts.view.urlHelper";

    /**
     * {@link org.apache.struts2.conversion.impl.XWorkBasicConverter}
     */
    public static final String STRUTS_CONVERTER_COLLECTION = "struts.converter.collection";
    public static final String STRUTS_CONVERTER_ARRAY = "struts.converter.array";
    public static final String STRUTS_CONVERTER_DATE = "struts.converter.date";

    /**
     * When true, {@link org.apache.struts2.conversion.impl.DateConverter} reads the offset of an ISO date-time such as
     * {@code 2026-10-25T05:14:42.000Z}, so {@code Z} means UTC; when false (the default) it is read as server-local time.
     *
     * @since 7.5.0
     */
    public static final String STRUTS_CONVERTER_DATE_ISO_OFFSET_AWARE = "struts.converter.date.isoOffsetAware";

    public static final String STRUTS_CONVERTER_NUMBER = "struts.converter.number";
    public static final String STRUTS_CONVERTER_STRING = "struts.converter.string";

    /**
     * Enable handling exceptions by Dispatcher - true by default
     */
    public static final String STRUTS_HANDLE_EXCEPTION = "struts.handle.exception";

    public static final String STRUTS_CONVERTER_PROPERTIES_PROCESSOR = "struts.converter.properties.processor";
    public static final String STRUTS_CONVERTER_FILE_PROCESSOR = "struts.converter.file.processor";
    public static final String STRUTS_CONVERTER_ANNOTATION_PROCESSOR = "struts.converter.annotation.processor";
    public static final String STRUTS_CONVERTER_CREATOR = "struts.converter.creator";
    public static final String STRUTS_CONVERTER_HOLDER = "struts.converter.holder";
    public static final String STRUTS_CONVERTER_USER_PROPERTIES_PROVIDER = "struts.converter.userPropertiesProvider";

    public static final String STRUTS_EXPRESSION_PARSER = "struts.expression.parser";

    /**
     * The {@link org.apache.struts2.text.template.MessageTemplateParserFactory} implementation
     *
     * @since 7.6.0
     */
    public static final String STRUTS_MESSAGE_TEMPLATE_PARSER_FACTORY = "struts.messageTemplate.parserFactory";

    /**
     * The {@link org.apache.struts2.text.template.MessageTemplateRenderer} implementation
     *
     * @since 7.6.0
     */
    public static final String STRUTS_MESSAGE_TEMPLATE_RENDERER = "struts.messageTemplate.renderer";

    /**
     * Namespace names' whitelist
     */
    public static final String STRUTS_ALLOWED_NAMESPACE_NAMES = "struts.allowed.namespace.names";
    /**
     * Default namespace name, no longer used
     *
     * @deprecated since 7.6.0, a namespace that is not allowed is refused instead of being replaced;
     * {@link #STRUTS_ALLOWED_NAMESPACE_NAMES} alone decides which namespaces are accepted
     */
    @Deprecated(since = "7.6.0", forRemoval = true)
    public static final String STRUTS_DEFAULT_NAMESPACE_NAME = "struts.default.namespace.name";

    /**
     * Action names' whitelist
     */
    public static final String STRUTS_ALLOWED_ACTION_NAMES = "struts.allowed.action.names";

    /**
     * Pattern a request's context path has to match to be used in generated URLs
     *
     * @since 7.6.0
     */
    public static final String STRUTS_ALLOWED_CONTEXT_PATH = "struts.allowed.context.path";
    /**
     * Context path used in generated URLs when the one of the request does not match
     * {@link #STRUTS_ALLOWED_CONTEXT_PATH}; when not set, the context path the application is deployed at is used
     *
     * @since 7.6.0
     */
    public static final String STRUTS_FALLBACK_CONTEXT_PATH = "struts.fallback.context.path";
    /**
     * The {@link org.apache.struts2.url.ContextPathProvider} implementation class
     *
     * @since 7.6.0
     */
    public static final String STRUTS_CONTEXT_PATH_PROVIDER = "struts.contextPathProvider";
    /**
     * The {@link org.apache.struts2.dispatcher.mapper.ActionNameChecker} implementation class
     *
     * @since 7.6.0
     */
    public static final String STRUTS_ACTION_NAME_CHECKER = "struts.actionNameChecker";
    /**
     * Default action name to use when action didn't match the whitelist
     */
    public static final String STRUTS_DEFAULT_ACTION_NAME = "struts.default.action.name";

    /**
     * Method names' whitelist
     */
    public static final String STRUTS_ALLOWED_METHOD_NAMES = "struts.allowed.method.names";
    /**
     * Default method name to use when method didn't match the whitelist
     */
    public static final String STRUTS_DEFAULT_METHOD_NAME = "struts.default.method.name";

    /**
     * Enables action: prefix
     */
    public static final String STRUTS_MAPPER_ACTION_PREFIX_ENABLED = "struts.mapper.action.prefix.enabled";

    public static final String DEFAULT_TEMPLATE_TYPE_CONFIG_KEY = "struts.ui.templateSuffix";

    /**
     * Allows override default DispatcherErrorHandler
     */
    public static final String STRUTS_DISPATCHER_ERROR_HANDLER = "struts.dispatcher.errorHandler";

    /**
     * Comma delimited set of excluded classes which cannot be accessed via OGNL expressions. Matching is done on both target and member classes of OGNL expression. Note that superclasses of listed classes are also used for matching.
     */
    public static final String STRUTS_EXCLUDED_CLASSES = "struts.excludedClasses";
    /**
     * Comma delimited set of RegEx to match against package names of target and member classes of OGNL expressions. If matched, they cannot be accessed.
     */
    public static final String STRUTS_EXCLUDED_PACKAGE_NAME_PATTERNS = "struts.excludedPackageNamePatterns";
    /**
     * Comma delimited set of package names, of which all its classes, and all classes in its subpackages, cannot be accessed via OGNL expressions. Matching is done on both target and member classes of OGNL expression.
     */
    public static final String STRUTS_EXCLUDED_PACKAGE_NAMES = "struts.excludedPackageNames";
    /**
     * Comma delimited set of exempt classes from matching against excludedPackageNames and excludedPackageNamePatterns. As matching for excluded packages is done on both target and member classes of OGNL expression, an exemption must exist for each match.
     */
    public static final String STRUTS_EXCLUDED_PACKAGE_EXEMPT_CLASSES = "struts.excludedPackageExemptClasses";

    /**
     * Comma delimited set of excluded classes and package names which cannot be accessed via expressions in devMode
     */
    public static final String STRUTS_DEV_MODE_EXCLUDED_CLASSES = "struts.devMode.excludedClasses";
    public static final String STRUTS_DEV_MODE_EXCLUDED_PACKAGE_NAME_PATTERNS = "struts.devMode.excludedPackageNamePatterns";
    public static final String STRUTS_DEV_MODE_EXCLUDED_PACKAGE_NAMES = "struts.devMode.excludedPackageNames";
    public static final String STRUTS_DEV_MODE_EXCLUDED_PACKAGE_EXEMPT_CLASSES = "struts.devMode.excludedPackageExemptClasses";

    /**
     * Boolean to enable strict allowlist processing of all OGNL expression calls.
     */
    public static final String STRUTS_ALLOWLIST_ENABLE = "struts.allowlist.enable";
    /**
     * Comma delimited set of allowed classes which CAN be accessed via OGNL expressions. Both target and member classes of OGNL expression must be allowlisted.
     */
    public static final String STRUTS_ALLOWLIST_CLASSES = "struts.allowlist.classes";
    /**
     * Comma delimited set of package names, of which all its classes, and all classes in its subpackages, CAN be accessed via OGNL expressions. Both target and member classes of OGNL expression must be allowlisted.
     */
    public static final String STRUTS_ALLOWLIST_PACKAGE_NAMES = "struts.allowlist.packageNames";

    /**
     * Dedicated services to check if passed string is excluded/accepted
     */
    public static final String STRUTS_EXCLUDED_PATTERNS_CHECKER = "struts.excludedPatterns.checker";
    public static final String STRUTS_ACCEPTED_PATTERNS_CHECKER = "struts.acceptedPatterns.checker";
    public static final String STRUTS_NOT_EXCLUDED_ACCEPTED_PATTERNS_CHECKER = "struts.notExcludedAcceptedPatterns.checker";

    /**
     * Constant is used to override framework's default excluded patterns
     */
    public static final String STRUTS_OVERRIDE_EXCLUDED_PATTERNS = "struts.override.excludedPatterns";
    public static final String STRUTS_OVERRIDE_ACCEPTED_PATTERNS = "struts.override.acceptedPatterns";

    public static final String STRUTS_ADDITIONAL_EXCLUDED_PATTERNS = "struts.additional.excludedPatterns";
    public static final String STRUTS_ADDITIONAL_ACCEPTED_PATTERNS = "struts.additional.acceptedPatterns";

    public static final String STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS = "struts.parameters.requireAnnotations";
    public static final String STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS_TRANSITION = "struts.parameters.requireAnnotations.transitionMode";
    /**
     * Whether {@link org.apache.struts2.interceptor.parameter.StrutsParameter} is also checked on the member OGNL
     * actually resolves while a request parameter, a cookie or an alias is bound, not only on the member the name is
     * predicted to reach. On by default; set to {@code false} to bind without this check. Only has effect when
     * {@link #STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS} is also enabled.
     *
     * @since 7.6.0
     */
    public static final String STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS_RESOLVED_MEMBER = "struts.parameters.requireAnnotations.enforceOnResolvedMember";

    public static final String STRUTS_CONTENT_TYPE_MATCHER = "struts.contentTypeMatcher";

    public static final String STRUTS_SMI_METHOD_REGEX = "struts.strictMethodInvocation.methodRegex";

    public static final String STRUTS_TEXT_PROVIDER = "struts.textProvider";
    public static final String STRUTS_TEXT_PROVIDER_FACTORY = "struts.textProviderFactory";
    public static final String STRUTS_LOCALIZED_TEXT_PROVIDER = "struts.localizedTextProvider";

    public static final String STRUTS_DISALLOW_PROXY_OBJECT_ACCESS = "struts.disallowProxyObjectAccess";
    public static final String STRUTS_DISALLOW_PROXY_MEMBER_ACCESS = "struts.disallowProxyMemberAccess";
    public static final String STRUTS_DISALLOW_DEFAULT_PACKAGE_ACCESS = "struts.disallowDefaultPackageAccess";

    public static final String STRUTS_OGNL_AUTO_GROWTH_COLLECTION_LIMIT = "struts.ognl.autoGrowthCollectionLimit";

    /**
     * See {@link org.apache.struts2.config.impl.AbstractMatcher#appendNamedParameters
     */
    public static final String STRUTS_MATCHER_APPEND_NAMED_PARAMETERS = "struts.matcher.appendNamedParameters";

    public static final String STRUTS_CHAINING_COPY_ERRORS = "struts.chaining.copyErrors";
    public static final String STRUTS_CHAINING_COPY_FIELD_ERRORS = "struts.chaining.copyFieldErrors";
    public static final String STRUTS_CHAINING_COPY_MESSAGES = "struts.chaining.copyMessages";
    public static final String STRUTS_CHAINING_REQUIRE_ANNOTATIONS = "struts.chaining.requireAnnotations";

    /**
     * Maximum number of nested {@code forward} results in one request.
     *
     * @since 7.6.0
     */
    public static final String STRUTS_FORWARD_MAX_DEPTH = "struts.forward.maxDepth";

    public static final String STRUTS_OBJECT_FACTORY_CLASSLOADER = "struts.objectFactory.classloader";

    /**
     * See {@link org.apache.struts2.components.Date#setDateFormatter(DateFormatter)}
     */
    public static final String STRUTS_DATE_FORMATTER = "struts.date.formatter";

    /**
     * See {@link org.apache.struts2.components.Property#setTagEscaper(org.apache.struts2.components.escape.TagEscaper)}
     */
    public static final String STRUTS_TAG_ESCAPER = "struts.tag.escaper";

    public static final String STRUTS_URL_QUERY_STRING_BUILDER = "struts.url.queryStringBuilder";
    public static final String STRUTS_URL_QUERY_STRING_PARSER = "struts.url.queryStringParser";
    public static final String STRUTS_URL_ENCODER = "struts.url.encoder";
    public static final String STRUTS_URL_DECODER = "struts.url.decoder";

    /**
     * A global flag to set property {@link org.apache.struts2.components.Checkbox#setSubmitUnchecked(String)}
     */
    public static final String STRUTS_UI_CHECKBOX_SUBMIT_UNCHECKED = "struts.ui.checkbox.submitUnchecked";

    /**
     * The prefix used for hidden checkbox fields to track unchecked values.
     * Default is "__checkbox_" for backward compatibility.
     * Set to "struts_checkbox_" to avoid HTML validation warnings about double underscores.
     *
     * @since 7.2.0
     */
    public static final String STRUTS_UI_CHECKBOX_HIDDEN_PREFIX = "struts.ui.checkbox.hiddenPrefix";

    /**
     * See {@link org.apache.struts2.interceptor.exec.ExecutorProvider}
     */
    public static final String STRUTS_EXECUTOR_PROVIDER = "struts.executor.provider";

    /**
     * See {@link org.apache.struts2.interceptor.csp.CspNonceReader}
     *
     * @since 6.8.0
     */
    public static final String STRUTS_CSP_NONCE_READER = "struts.csp.nonce.reader";

    /**
     * See {@link org.apache.struts2.interceptor.csp.CspNonceSource}
     *
     * @since 6.8.0
     */
    public static final String STRUTS_CSP_NONCE_SOURCE = "struts.csp.nonce.source";

    /**
     * @deprecated since 7.4.0, use {@link #STRUTS_CSP_NONCE_SOURCE} instead
     */
    @Deprecated(since = "7.4.0", forRemoval = true)
    public static final String STRUTS_CSP_NONCE_SOURCE_LEGACY = "struts.csp.nonceSource";

    /**
     * See {@link org.apache.struts2.action.CspReportAction}
     *
     * @since 7.3.0
     */
    public static final String STRUTS_CSP_REPORT_MAX_SIZE = "struts.csp.report.maxSize";
}
