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

import org.apache.logging.log4j.Level;
import org.apache.struts2.test.LogCapture;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class StrutsUrlEncoderTest {

    private StrutsUrlEncoder encoder;

    @Test
    public void testEncodeValidIso88591Start() {
        String result = encoder.encode("%xxxx", "ISO-8859-1");
        assertEquals("%25xxxx", result);
    }

    @Test
    public void testEncodeValidIso88591Middle() {
        String result = encoder.encode("xx%xx", "ISO-8859-1");
        assertEquals("xx%25xx", result);
    }

    @Test
    public void testEncodeValidIso88591End() {
        String result = encoder.encode("xxxx%", "ISO-8859-1");
        assertEquals("xxxx%25", result);
    }

    @Test
    public void testEncodeValidUtf8Start() {
        String result = encoder.encode("\u00eaxxxx", "UTF-8");
        assertEquals("%C3%AAxxxx", result);
    }

    @Test
    public void testEncodeValidUtf8Middle() {
        String result = encoder.encode("xx\u00eaxx", "UTF-8");
        assertEquals("xx%C3%AAxx", result);
    }

    @Test
    public void testEncodeValidUtf8End() {
        String result = encoder.encode("xxxx\u00ea", "UTF-8");
        assertEquals("xxxx%C3%AA", result);
    }

    @Test
    public void testEncodePlusCharAsSpace() {
        String result = encoder.encode("a b", "UTF-8");
        assertEquals("a+b", result);
    }

    @Test
    public void testEncodeException() {
        String result = encoder.encode("a b", "UNKNOWN-8");
        assertEquals("a+b", result);
    }

    @Test
    public void unsupportedEncodingEncodesEverythingAndWarnsOnce() {
        try (LogCapture logs = new LogCapture(StrutsUrlEncoder.class)) {
            encoder.setEncoding("UNKNOWN-8");
            for (int i = 0; i < 2; i++) {
                assertEquals("a+b%C3%A9", encoder.encode("a b\u00e9"));
                assertEquals("a%20b%3B%C3%A9", encoder.encodePathSegment("a b;\u00e9"));
                assertEquals("a%20b%C3%A9", encoder.encodeFragment("a b\u00e9"));
                assertEquals("a%20b%C3%A9", encoder.encodeUrl("a b\u00e9"));
            }
            assertEquals(1, logs.messages(Level.WARN).size());
        }
    }

    @Test
    public void illegalEncodingNameFallsBackToUtf8() {
        encoder.setEncoding("not a charset!");
        assertEquals("%C3%A9", encoder.encode("\u00e9"));
    }

    @Test
    public void emptyOrNullEncodingKeepsUtf8WithoutWarning() {
        try (LogCapture logs = new LogCapture(StrutsUrlEncoder.class)) {
            encoder.setEncoding("");
            encoder.setEncoding(null);
            assertEquals("%C3%A9", encoder.encode("\u00e9"));
            assertEquals(0, logs.messages(Level.WARN).size());
        }
    }

    @Test
    public void decodeOnlyEncodingFallsBackToUtf8AndWarnsOnce() {
        try (LogCapture logs = new LogCapture(StrutsUrlEncoder.class)) {
            encoder.setEncoding("ISO-2022-CN");
            assertEquals("%C3%A9", encoder.encode("\u00e9"));
            assertEquals("%C3%A9", encoder.encodeFragment("\u00e9"));
            assertEquals(1, logs.messages(Level.WARN).size());
        }
    }

    @Test
    public void explicitDecodeOnlyEncodingUsesConfiguredCharset() {
        encoder.setEncoding("ISO-8859-1");
        assertEquals("%E9", encoder.encode("\u00e9", "ISO-2022-CN"));
    }

    @Test
    public void validEncodingReplacesEarlierFallback() {
        encoder.setEncoding("UNKNOWN-8");
        encoder.setEncoding("ISO-8859-1");
        assertEquals("%E9", encoder.encode("\u00e9"));
    }

    @Test
    public void explicitUnsupportedEncodingUsesConfiguredCharset() {
        encoder.setEncoding("ISO-8859-1");
        assertEquals("%E9", encoder.encode("\u00e9", "UNKNOWN-8"));
        assertEquals("%E9", encoder.encode("\u00e9", null));
    }

    @Test
    public void survivesSerialization() throws Exception {
        encoder.setEncoding("ISO-8859-1");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(encoder);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            StrutsUrlEncoder copy = (StrutsUrlEncoder) in.readObject();
            assertEquals("%E9", copy.encode("\u00e9"));
        }
    }

    @Test
    public void testSettingEncoding() {
        encoder.setEncoding("ISO-8859-1");
        String result = encoder.encode("%xxxx");
        assertEquals("%25xxxx", result);
    }

    @Test
    public void testEncoding() {
        String result = encoder.encode("\u65b0\u805e");

        assertEquals("%E6%96%B0%E8%81%9E", result);
    }

    @Test
    public void encodeFragmentEncodesInvalidCharacters() {
        assertEquals("a%20b%22x", encoder.encodeFragment("a b\"x"));
    }

    @Test
    public void encodeFragmentKeepsHashRouteAndQuery() {
        assertEquals("/users/1?tab=a", encoder.encodeFragment("/users/1?tab=a"));
    }

    @Test
    public void encodeFragmentKeepsValidPercentEscapes() {
        assertEquals("a%20b", encoder.encodeFragment("a%20b"));
    }

    @Test
    public void encodeFragmentEncodesLonePercent() {
        assertEquals("50%25%25zz", encoder.encodeFragment("50%%zz"));
    }

    @Test
    public void encodeFragmentEncodesHash() {
        assertEquals("a%23b", encoder.encodeFragment("a#b"));
    }

    @Test
    public void encodeFragmentUsesUtf8ByDefault() {
        assertEquals("%C3%A9", encoder.encodeFragment("\u00e9"));
    }

    @Test
    public void encodeFragmentUsesConfiguredEncoding() {
        encoder.setEncoding("ISO-8859-1");
        assertEquals("%E9", encoder.encodeFragment("\u00e9"));
    }

    @Test
    public void encodeUrlKeepsValidAbsoluteUrl() {
        assertEquals("https://example.org/a%20b/c;x=1/d.html",
            encoder.encodeUrl("https://example.org/a%20b/c;x=1/d.html"));
    }

    @Test
    public void encodeUrlEncodesOnlyInvalidCharacters() {
        assertEquals("dir/a%20b%22x%3C%3E%60%7B%7D%7C%5C%5E.html#s",
            encoder.encodeUrl("dir/a b\"x<>`{}|\\^.html#s"));
    }

    @Test
    public void encodeUrlEncodesControlCharacters() {
        assertEquals("a%0Ab%09c%7F", encoder.encodeUrl("a\nb\tc\u007F"));
    }

    @Test
    public void encodePathSegmentMatchesWebJarRules() {
        assertEquals("a%20b%2F%3Bc%25%7E*", encoder.encodePathSegment("a b/;c%~*"));
    }

    @Test
    public void encodePathSegmentAlwaysUsesUtf8() {
        encoder.setEncoding("ISO-8859-2");
        assertEquals("%C3%A9%20x", encoder.encodePathSegment("\u00e9 x"));
        assertEquals("%E9+x", encoder.encode("\u00e9 x"));
    }

    @Test
    public void newMethodsReturnNullForNull() {
        assertNull(encoder.encodeFragment(null));
        assertNull(encoder.encodeUrl(null));
        assertNull(encoder.encodePathSegment(null));
    }

    @Test
    public void thirdPartyEncoderGetsDefaults() {
        UrlEncoder custom = new UrlEncoder() {
            @Override
            public String encode(String input, String encoding) {
                return encoder.encode(input, encoding);
            }

            @Override
            public String encode(String input) {
                return encoder.encode(input);
            }
        };
        assertEquals("a%20b", custom.encodeFragment("a b"));
        assertEquals("a%20b", custom.encodeUrl("a b"));
        assertEquals("a%20b", custom.encodePathSegment("a b"));
    }

    @Before
    public void setUp() throws Exception {
        this.encoder = new StrutsUrlEncoder();
    }

}
