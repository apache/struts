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
package org.apache.struts2.rest;

import org.apache.struts2.config.ConfigurationManager;
import org.apache.struts2.inject.Inject;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.RequestUtils;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.dispatcher.mapper.ActionMapping;
import org.apache.struts2.dispatcher.mapper.DefaultActionMapper;

import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;

/**
 * <!-- START SNIPPET: description -->
 *
 * This Restful action mapper enforces Ruby-On-Rails Rest-style mappings.  If the method
 * is not specified (via '!', which only has a meaning when
 * <code>struts.enable.DynamicMethodInvocation</code> is enabled), the method is "guessed" at using
 * ReST-style conventions that examine the URL and the HTTP method.  Special care has
 * been given to ensure this mapper works correctly with the codebehind plugin so that
 * XML configuration is unnecessary.
 *
 * <p>
 *   This mapper supports the following parameters:
 * </p>
 * <ul>
 *   <li><code>struts.mapper.idParameterName</code> - If set, this value will be the name
 *       of the parameter under which the id is stored.  The id will then be removed
 *       from the action name.  Whether or not the method is specified, the mapper will
 *       try to truncate the identifier from the url and store it as a parameter.
 *   </li>
 *   <li><code>struts.mapper.indexMethodName</code> - The method name to call for a GET
 *       request with no id parameter. Defaults to 'index'.
 *   </li>
 *   <li><code>struts.mapper.getMethodName</code> - The method name to call for a GET
 *       request with an id parameter. Defaults to 'show'.
 *   </li>
 *   <li><code>struts.mapper.postMethodName</code> - The method name to call for a POST
 *       request with no id parameter. Defaults to 'create'.
 *   </li>
 *   <li><code>struts.mapper.putMethodName</code> - The method name to call for a PUT
 *       request with an id parameter. Defaults to 'update'.
 *   </li>
 *   <li><code>struts.mapper.deleteMethodName</code> - The method name to call for a DELETE
 *       request with an id parameter. Defaults to 'destroy'.
 *   </li>
 *   <li><code>struts.mapper.newMethodName</code> - The method name to call for a GET
 *       request with no id parameter and the 'new' view specified. Defaults to 'editNew'.
 *   </li>
 * </ul>
 * <p>
 * The following URL's will invoke its methods:
 * </p>
 * <ul>
 *  <li><code>GET:    /movies                =&gt; method="index"</code></li>
 *  <li><code>GET:    /movies/Thrillers      =&gt; method="show", id="Thrillers"</code></li>
 *  <li><code>GET:    /movies/Thrillers/edit =&gt; method="edit", id="Thrillers"</code></li>
 *  <li><code>GET:    /movies/new            =&gt; method="editNew"</code></li>
 *  <li><code>POST:   /movies                =&gt; method="create"</code></li>
 *  <li><code>PUT:    /movies/Thrillers      =&gt; method="update", id="Thrillers"</code></li>
 *  <li><code>DELETE: /movies/Thrillers      =&gt; method="destroy", id="Thrillers"</code></li>
 * </ul>
 * <p>
 * A HEAD selects the same method as the matching GET, since HEAD is defined to be identical to GET apart
 * from the response body.
 * </p>
 * <p>
 * The last segment of a <code>name/id/method</code> URL names the method to invoke, as in the
 * <code>/movies/Thrillers/edit</code> form above. The convention methods for POST, PUT and DELETE are an
 * exception: they are only named this way when the request carries the method the table above assigns to
 * them, or is a POST, so that an HTML form can still reach them. <code>GET /movies/Thrillers/destroy</code>
 * is therefore mapped as <code>GET /movies/Thrillers</code> is. When the segment is refused the request is
 * mapped by the table above, so <code>DELETE /movies/Thrillers/update</code> reaches <code>destroy</code>.
 * Methods an application defines itself are not affected.
 * </p>
 * <p>
 * To simulate the HTTP methods PUT and DELETE, since they aren't supported by HTML,
 * the HTTP parameter "_method" will be used.
 * </p>
 * <p>
 * The {@code httpMethod} interceptor checks the actual request method, not {@code _method}.
 * A handler used by a POST form must allow POST, even when {@code _method} routes it to
 * {@code update} or {@code destroy}. {@code @HttpPut} and {@code @HttpDelete} alone require
 * actual PUT and DELETE requests; add {@code @HttpPost} to also accept tunneled POST forms.
 * XML {@code http-method} restrictions must likewise allow the actual request method.
 * {@code @HttpGet} allows GET alone, so a method it annotates rejects a HEAD; add {@code @HttpHead}
 * beside it to accept both.
 * </p>
 * <!-- END SNIPPET: description -->
 */
