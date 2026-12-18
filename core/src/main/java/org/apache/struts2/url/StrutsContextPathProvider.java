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
package org.apache.struts2.url;

import javax.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.StrutsConstants;
import com.opensymphony.xwork2.inject.Inject;

import java.util.regex.Pattern;

/**
 * Uses the context path of the request when it matches the allowed pattern. Otherwise the configured fallback is used
 * when there is one, and the context path the application is deployed at when there is none.
 *
 * @since 6.14.0
 */
public class StrutsContextPathProvider implements ContextPathProvider {

    private static final Logger LOG = LogManager.getLogger(StrutsContextPathProvider.class);

    private static final String WARNED_ATTRIBUTE = StrutsContextPathProvider.class.getName() + ".warned";

    private Pattern allowedContextPath = Pattern.compile("[a-zA-Z0-9._/\\-]*");
    private String fallbackContextPath;

    @Inject(value = StrutsConstants.STRUTS_ALLOWED_CONTEXT_PATH, required = false)
    public void setAllowedContextPath(String allowedContextPath) {
        this.allowedContextPath = Pattern.compile(allowedContextPath);
    }

    @Inject(value = StrutsConstants.STRUTS_FALLBACK_CONTEXT_PATH, required = false)
    public void setFallbackContextPath(String fallbackContextPath) {
        this.fallbackContextPath = StringUtils.isBlank(fallbackContextPath)
                ? null
                : StringUtils.stripEnd(fallbackContextPath.trim(), "/");
    }

    @Override
    public String getContextPath(HttpServletRequest request) {
        String requested = StringUtils.defaultString(request.getContextPath());
        if (allowedContextPath.matcher(requested).matches()) {
            return requested;
        }
        String replacement = fallbackContextPath != null ? fallbackContextPath : request.getServletContext().getContextPath();
        warnOnce(request, requested, replacement);
        return replacement;
    }

    private void warnOnce(HttpServletRequest request, String requested, String replacement) {
        if (request.getAttribute(WARNED_ATTRIBUTE) != null) {
            return;
        }
        request.setAttribute(WARNED_ATTRIBUTE, Boolean.TRUE);
        if (LOG.isWarnEnabled()) {
            LOG.warn("Context path [{}] did not match allowed context path {} - using [{}] instead!",
                    StringUtils.normalizeSpace(requested), allowedContextPath, replacement);
        }
    }
}
