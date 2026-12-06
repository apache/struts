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
package org.apache.struts2.dispatcher.multipart;

import org.apache.struts2.dispatcher.LocalizedMessage;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;
import org.springframework.mock.web.DelegatingServletInputStream;
import org.springframework.mock.web.MockHttpServletRequest;

import javax.servlet.http.HttpServletRequest;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;

public class JakartaStreamMultiPartRequestTest {

    private JakartaStreamMultiPartRequest multiPart;
    private Path tempDir;

    @Before
    public void initialize() {
        multiPart = new JakartaStreamMultiPartRequest();
        tempDir = Paths.get("target", "multi-part-test");
    }

    /**
     * Number of bytes in files greater than 2GB overflow the {@code int} primative.
     * The {@link HttpServletRequest#getContentLength()} returns {@literal -1}
     * when the header is not present or the size is greater than {@link Integer#MAX_VALUE}.
     */
    @Test
    public void unknownContentLength() throws IOException {
        HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        Mockito.when(request.getContentType()).thenReturn("multipart/form-data; charset=utf-8; boundary=__X_BOUNDARY__");
        Mockito.when(request.getMethod()).thenReturn("POST");
        Mockito.when(request.getContentLength()).thenReturn(-1);
        String entity = "\r\n--__X_BOUNDARY__\r\n" +
            "Content-Disposition: form-data; name=\"upload\"; filename=\"test.csv\"\r\n" +
            "Content-Type: text/csv\r\n\r\n1,2\r\n\r\n" +
            "--__X_BOUNDARY__\r\n" +
            "Content-Disposition: form-data; name=\"upload2\"; filename=\"test2.csv\"\r\n" +
            "Content-Type: text/csv\r\n\r\n3,4\r\n\r\n" +
            "--__X_BOUNDARY__--\r\n";
        Mockito.when(request.getInputStream()).thenReturn(new DelegatingServletInputStream(new ByteArrayInputStream(entity.getBytes(StandardCharsets.UTF_8))));
        multiPart.setMaxSize("4");
        multiPart.parse(request, tempDir.toString());
        LocalizedMessage next = multiPart.getErrors().iterator().next();
        Assert.assertEquals(next.getTextKey(), "struts.messages.upload.error.SizeLimitExceededException");
    }

    private static String repeat(char c, int count) {
        char[] chars = new char[count];
        Arrays.fill(chars, c);
        return new String(chars);
    }

    private MockHttpServletRequest formFieldRequest(String name, byte[] value) throws IOException {
        ByteArrayOutputStream content = new ByteArrayOutputStream();
        content.write(("--_boundary_\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        content.write(value);
        content.write("\r\n--_boundary_--\r\n".getBytes(StandardCharsets.UTF_8));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContentType("multipart/form-data; boundary=_boundary_");
        request.setContent(content.toByteArray());
        return request;
    }

    @Test
    public void formFieldOverMaxStringLengthIsRejected() throws IOException {
        multiPart.setMaxSize("2097152");
        multiPart.setMaxStringLength("10");

        multiPart.parse(formFieldRequest("longText", repeat('x', 100_000).getBytes(StandardCharsets.UTF_8)), tempDir.toString());

        Assert.assertNull(multiPart.getParameterValues("longText"));
        Assert.assertEquals(1, multiPart.getErrors().size());
        LocalizedMessage error = multiPart.getErrors().get(0);
        Assert.assertEquals("struts.messages.upload.error.parameter.too.long", error.getTextKey());
        Assert.assertArrayEquals(new Object[]{"longText", 10L, 100_000L}, error.getArgs());
    }

    @Test
    public void formFieldAtMaxStringLengthIsAccepted() throws IOException {
        multiPart.setMaxSize("2097152");
        multiPart.setMaxStringLength("10");

        multiPart.parse(formFieldRequest("text", repeat('x', 10).getBytes(StandardCharsets.UTF_8)), tempDir.toString());

        Assert.assertTrue(multiPart.getErrors().isEmpty());
        Assert.assertArrayEquals(new String[]{repeat('x', 10)}, multiPart.getParameterValues("text"));
    }

    @Test
    public void maxStringLengthCountsBytes() throws IOException {
        multiPart.setMaxSize("2097152");
        multiPart.setMaxStringLength("5");

        // three characters, six bytes in UTF-8
        multiPart.parse(formFieldRequest("text", "\u0105\u0119\u015b".getBytes(StandardCharsets.UTF_8)), tempDir.toString());

        Assert.assertNull(multiPart.getParameterValues("text"));
        Assert.assertEquals(1, multiPart.getErrors().size());
        Assert.assertArrayEquals(new Object[]{"text", 5L, 6L}, multiPart.getErrors().get(0).getArgs());
    }

    @Test
    public void formFieldOneByteOverMaxStringLengthIsRejected() throws IOException {
        multiPart.setMaxSize("2097152");
        multiPart.setMaxStringLength("10");

        multiPart.parse(formFieldRequest("text", repeat('x', 11).getBytes(StandardCharsets.UTF_8)), tempDir.toString());

        Assert.assertNull(multiPart.getParameterValues("text"));
        Assert.assertEquals(1, multiPart.getErrors().size());
        Assert.assertArrayEquals(new Object[]{"text", 10L, 11L}, multiPart.getErrors().get(0).getArgs());
    }

    @Test
    public void negativeMaxStringLengthDisablesTheLimit() throws IOException {
        multiPart.setMaxSize("2097152");
        multiPart.setMaxStringLength("-1");

        multiPart.parse(formFieldRequest("longText", "very long text".getBytes(StandardCharsets.UTF_8)), tempDir.toString());

        Assert.assertTrue(multiPart.getErrors().isEmpty());
        Assert.assertArrayEquals(new String[]{"very long text"}, multiPart.getParameterValues("longText"));
    }

    @Test
    public void fieldIsDecodedWithRequestEncoding() throws IOException {
        Charset latin2 = Charset.forName("ISO-8859-2");
        MockHttpServletRequest request = formFieldRequest("text", "za\u017c\u00f3\u0142\u0107".getBytes(latin2));
        request.setCharacterEncoding(latin2.name());

        multiPart.parse(request, tempDir.toString());

        Assert.assertArrayEquals(new String[]{"za\u017c\u00f3\u0142\u0107"}, multiPart.getParameterValues("text"));
    }

    @Test
    public void fieldFallsBackToDefaultEncoding() throws IOException {
        Charset latin2 = Charset.forName("ISO-8859-2");
        multiPart.setDefaultEncoding(latin2.name());

        multiPart.parse(formFieldRequest("text", "za\u017c\u00f3\u0142\u0107".getBytes(latin2)), tempDir.toString());

        Assert.assertArrayEquals(new String[]{"za\u017c\u00f3\u0142\u0107"}, multiPart.getParameterValues("text"));
    }

    @Test
    public void readFormFieldKeepsAtMostMaxBytes() throws Exception {
        Method readFormField = JakartaStreamMultiPartRequest.class.getDeclaredMethod(
                "readFormField", InputStream.class, ByteArrayOutputStream.class, long.class);
        readFormField.setAccessible(true);
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        InputStream input = new ByteArrayInputStream(repeat('A', 100_000).getBytes(StandardCharsets.UTF_8));

        long size = (long) readFormField.invoke(multiPart, input, result, 10L);

        Assert.assertEquals(100_000L, size);
        Assert.assertEquals(10, result.size());
    }
}