public class RestActionMapper extends DefaultActionMapper {

    protected static final Logger LOG = LogManager.getLogger(RestActionMapper.class);

    public static final String HTTP_METHOD_PARAM = "_method";

    private static final String GET = "get";
    private static final String POST = "post";
    private static final String PUT = "put";
    private static final String DELETE = "delete";
    private static final String HEAD = "head";
    private static final String OPTIONS = "options";

    private String idParameterName = "id";
    private String indexMethodName = "index";
    private String getMethodName = "show";
    private String postMethodName = "create";
    private String newMethodName = "editNew";
    private String deleteMethodName = "destroy";
    private String putMethodName = "update";
    private String optionsMethodName = "options";
    private String postContinueMethodName = "createContinue";
    private String putContinueMethodName = "updateContinue";
    private boolean allowDynamicMethodCalls = false;

    public RestActionMapper() {
        this.defaultMethodName = indexMethodName;
    }

    public String getIdParameterName() {
        return idParameterName;
    }

    @Inject(required=false,value=StrutsConstants.STRUTS_ID_PARAMETER_NAME)
    public void setIdParameterName(String idParameterName) {
        this.idParameterName = idParameterName;
    }

    @Inject(required = false, value = RestConstants.REST_MAPPER_INDEX_METHOD_NAME)
    public void setIndexMethodName(String indexMethodName) {
        this.indexMethodName = indexMethodName;
    }

    @Inject(required = false, value = RestConstants.REST_MAPPER_GET_METHOD_NAME)
    public void setGetMethodName(String getMethodName) {
        this.getMethodName = getMethodName;
    }

    @Inject(required = false, value = RestConstants.REST_MAPPER_POST_METHOD_NAME)
    public void setPostMethodName(String postMethodName) {
        this.postMethodName = postMethodName;
    }

    /**
     * @deprecated since 7.5.0, has no effect on the mapper: the {@code /edit} form names the method itself and
     * the {@code ;edit} form is no longer recognised. {@code RestWorkflowInterceptor} still reads the setting.
     * To be removed in 8.0.0.
     */
    @Deprecated(since = "7.5.0", forRemoval = true)
    @Inject(required = false, value = RestConstants.REST_MAPPER_EDIT_METHOD_NAME)
    public void setEditMethodName(String editMethodName) {
        // no-op
    }

    @Inject(required = false, value = RestConstants.REST_MAPPER_NEW_METHOD_NAME)
    public void setNewMethodName(String newMethodName) {
        this.newMethodName = newMethodName;
    }

    @Inject(required = false, value = RestConstants.REST_MAPPER_DELETE_METHOD_NAME)
    public void setDeleteMethodName(String deleteMethodName) {
        this.deleteMethodName = deleteMethodName;
    }

    @Inject(required = false, value = RestConstants.REST_MAPPER_PUT_METHOD_NAME)
    public void setPutMethodName(String putMethodName) {
        this.putMethodName = putMethodName;
    }

    @Inject(required = false, value = RestConstants.REST_MAPPER_OPTIONS_METHOD_NAME)
    public void setOptionsMethodName(String optionsMethodName) {
        this.optionsMethodName = optionsMethodName;
    }

    @Inject(required = false, value = RestConstants.REST_MAPPER_POST_CONTINUE_METHOD_NAME)
    public void setPostContinueMethodName(String postContinueMethodName) {
        this.postContinueMethodName = postContinueMethodName;
    }

    @Inject(required = false, value = RestConstants.REST_MAPPER_PUT_CONTINUE_METHOD_NAME)
    public void setPutContinueMethodName(String putContinueMethodName) {
        this.putContinueMethodName = putContinueMethodName;
    }

    @Inject(required = false, value = StrutsConstants.STRUTS_ENABLE_DYNAMIC_METHOD_INVOCATION)
    public void setAllowDynamicMethodCalls(String allowDynamicMethodCalls) {
        this.allowDynamicMethodCalls = "true".equalsIgnoreCase(allowDynamicMethodCalls);
    }

