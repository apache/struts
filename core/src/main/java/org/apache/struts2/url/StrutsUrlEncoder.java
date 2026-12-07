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

import org.apache.struts2.inject.Inject;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.StrutsConstants;

import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

public class StrutsUrlEncoder implements UrlEncoder {

    private static final Logger LOG = LogManager.getLogger(StrutsUrlEncoder.class);

    private String charsetName = StandardCharsets.UTF_8.name();

    @Inject(value = StrutsConstants.STRUTS_I18N_ENCODING, required = false)
    public void setEncoding(String encoding) {
        LOG.debug("Using default encoding: {}", encoding);
        if (StringUtils.isNotEmpty(encoding)) {
            charsetName = encodingCharset(encoding).orElseGet(() -> {
                LOG.warn("Unsupported encoding '{}', using UTF-8 to encode URLs", encoding);
                return StandardCharsets.UTF_8;
            }).name();
        }
    }

    @Override
    public String encode(String input, String encoding) {
        Charset charset = encodingCharset(encoding).orElseGet(() -> {
            Charset fallback = charset();
            LOG.warn("Unsupported encoding '{}', using {} to encode URL", encoding, fallback.name());
            return fallback;
        });
        return URLEncoder.encode(input, charset);
    }

    @Override
    public String encode(String input) {
        return URLEncoder.encode(input, charset());
    }

    @Override
    public String encodeFragment(String input) {
        return UrlPercentEncoding.encodeFragment(input, charset());
    }

    @Override
    public String encodeUrl(String input) {
        return UrlPercentEncoding.encodeInvalid(input, charset());
    }

    private Charset charset() {
        return Charset.forName(charsetName);
    }

    private static Optional<Charset> encodingCharset(String name) {
        try {
            return Optional.of(Charset.forName(name)).filter(Charset::canEncode);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
