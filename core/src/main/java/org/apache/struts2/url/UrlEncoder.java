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

import java.io.Serializable;
import java.nio.charset.StandardCharsets;

/**
 * URL Encoder used internally by Struts
 * @since Struts 6.1.0
 */
public interface UrlEncoder extends Serializable {

    /**
     * Encodes the input tb be used with URL using the provided encoding
     *
     * @param input String to encode
     * @param encoding encoding to use
     * @return encoded string
     */
    String encode(String input, String encoding);

    /**
     * Encodes the input to be used with URL using default encoding, e.g.: struts.i18n.encoding
     *
     * @param input String to encode
     * @return encoded string
     */
    String encode(String input);

    /**
     * Encodes a single URL path segment: everything but {@code A-Z a-z 0-9 - . _ *} is percent-encoded,
     * including {@code /}, {@code ;} and {@code %}, and a space becomes {@code %20}. The segment is always encoded as
     * UTF-8, whatever the default encoding, because servlet containers decode request paths as UTF-8.
     *
     * @param input path segment to encode, may be {@code null}
     * @return encoded segment, or {@code null} for {@code null} input
     * @since 7.6.0
     */
    default String encodePathSegment(String input) {
        return input == null ? null : encode(input, StandardCharsets.UTF_8.name()).replace("+", "%20");
    }

    /**
     * Encodes a URL fragment (the part after {@code #}): characters outside the RFC 3986 fragment set are
     * percent-encoded, while {@code /}, {@code ?} and existing {@code %XX} sequences are kept.
     *
     * @param input fragment to encode, may be {@code null}
     * @return encoded fragment, or {@code null} for {@code null} input
     * @since 7.6.0
     */
    default String encodeFragment(String input) {
        return UrlPercentEncoding.encodeFragment(input, StandardCharsets.UTF_8);
    }

    /**
     * Percent-encodes only the characters that are never valid in a URL (space, {@code " < > ` { } | \ ^},
     * control and non-ASCII characters); reserved characters and {@code %} are kept, so an absolute or
     * already-encoded URL passes through unchanged.
     *
     * @param input URL to encode, may be {@code null}
     * @return encoded URL, or {@code null} for {@code null} input
     * @since 7.6.0
     */
    default String encodeUrl(String input) {
        return UrlPercentEncoding.encodeInvalid(input, StandardCharsets.UTF_8);
    }

}