    @Override
    public boolean supportsDeclaredExtensions() {
        return false;
    }

    @Override
    public ActionMapping getMapping(HttpServletRequest request, ConfigurationManager configManager) {
        ActionMapping mapping = new ActionMapping();
        String uri = dropExtension(RequestUtils.getUri(request), mapping);
        if (uri == null) {
            return null;
        }

        parseNameAndNamespace(uri, mapping, configManager);
        if (mapping.getNamespace() == null) {
            return null;
        }

        handleSpecialParameters(request, mapping);
        if (mapping.getName() == null) {
            return null;
        }

        if (allowDynamicMethodCalls) {
            handleDynamicMethodInvocation(mapping);
        }

        String name = mapping.getName();
        if (StringUtils.isNotEmpty(name)) {
            NameAndId nameAndId = takeMethodFromPath(name, mapping, request);
            if (mapping.getMethod() == null) {
                mapping.setMethod(guessMethodFromRequest(nameAndId, request));
            }
            storeIdParameter(nameAndId, mapping);
            mapping.setName(cleanupActionName(nameAndId.actionName()));
        }
        return mapping;
    }

    /**
     * Takes the method off the end of a {@code name/id/method} uri, leaving the {@code name/id} part of it.
     * <p>
     * The segment is consumed whether or not it may name the method, so that the name and the id parse the
     * same way either way; {@link #isPathMethodAllowed} decides only whether it is invoked. A method the
     * request named itself is not overwritten (WW-4589).
     */
    private NameAndId takeMethodFromPath(String name, ActionMapping mapping, HttpServletRequest request) {
        int lastSlash = name.lastIndexOf('/');
        if (lastSlash == -1) {
            return new NameAndId(name, -1, null);
        }
        int idSlash = name.lastIndexOf('/', lastSlash - 1);
        if (idSlash == -1 || mapping.getMethod() != null) {
            return new NameAndId(name, lastSlash, name.substring(lastSlash + 1));
        }

        String pathMethod = name.substring(lastSlash + 1);
        if (isPathMethodAllowed(pathMethod, request)) {
            mapping.setMethod(pathMethod);
        }
        String withoutMethod = name.substring(0, lastSlash);
        return new NameAndId(withoutMethod, idSlash, withoutMethod.substring(idSlash + 1));
    }

    /**
     * Guesses the method from the request method and whether the uri names an id, following the mapping table
     * in the class comment. A HEAD counts as a GET.
     *
     * @return the method to invoke, or {@code null} when the table assigns none to this request
     */
    private String guessMethodFromRequest(NameAndId nameAndId, HttpServletRequest request) {
        if (isOptions(request)) {
            return optionsMethodName;
        } else if (nameAndId.hasNoId()) {
            if (isGet(request)) {
                return indexMethodName;
            } else if (isPost(request)) {
                return isExpectContinue(request) ? postContinueMethodName : postMethodName;
            }
        } else {
            if (isGet(request) && "new".equals(nameAndId.id())) {
                return newMethodName;
            } else if (isDelete(request)) {
                return deleteMethodName;
            } else if (isGet(request)) {
                return getMethodName;
            } else if (isPut(request)) {
                return isExpectContinue(request) ? putContinueMethodName : putMethodName;
            }
        }
        return null;
    }

    /**
     * Stores the id the uri names as a request parameter, so that the action can read it. The {@code new} form
     * names the view to create an item rather than an item, and carries no id.
     */
    private void storeIdParameter(NameAndId nameAndId, ActionMapping mapping) {
        if (nameAndId.id() == null || "new".equals(nameAndId.id())) {
            return;
        }
        if (mapping.getParams() == null) {
            mapping.setParams(new HashMap<>());
        }
        mapping.getParams().put(idParameterName, new String[]{nameAndId.id()});
    }

    /**
     * The {@code name/id} part of a uri, once any method has been taken off the end of it.
     *
     * @param name    the uri with the method taken off, still carrying the id
     * @param idSlash the position in {@code name} of the slash before the id, or {@code -1} when it holds none
     * @param id      the id the uri names, or {@code null} when it holds none
     */
    private record NameAndId(String name, int idSlash, String id) {

        String actionName() {
            return id == null ? name : name.substring(0, idSlash);
        }

