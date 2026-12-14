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
package org.apache.struts2.rest.handler;

import org.apache.struts2.mock.MockActionInvocation;
import org.junit.Test;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class JacksonJsonHandlerTest {

    @Test
    public void testFromObject() throws IOException {
        Contact contact = new Contact("bob", true, 44);

        StringWriter writer = new StringWriter();
        JacksonJsonHandler handler = new JacksonJsonHandler();
        handler.fromObject(new MockActionInvocation(), contact, "success", writer);
        String data = writer.toString();
        assertTrue(data.startsWith("{"));
        assertTrue(data.contains("\"age\":44"));
        assertTrue(data.contains("\"important\":true"));
        assertTrue(data.contains("\"name\":\"bob\""));
    }

    @Test
    public void testFromObjectArray() throws IOException {
        Contact contact = new Contact("bob", true, 44);

        StringWriter writer = new StringWriter();
        JacksonJsonHandler handler = new JacksonJsonHandler();
        handler.fromObject(new MockActionInvocation(), Arrays.asList(contact), "success", writer);

        String data = writer.toString();
        assertTrue(data.startsWith("[{"));
        assertTrue(data.contains("\"age\":44"));
        assertTrue(data.contains("\"important\":true"));
        assertTrue(data.contains("\"name\":\"bob\""));
    }

    @Test
    public void testToObject() throws IOException {
        Contact contact = new Contact("bob", true, 44);

        Contact target = new Contact();
        StringReader reader = new StringReader("{\"age\":44,\"important\":true,\"name\":\"bob\"}");
        JacksonJsonHandler handler = new JacksonJsonHandler();
        handler.toObject(new MockActionInvocation(), reader, target);
        assertEquals(contact, target);
    }

    @Test
    public void testToObjectList() throws IOException {

        List<Contact> source = new ArrayList<Contact>();
        source.add(new Contact("bob", true, 44));
        source.add(new Contact("john", false, 33));

        List<Contact> target = new ArrayList<Contact>();
        StringReader reader = new StringReader("[{\"age\":44,\"important\":true,\"name\":\"bob\"},{\"age\":33,\"important\":false,\"name\":\"john\"}]");
        JacksonJsonHandler handler = new JacksonJsonHandler();
        handler.toObject(new MockActionInvocation(), reader, target);
        assertEquals(source.size(), target.size());
    }

    @Test
    public void testContentType() throws IOException {
        JacksonJsonHandler handler = new JacksonJsonHandler();
        assertEquals("application/json;charset=ISO-8859-1", handler.getContentType());
    }

    @Test
    public void testDefaultEncoding() throws IOException {
        JacksonJsonHandler handler = new JacksonJsonHandler();
        handler.setDefaultEncoding("UTF-8");
        assertEquals("application/json;charset=UTF-8", handler.getContentType());
    }

    @Test
    public void testToObjectRejectsBigDecimalOverMaxIntegerDigits() {
        JacksonJsonHandler handler = new JacksonJsonHandler();
        for (String body : new String[]{"{\"amount\":1E100000}", "{\"amount\":\"1E100000\"}", "{\"amount\":1e100000}"}) {
            try {
                handler.toObject(new MockActionInvocation(), new StringReader(body), new AmountBean());
                fail("IOException expected for " + body);
            } catch (IOException e) {
                assertTrue(e.getMessage(), e.getMessage().contains("Number has too many integer digits"));
            }
        }
    }

    @Test
    public void testToObjectAcceptsBigDecimalWithinBound() throws IOException {
        JacksonJsonHandler handler = new JacksonJsonHandler();
        AmountBean ordinary = new AmountBean();
        AmountBean smallMagnitude = new AmountBean();

        handler.toObject(new MockActionInvocation(), new StringReader("{\"amount\":12.50}"), ordinary);
        handler.toObject(new MockActionInvocation(), new StringReader("{\"amount\":4.9E-324}"), smallMagnitude);

        assertEquals(new BigDecimal("12.50"), ordinary.getAmount());
        assertEquals(new BigDecimal("4.9E-324"), smallMagnitude.getAmount());
    }

    @Test
    public void testToObjectRejectsBigDecimalOverMaxFractionDigits() {
        JacksonJsonHandler handler = new JacksonJsonHandler();
        for (String body : new String[]{"{\"amount\":1E-100000}", "{\"amount\":\"1E-100000\"}", "{\"amount\":1e-100000}"}) {
            try {
                handler.toObject(new MockActionInvocation(), new StringReader(body), new AmountBean());
                fail("IOException expected for " + body);
            } catch (IOException e) {
                assertTrue(e.getMessage(), e.getMessage().contains("Number has too many fraction digits"));
            }
        }
    }

    @Test
    public void testToObjectRejectsBigDecimalMapKeyOverMaxFractionDigits() {
        JacksonJsonHandler handler = new JacksonJsonHandler();
        try {
            handler.toObject(new MockActionInvocation(), new StringReader("{\"keyed\":{\"1E-100000\":\"x\"}}"), new AmountBean());
            fail("IOException expected");
        } catch (IOException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("Number has too many fraction digits"));
        }
    }

    @Test
    public void testToObjectRejectsBigDecimalMapKeyOverMaxIntegerDigits() {
        JacksonJsonHandler handler = new JacksonJsonHandler();
        try {
            handler.toObject(new MockActionInvocation(), new StringReader("{\"keyed\":{\"1E100000\":\"x\"}}"), new AmountBean());
            fail("IOException expected");
        } catch (IOException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("Number has too many integer digits"));
        }
    }

    @Test
    public void testToObjectAcceptsBigDecimalMapKeyWithinBound() throws IOException {
        JacksonJsonHandler handler = new JacksonJsonHandler();
        AmountBean bean = new AmountBean();

        handler.toObject(new MockActionInvocation(), new StringReader("{\"keyed\":{\"12.50\":\"x\"}}"), bean);

        assertEquals("x", bean.getKeyed().get(new BigDecimal("12.50")));
    }

    @Test
    public void testToObjectRejectsBigIntegerOverMaxLength() {
        JacksonJsonHandler handler = new JacksonJsonHandler();
        String count = "1".repeat(1001);
        for (String body : new String[]{"{\"count\":" + count + "}", "{\"count\":\"" + count + "\"}"}) {
            try {
                handler.toObject(new MockActionInvocation(), new StringReader(body), new AmountBean());
                fail("IOException expected for a " + count.length() + "-digit count");
            } catch (IOException e) {
                assertThat(e).hasStackTraceContaining("Number value length (1001) exceeds the maximum allowed (1000");
            }
        }
    }

    @Test
    public void testToObjectAcceptsBigIntegerAtMaxLength() throws IOException {
        JacksonJsonHandler handler = new JacksonJsonHandler();
        String count = "1".repeat(1000);
        AmountBean fromNumber = new AmountBean();
        AmountBean fromString = new AmountBean();

        handler.toObject(new MockActionInvocation(), new StringReader("{\"count\":" + count + "}"), fromNumber);
        handler.toObject(new MockActionInvocation(), new StringReader("{\"count\":\"" + count + "\"}"), fromString);

        assertEquals(new BigInteger(count), fromNumber.getCount());
        assertEquals(new BigInteger(count), fromString.getCount());
    }
}
