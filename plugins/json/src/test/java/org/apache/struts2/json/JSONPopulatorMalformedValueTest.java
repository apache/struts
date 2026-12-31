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
package org.apache.struts2.json;

import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class JSONPopulatorMalformedValueTest {

    @Test
    public void testNonNumericStringForIntIsRejected() throws Exception {
        assertPopulateFails("intField", "abc");
    }

    @Test
    public void testNonNumericStringForLongIsRejected() throws Exception {
        assertPopulateFails("longField", "12x");
    }

    @Test
    public void testNonNumericStringForByteIsRejected() throws Exception {
        assertPopulateFails("byteField", "999");
    }

    @Test
    public void testNonNumericStringForDoubleIsRejected() throws Exception {
        assertPopulateFails("doubleField", "1.2.3");
    }

    @Test
    public void testUnknownEnumConstantIsRejected() throws Exception {
        assertPopulateFails("enumField", "NoSuchConstant");
    }

    @Test
    public void testNumberForEnumIsRejected() throws Exception {
        assertPopulateFails("enumField", 5L);
    }

    @Test
    public void testArrayForEnumIsRejected() throws Exception {
        assertPopulateFails("enumField", List.of("ValueA"));
    }

    @Test
    public void testNumberForCharIsRejected() throws Exception {
        assertPopulateFails("charField", 5L);
    }

    @Test
    public void testBooleanForIntIsRejected() throws Exception {
        assertPopulateFails("intField", Boolean.TRUE);
    }

    @Test
    public void testNullForPrimitiveCharIsRejected() throws Exception {
        Map<String, Object> elements = new HashMap<>();
        elements.put("charField", null);
        try {
            new JSONPopulator().populateObject(new Bean(), elements);
            fail("JSONException expected for charField");
        } catch (JSONException e) {
            assertEquals("Unable to convert value to char", e.getMessage());
        }
    }

    @Test
    public void testValidValuesAreStillAccepted() throws Exception {
        Bean bean = new Bean();

        new JSONPopulator().populateObject(bean, Map.of("intField", "42", "longField", "43", "enumField", "ValueA"));

        assertEquals(42, bean.getIntField());
        assertEquals(43L, bean.getLongField());
        assertEquals(AnEnum.ValueA, bean.getEnumField());
    }

    private static void assertPopulateFails(String property, Object value) throws Exception {
        try {
            new JSONPopulator().populateObject(new Bean(), Map.of(property, value));
            fail("JSONException expected for " + property);
        } catch (JSONException e) {
            assertTrue(e.getMessage(), e.getMessage().startsWith("Unable to convert value to "));
        }
    }
}
