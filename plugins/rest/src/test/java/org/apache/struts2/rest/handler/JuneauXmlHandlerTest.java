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

import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.XWorkTestCase;
import org.apache.struts2.mock.MockActionInvocation;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.Writer;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class JuneauXmlHandlerTest extends XWorkTestCase {

    private String xml;
    private JuneauXmlHandler handler;
    private ActionInvocation ai;

    public void setUp() throws Exception {
        super.setUp();
        xml = "<object>" +
            "<name>Jan</name>" +
            "<age>12</age>" +
            "<parents>" +
            "<string>Adam</string>" +
            "<string>Ewa</string>" +
            "</parents>" +
            "</object>";
        handler = new JuneauXmlHandler();
        ai = new MockActionInvocation();
        ActionContext context = ActionContext.of().withLocale(Locale.US);
        ((MockActionInvocation) ai).setInvocationContext(context);
    }

    public void testNullTargetWritesNothing() throws Exception {
        Writer stream = new StringWriter();

        handler.fromObject(ai, null, null, stream);

        assertThat(stream.toString()).isEmpty();
    }

    public void testObjectToXml() throws Exception {
        // given
        SimpleBean obj = new SimpleBean();
        obj.setName("Jan");
        obj.setAge(12L);
        obj.setParents(Arrays.asList("Adam", "Ewa"));

        // when
        Writer stream = new StringWriter();
        handler.fromObject(ai, obj, null, stream);

        // then
        stream.flush();
        assertThat(stream.toString())
            .contains("<object>")
            .contains("<name>Jan</name>")
            .contains("<age>12</age>")
            .contains("<parents><string>Adam</string>")
            .contains("<string>Ewa</string></parents>")
            .contains("</object>");
    }

    public void testXmlToObject() throws Exception {
        // given
        SimpleBean obj = new SimpleBean();

        // when
        Reader in = new StringReader(xml);
        handler.toObject(ai, in, obj);

        // then
        assertNotNull(obj);
        assertEquals("Jan", obj.getName());
        assertEquals(12L, obj.getAge().longValue());
        assertNotNull(obj.getParents());
        assertThat(obj.getParents())
                .hasSize(2)
                .containsExactly("Adam", "Ewa");
    }

    public void testMalformedXmlIsWrappedInIOException() {
        SimpleBean obj = new SimpleBean();
        Reader in = new StringReader("<object><name>unterminated");

        assertThatThrownBy(() -> handler.toObject(ai, in, obj))
                .isInstanceOf(java.io.IOException.class);
    }

    public void testXmlToObjectRejectsBigDecimalOverMaxIntegerDigits() {
        for (String amount : new String[]{"1E100000", "-1E100000"}) {
            assertThatThrownBy(() -> handler.toObject(ai, new StringReader(amountXml(amount)), new AmountBean()))
                    .isInstanceOf(IOException.class)
                    .hasStackTraceContaining("Number has too many integer digits");
        }
    }

    public void testXmlToObjectRejectsBigDecimalOverMaxFractionDigits() {
        for (String amount : new String[]{"1E-100000", "-1E-100000"}) {
            assertThatThrownBy(() -> handler.toObject(ai, new StringReader(amountXml(amount)), new AmountBean()))
                    .isInstanceOf(IOException.class)
                    .hasStackTraceContaining("Number has too many fraction digits");
        }
    }

    public void testXmlToObjectRejectsOverLongNumber() {
        assertThatThrownBy(() -> handler.toObject(ai, new StringReader(amountXml("1".repeat(1001))), new AmountBean()))
                .isInstanceOf(IOException.class)
                .hasStackTraceContaining("Number too long: 1001 characters, the maximum is 1000");
    }

    public void testXmlToObjectAcceptsBigDecimalWithinBound() throws Exception {
        AmountBean bean = new AmountBean();

        handler.toObject(ai, new StringReader(amountXml("12.50")), bean);

        assertThat(bean.getAmount()).isEqualTo(new BigDecimal("12.50"));
    }

    public void testXmlToObjectRejectsOverLongBigInteger() {
        assertThatThrownBy(() -> handler.toObject(ai, new StringReader(countXml("1".repeat(1001))), new AmountBean()))
                .isInstanceOf(IOException.class)
                .hasStackTraceContaining("Number too long: 1001 characters, the maximum is 1000");
    }

    public void testXmlToObjectAcceptsBigIntegerAtMaxLength() throws Exception {
        String count = "1".repeat(1000);
        AmountBean bean = new AmountBean();

        handler.toObject(ai, new StringReader(countXml(count)), bean);

        assertThat(bean.getCount()).isEqualTo(new BigInteger(count));
    }

    private static String amountXml(String amount) {
        return "<object><amount>" + amount + "</amount></object>";
    }

    private static String countXml(String count) {
        return "<object><count>" + count + "</count></object>";
    }
}