        /**
         * Whether the uri names no id, either carrying no id at all or ending in the slash before it.
         */
        boolean hasNoId() {
            return id == null || idSlash == name.length() - 1;
        }
    }

    private void handleDynamicMethodInvocation(ActionMapping mapping) {
        String name = mapping.getName();
        int exclamation = name.lastIndexOf("!");
        if (exclamation != -1) {
            String actionName = name.substring(0, exclamation);
            String actionMethod = name.substring(exclamation + 1);

            mapping.setName(actionName);
            mapping.setMethod(cleanupMethodName(actionMethod));
        }
    }

    /**
     * Parses the name and namespace from the uri, leaves the mapping untouched when the namespace is not allowed.
     * <p>
     * Unlike {@link DefaultActionMapper}, the name keeps its slashes and is not checked against the allowed
     * action names here: {@link #getMapping} reads the id and the method out of those slashes first, and checks
     * what is left of the name once they are off it.
     *
     * @param uri           The uri
     * @param mapping       The action mapping to populate
     * @param configManager configuration manager
     */
    @Override
    protected void parseNameAndNamespace(String uri, ActionMapping mapping, ConfigurationManager configManager) {
        String namespace, name;
        int lastSlash = uri.lastIndexOf('/');
        if (lastSlash == -1) {
            namespace = "";
            name = uri;
        } else if (lastSlash == 0) {
            // ww-1046, assume it is the root namespace, it will fallback to
            // default
            // namespace anyway if not found in root namespace.
            namespace = "/";
            name = uri.substring(lastSlash + 1);
        } else {
            String prefix = uri.substring(0, lastSlash);
            namespace = longestDeclaredNamespace(prefix, configManager);
            // must be read before the root namespace is selected below, as that selection is relative to ""
            name = uri.substring(namespace.length() + 1);
            // WW-5688, WW-2461: an id-bearing uri has to land in the same namespace as the one without an id
            if (namespace.isEmpty() && declaresRootNamespace(configManager)) {
                namespace = "/";
            }
        }

        String allowedNamespace = cleanupNamespaceName(namespace);
        if (allowedNamespace == null) {
            return;
        }
        mapping.setNamespace(allowedNamespace);
        mapping.setName(name);
    }

    protected boolean isGet(HttpServletRequest request) {
        return GET.equalsIgnoreCase(request.getMethod()) || HEAD.equalsIgnoreCase(request.getMethod());
    }

    protected boolean isPost(HttpServletRequest request) {
        return POST.equalsIgnoreCase(request.getMethod());
    }

    protected boolean isPut(HttpServletRequest request) {
        return PUT.equalsIgnoreCase(request.getMethod()) || isPost(request) && PUT.equalsIgnoreCase(request.getParameter(HTTP_METHOD_PARAM));
    }

    protected boolean isDelete(HttpServletRequest request) {
        return DELETE.equalsIgnoreCase(request.getMethod()) || isPost(request) && DELETE.equalsIgnoreCase(request.getParameter(HTTP_METHOD_PARAM));
    }

    /**
     * Whether a method named by the last segment of a {@code name/id/method} URL may be invoked for this request.
     * <p>
     * The convention methods for POST, PUT and DELETE are only named when the request carries the method the
     * mapping table assigns to them, so that a GET or a HEAD cannot reach them through the path form. A POST is
     * accepted for all three, because an HTML form can send no other method and posting to the path form without
     * the {@code _method} override is an established way to reach them; a POST carrying the override counts as
     * the overridden method, as it does everywhere else in this mapper. Every other name, including {@code edit}
     * and the methods an application defines itself, is unaffected.
     *
     * @since 7.6.0
     */
    protected boolean isPathMethodAllowed(String method, HttpServletRequest request) {
        if (method.equals(postMethodName) || method.equals(postContinueMethodName)) {
            return isPost(request);
        }
        if (method.equals(putMethodName) || method.equals(putContinueMethodName)) {
            return isPut(request) || isPost(request);
        }
        if (method.equals(deleteMethodName)) {
            return isDelete(request) || isPost(request);
        }
        return true;
    }

    protected boolean isOptions(HttpServletRequest request) {
        return OPTIONS.equalsIgnoreCase(request.getMethod());
    }

    protected boolean isExpectContinue(HttpServletRequest request) {
    	String expect = request.getHeader("Expect");
    	return (expect != null && expect.toLowerCase().contains("100-continue"));
    }

}
