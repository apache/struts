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
package org.apache.struts2.interceptor.csp;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.struts2.inject.Inject;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.action.CspSettingsAware;
import org.apache.struts2.interceptor.csp.CspNonceReader.NonceValue;

import java.security.SecureRandom;
import java.util.Base64;

import static java.lang.String.format;

/**
 * Default implementation of {@link CspSettings}.
 * The default policy implements strict CSP with a nonce based approach and follows the guide:
 * <a href="https://csp.withgoogle.com/docs/index.html">https://csp.withgoogle.com/docs/index.html/</a>
 * You may extend or replace this class if you wish to customize the default policy further, and use your class
 * by setting the {@link CspInterceptor} defaultCspSettingsClassName parameter. Actions that
 * implement the {@link CspSettingsAware} interface will ignore the defaultCspSettingsClassName parameter.
 * <p>
 * This class generates one nonce per request and reuses it for every action that runs in the request, for example an
 * action run by a page with the action tag.
 * </p>
 *
 * @see CspSettings
 * @see CspInterceptor
 */
public class DefaultCspSettings implements CspSettings {

    private static final Logger LOG = LogManager.getLogger(DefaultCspSettings.class);
    private static final String NONCE_KEY = "nonce";
    private static final String REQUEST_NONCE_KEY = "struts.csp.nonce";

    private final SecureRandom sRand = new SecureRandom();

    private String nonceSource;
    private String legacyNonceSource;

    protected String reportUri;
    protected String reportTo;
    // default to reporting mode
    protected String cspHeader = CSP_REPORT_HEADER;

    @Inject(value = StrutsConstants.STRUTS_CSP_NONCE_SOURCE, required = false)
    public void setNonceSource(String nonceSource) {
        this.nonceSource = nonceSource;
    }

    /**
     * @deprecated since 7.4.0, use {@link #setNonceSource(String)} instead
     */
    @Deprecated(since = "7.4.0", forRemoval = true)
    @Inject(value = StrutsConstants.STRUTS_CSP_NONCE_SOURCE_LEGACY, required = false)
    public void setLegacyNonceSource(String legacyNonceSource) {
        this.legacyNonceSource = legacyNonceSource;
    }

    @Override
    public void addCspHeaders(HttpServletRequest request, HttpServletResponse response) {
        CspNonceSource source = CspNonceSource.resolve(nonceSource, legacyNonceSource);
        if (source == CspNonceSource.SESSION) {
            addCspHeadersWithSession(request, response);
        } else if (source == CspNonceSource.REQUEST) {
            addCspHeadersWithRequest(request, response);
        } else {
            LOG.warn("Unknown nonce source: {}, ignoring CSP settings", source);
        }
    }

    private void addCspHeadersWithSession(HttpServletRequest request, HttpServletResponse response) {
        if (isSessionActive(request)) {
            LOG.trace("Session is active, applying CSP settings");
            String nonceValue = getOrGenerateNonceValue(request);
            request.getSession().setAttribute(NONCE_KEY, nonceValue);
            response.setHeader(cspHeader, createPolicyFormat(nonceValue));
        } else {
            LOG.debug("Session is not active, ignoring CSP settings");
        }
    }

    private void addCspHeadersWithRequest(HttpServletRequest request, HttpServletResponse response) {
        String nonceValue = getOrGenerateNonceValue(request);
        request.setAttribute(NONCE_KEY, nonceValue);
        response.setHeader(cspHeader, createPolicyFormat(nonceValue));
    }

    private String getOrGenerateNonceValue(HttpServletRequest request) {
        // a NonceValue and not a String, because StrutsRequestWrapper looks up a missing attribute on the value stack
        if (request.getAttribute(REQUEST_NONCE_KEY) instanceof NonceValue nonce) {
            return nonce.getNonceValue();
        }
        String nonceValue = generateNonceValue();
        request.setAttribute(REQUEST_NONCE_KEY, NonceValue.ofRequest(nonceValue));
        return nonceValue;
    }

    private boolean isSessionActive(HttpServletRequest request) {
        return request.getSession(false) != null;
    }

    private String generateNonceValue() {
        return Base64.getUrlEncoder().encodeToString(getRandomBytes());
    }

    protected String createPolicyFormat(String nonceValue) {
        StringBuilder builder = new StringBuilder()
                .append(OBJECT_SRC)
                .append(format(" '%s'; ", NONE))
                .append(SCRIPT_SRC)
                .append(format(" 'nonce-%s' ", nonceValue))
                .append(format("'%s' ", STRICT_DYNAMIC))
                .append(format("%s %s; ", HTTP, HTTPS))
                .append(BASE_URI)
                .append(format(" '%s'; ", NONE));

        if (reportUri != null) {
            builder
                    .append(REPORT_URI)
                    .append(format(" %s; ", reportUri));
            if (reportTo != null) {
                builder
                        .append(REPORT_TO)
                        .append(format(" %s; ", reportTo));
            }
        }

        return builder.toString();
    }

    private byte[] getRandomBytes() {
        byte[] ret = new byte[NONCE_RANDOM_LENGTH];
        sRand.nextBytes(ret);
        return ret;
    }

    @Override
    public void setEnforcingMode(boolean enforcingMode) {
        if (enforcingMode) {
            cspHeader = CSP_ENFORCE_HEADER;
        }
    }

    @Override
    public void setReportUri(String reportUri) {
        this.reportUri = reportUri;
    }

    @Override
    public void setReportTo(String reportTo) {
        this.reportTo = reportTo;
    }

    @Override
    public String toString() {
        return "DefaultCspSettings{" +
                "reportUri='" + reportUri + '\'' +
                ", reportTo='" + reportTo + '\'' +
                ", cspHeader='" + cspHeader + '\'' +
                '}';
    }

}
