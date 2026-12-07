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

import java.nio.charset.Charset;

/**
 * Percent-encoding tables shared by the {@link UrlEncoder} default methods and {@link StrutsUrlEncoder}.
 */
final class UrlPercentEncoding {

    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    private static final boolean[] FRAGMENT_CHARS = asciiTable(
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~!$&'()*+,;=:@/?");

    private static final boolean[] VALID_URL_CHARS = validUrlChars();

    private UrlPercentEncoding() {
    }

    static String encodeFragment(String input, Charset charset) {
        if (input == null) {
            return null;
        }
        StringBuilder out = new StringBuilder(input.length());
        int i = 0;
        while (i < input.length()) {
            int cp = input.codePointAt(i);
            if (cp == '%' && isHexDigit(input, i + 1) && isHexDigit(input, i + 2)) {
                out.append(input, i, i + 3);
                i += 3;
                continue;
            }
            appendCodePoint(out, cp, FRAGMENT_CHARS, charset);
            i += Character.charCount(cp);
        }
        return out.toString();
    }

    static String encodeInvalid(String input, Charset charset) {
        if (input == null) {
            return null;
        }
        StringBuilder out = new StringBuilder(input.length());
        input.codePoints().forEach(cp -> appendCodePoint(out, cp, VALID_URL_CHARS, charset));
        return out.toString();
    }

    private static void appendCodePoint(StringBuilder out, int cp, boolean[] kept, Charset charset) {
        if (cp < kept.length && kept[cp]) {
            out.append((char) cp);
            return;
        }
        for (byte b : new String(Character.toChars(cp)).getBytes(charset)) {
            out.append('%').append(HEX[(b >> 4) & 0x0F]).append(HEX[b & 0x0F]);
        }
    }

    private static boolean isHexDigit(String input, int index) {
        return index < input.length() && Character.digit(input.charAt(index), 16) >= 0
            && input.charAt(index) < 128;
    }

    private static boolean[] asciiTable(String chars) {
        boolean[] table = new boolean[128];
        chars.chars().forEach(c -> table[c] = true);
        return table;
    }

    private static boolean[] validUrlChars() {
        boolean[] table = new boolean[128];
        for (int c = 0x21; c < 0x7F; c++) {
            table[c] = true;
        }
        "\"<>`{}|\\^".chars().forEach(c -> table[c] = false);
        return table;
    }
}
