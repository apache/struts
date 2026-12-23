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
package org.apache.struts2.conversion.impl;

import org.apache.struts2.ActionContext;
import org.apache.struts2.FileManager;
import org.apache.struts2.ModelDrivenAction;
import org.apache.struts2.SimpleAction;
import org.apache.struts2.text.LocalizedTextProvider;
import org.apache.struts2.text.StubTextProvider;
import org.apache.struts2.StubValueStack;
import org.apache.struts2.TestBean;
import org.apache.struts2.text.TextProvider;
import org.apache.struts2.XWorkTestCase;
import org.apache.struts2.ognl.OgnlValueStack;
import org.apache.struts2.test.ModelDrivenAction2;
import org.apache.struts2.test.User;
import org.apache.struts2.util.Bar;
import org.apache.struts2.util.Cat;
import org.apache.struts2.util.CompoundRoot;
import org.apache.struts2.util.Foo;
import org.apache.struts2.util.FurColor;
import org.apache.struts2.util.ValueStack;
import org.apache.struts2.util.reflection.ReflectionContextState;
import ognl.OgnlRuntime;
import org.apache.struts2.conversion.ConversionAnnotationProcessor;
import org.apache.struts2.conversion.TypeConverter;
import org.apache.struts2.conversion.TypeConverterHolder;
import org.apache.struts2.conversion.StrutsTypeConverterHolder;
import org.apache.struts2.conversion.annotations.ConversionRule;
import org.apache.struts2.conversion.annotations.ConversionType;
import org.apache.struts2.util.ApplicationScopedWithoutKeyConversionAction;
import org.apache.struts2.util.BareKeyConversionAction;
import org.apache.struts2.util.CollidingKeyConversionAction;
import org.apache.struts2.util.EmptyKeyConversionAction;
import org.apache.struts2.util.ExplicitKeyConversionAction;
import org.apache.struts2.util.FieldConversionAction;
import org.apache.struts2.util.InheritedMethodConversionSubAction;
import org.apache.struts2.util.PropertiesCollisionSubAction;
import org.apache.struts2.util.ClassLoaderUtil;
import org.apache.struts2.util.MyBean;
import org.apache.struts2.util.MyBeanAction;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.URL;
import java.sql.Timestamp;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertArrayEquals;

import java.time.format.DateTimeFormatter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Date;
import java.util.Set;

public class XWorkConverterTest extends XWorkTestCase {

    private Map<String, Object> context;
    private XWorkConverter converter;
    private OgnlValueStack stack;

    public void testArrayToNumberConversion() {
        String[] value = new String[]{"12345"};
        assertEquals(12345, converter.convertValue(context, null, null, null, value, Integer.class));
        assertEquals(12345L, converter.convertValue(context, null, null, null, value, Long.class));
        value[0] = "123.45";
        assertEquals(123.45f, converter.convertValue(context, null, null, null, value, Float.class));
        assertEquals(123.45, converter.convertValue(context, null, null, null, value, Double.class));
        value[0] = "1234567890123456789012345678901234567890";
        assertEquals(new BigInteger(value[0]), converter.convertValue(context, null, null, null, value, BigInteger.class));
        value[0] = "1234567890123456789.012345678901234567890";
        assertEquals(new BigDecimal(value[0]), converter.convertValue(context, null, null, null, value, BigDecimal.class));
    }

    public void testDateConversion() throws ParseException {
        java.sql.Date sqlDate = new java.sql.Date(System.currentTimeMillis());
        assertEquals(sqlDate, converter.convertValue(context, null, null, null, sqlDate, Date.class));

        SimpleDateFormat format = new SimpleDateFormat("MM/dd/yyyy hh:mm:ss");
        Date date = format.parse("01/10/2001 00:00:00");

        SimpleDateFormat formatt = new SimpleDateFormat("hh:mm:ss");
        java.sql.Time datet = new java.sql.Time(formatt.parse("10:11:12").getTime());

        String dateStr = (String) converter.convertValue(context, null, null, null, date, String.class);
        String datetStr = (String) converter.convertValue(context, null, null, null, datet, String.class);

        Date date2 = (Date) converter.convertValue(context, null, null, null, dateStr, Date.class);
        assertEquals(date, date2);
        java.sql.Date date3 = (java.sql.Date) converter.convertValue(context, null, null, null, dateStr, java.sql.Date.class);
        assertEquals(date, date3);
        java.sql.Timestamp ts = (java.sql.Timestamp) converter.convertValue(context, null, null, null, dateStr, java.sql.Timestamp.class);
        assertEquals(date, ts);
        java.sql.Time time1 = (java.sql.Time) converter.convertValue(context, null, null, null, datetStr, java.sql.Time.class);
        assertEquals(datet, time1);

        Date dateWithTime = format.parse("01/10/2001 01:02:03");
        Date dateRfc3339 = (Date) converter.convertValue(context, null, null, null, "2001-01-10T01:02:03", Date.class);
        assertEquals(dateWithTime, dateRfc3339);

        Date dateRfc3339DateOnly = (Date) converter.convertValue(context, null, null, null, "2001-01-10", Date.class);
        assertEquals(date, dateRfc3339DateOnly);

        // java.time library tests
        DateTimeFormatter formatterDate = DateTimeFormatter.ofPattern("MM/dd/yyyy");
        LocalDate localDate = LocalDate.parse("01/10/2001", formatterDate);

        DateTimeFormatter formatterDateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
        LocalDateTime localDateTime = LocalDateTime.parse("2001-01-10T10:11:12", formatterDateTime);

        DateTimeFormatter formatterTime = DateTimeFormatter.ofPattern("HH:mm:ss");
        LocalTime localTime = LocalTime.parse("10:11:12", formatterTime);

        DateTimeFormatter formatterOffsetDateTime = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
        OffsetDateTime offsetDateTime = OffsetDateTime.parse("2001-01-10T10:11:12+05:00", formatterOffsetDateTime);

        String localDateStr = (String) converter.convertValue(context, null, null, null, localDate, String.class);
        String localDateTimeStr = (String) converter.convertValue(context, null, null, null, localDateTime, String.class);
        String localTimeStr = (String) converter.convertValue(context, null, null, null, localTime, String.class);
        String offsetDateTimeStr = (String) converter.convertValue(context, null, null, null, offsetDateTime, String.class);

        LocalDate localDate2 = (LocalDate) converter.convertValue(context, null, null, null, localDateStr, LocalDate.class);
        assertEquals(localDate, localDate2);

        LocalDateTime localDateTime2 = (LocalDateTime) converter.convertValue(context, null, null, null, localDateTimeStr, LocalDateTime.class);
        assertEquals(localDateTime, localDateTime2);

        LocalTime localTime2 = (LocalTime) converter.convertValue(context, null, null, null, localTimeStr, LocalTime.class);
        assertEquals(localTime, localTime2);

        OffsetDateTime offsetDateTime2 = (OffsetDateTime) converter.convertValue(context, null, null, null, offsetDateTimeStr, OffsetDateTime.class);
        assertEquals(offsetDateTime, offsetDateTime2);
    }

    public void testDateConversionWithDefault() throws ParseException {
        Map<String, String> lookupMap = new HashMap<>();
        TextProvider tp = new StubTextProvider(lookupMap);
        StubValueStack valueStack = new StubValueStack();
        valueStack.push(tp);
        context.put(ValueStack.VALUE_STACK, valueStack);

        String dateToFormat = "2017---06--15";
        Object unparseableDate = converter.convertValue(context, null, null, null, dateToFormat, Date.class);
        assertEquals(unparseableDate, TypeConverter.NO_CONVERSION_POSSIBLE);

        lookupMap.put(org.apache.struts2.components.Date.DATETAG_PROPERTY, "yyyy---MM--dd");

        SimpleDateFormat format = new SimpleDateFormat("yyyy---MM--dd");
        Date expectedDate = format.parse(dateToFormat);
        Object parseableDate = converter.convertValue(context, null, null, null, dateToFormat, Date.class);
        assertEquals(expectedDate, parseableDate);

        Object standardDate = converter.convertValue(context, null, null, null, "2017-06-15", Date.class);
        assertEquals(expectedDate, standardDate);

    }

    public void testFieldErrorMessageAddedForComplexProperty() {
        SimpleAction action = new SimpleAction();
        action.setBean(new TestBean());

        stack.push(action);

        Map<String, Object> ognlStackContext = stack.getContext();
        ognlStackContext.put(XWorkConverter.REPORT_CONVERSION_ERRORS, Boolean.TRUE);
        ognlStackContext.put(XWorkConverter.CONVERSION_PROPERTY_FULLNAME, "bean.birth");

        String[] value = new String[]{"invalid date"};
        assertEquals("Conversion should have failed.", OgnlRuntime.NoConversionPossible, converter.convertValue(ognlStackContext, action.getBean(), null, "birth", value, Date.class));
        stack.pop();

        Map<String, ConversionData> conversionErrors = stack.getActionContext().getConversionErrors();
        assertNotNull(conversionErrors);
        assertEquals(1, conversionErrors.size());
        assertEquals(value, conversionErrors.get("bean.birth").getValue());
    }

    public void testFieldErrorMessageAddedWhenConversionFails() {
        SimpleAction action = new SimpleAction();
        action.setDate(null);

        stack.push(action);

        Map<String, Object> ognlStackContext = stack.getContext();
        ognlStackContext.put(XWorkConverter.REPORT_CONVERSION_ERRORS, Boolean.TRUE);

        String[] value = new String[]{"invalid date"};
        assertEquals("Conversion should have failed.", OgnlRuntime.NoConversionPossible, converter.convertValue(ognlStackContext, action, null, "date", value, Date.class));
        stack.pop();

        Map<String, ConversionData> conversionErrors = ActionContext.of(ognlStackContext).getConversionErrors();
        assertNotNull(conversionErrors);
        assertEquals(1, conversionErrors.size());
        assertNotNull(conversionErrors.get("date"));
        assertEquals(value, conversionErrors.get("date").getValue());
    }

    public void testFieldErrorMessageAddedWhenNumberIsTooLong() {
        SimpleAction action = new SimpleAction();
        stack.push(action);

        Map<String, Object> ognlStackContext = stack.getContext();
        ognlStackContext.put(XWorkConverter.REPORT_CONVERSION_ERRORS, Boolean.TRUE);

        String[] value = new String[]{"1".repeat(1001)};
        assertEquals("Conversion should have failed.", OgnlRuntime.NoConversionPossible, converter.convertValue(ognlStackContext, action, null, "amount", value, BigDecimal.class));
        stack.pop();

        Map<String, ConversionData> conversionErrors = ActionContext.of(ognlStackContext).getConversionErrors();
        assertEquals(1, conversionErrors.size());
        assertEquals(value, conversionErrors.get("amount").getValue());
    }

    public void testSurroundingWhitespaceIsNotCountedAgainstMaxNumberLength() {
        String digits = "0".repeat(659) + "1." + "1".repeat(339);

        assertEquals(new BigDecimal(digits), converter.convertValue(context, null, null, null, new String[]{"  " + digits + "  "}, BigDecimal.class));
    }

    public void testFieldErrorMessageAddedWhenConversionFailsOnModelDriven() {
        ModelDrivenAction action = new ModelDrivenAction();
        stack.push(action);
        stack.push(action.getModel());

        Map<String, Object> ognlStackContext = stack.getContext();
        ognlStackContext.put(XWorkConverter.REPORT_CONVERSION_ERRORS, Boolean.TRUE);

        String[] value = new String[]{"invalid date"};
        assertEquals("Conversion should have failed.", OgnlRuntime.NoConversionPossible, converter.convertValue(ognlStackContext, action, null, "birth", value, Date.class));
        stack.pop();
        stack.pop();

        Map<String, ConversionData> conversionErrors = ActionContext.of(ognlStackContext).getConversionErrors();
        assertNotNull(conversionErrors);
        assertEquals(1, conversionErrors.size());
        assertNotNull(conversionErrors.get("birth"));
        assertEquals(value, conversionErrors.get("birth").getValue());
    }

    public void testDateStrictConversion() throws Exception {
        // see XW-341
        String dateStr = "13/01/2005"; // us date format is used in context
        Object res = converter.convertValue(context, null, null, null, dateStr, Date.class);
        assertEquals(res, OgnlRuntime.NoConversionPossible);

        dateStr = "02/30/2005"; // us date format is used in context
        res = converter.convertValue(context, null, null, null, dateStr, Date.class);
        assertEquals(res, OgnlRuntime.NoConversionPossible);

        // and test a date that is passable
        SimpleDateFormat format = new SimpleDateFormat("MM/dd/yyyy");
        dateStr = "12/31/2005"; // us date format
        res = converter.convertValue(context, null, null, null, dateStr, Date.class);
        Date date = format.parse(dateStr);
        assertNotSame(res, OgnlRuntime.NoConversionPossible);
        assertEquals(date, res);
    }


    public void testFindConversionErrorMessage() {
        ModelDrivenAction action = new ModelDrivenAction();
        container.inject(action);

        stack.push(action);
        stack.push(action.getModel());

        String message = XWorkConverter.getConversionErrorMessage("birth", Integer.class, stack);
        assertNotNull(message);
        assertEquals("Invalid date for birth.", message);

        message = XWorkConverter.getConversionErrorMessage("foo", Integer.class, stack);
        assertNotNull(message);
        assertEquals("Invalid field value for field \"foo\".", message);
    }

    public void testFindConversionMappingForInterface() {
        ModelDrivenAction2 action = new ModelDrivenAction2();
        stack.push(action);
        stack.push(action.getModel());

        Map<String, Object> ognlStackContext = stack.getContext();
        ognlStackContext.put(XWorkConverter.REPORT_CONVERSION_ERRORS, Boolean.TRUE);

        String value = "asdf:123";
        Object o = converter.convertValue(ognlStackContext, action.getModel(), null, "barObj", value, Bar.class);
        assertNotNull(o);
        assertTrue(o instanceof Bar);

        Bar b = (Bar) o;
        assertEquals(value, b.getTitle() + ":" + b.getSomethingElse());
    }

    public void testDefaultFieldConversionErrorMessage() {
        SimpleAction action = new SimpleAction();
        container.inject(action);

        stack.push(action);

        String message = XWorkConverter.getConversionErrorMessage("baz", int.class, stack);
        assertNotNull(message);
        assertEquals("Invalid field value for field \"baz\".", message);
    }

    public void testCustomFieldConversionErrorMessage() {
        SimpleAction action = new SimpleAction();
        container.inject(action);

        stack.push(action);

        String message = XWorkConverter.getConversionErrorMessage("foo", int.class, stack);
        assertNotNull(message);
        assertEquals("Custom error message for foo.", message);
    }

    public void testCustomPrimitiveConversionErrorMessage() {
        SimpleAction action = new SimpleAction();
        container.inject(action);

        stack.push(action);

        String message = XWorkConverter.getConversionErrorMessage("percentage", double.class, stack);
        assertNotNull(message);
        assertEquals("Custom error message for double.", message);
    }

    public void testCustomClassConversionErrorMessage() {
        SimpleAction action = new SimpleAction();
        container.inject(action);

        stack.push(action);

        String message = XWorkConverter.getConversionErrorMessage("date", Date.class, stack);
        assertNotNull(message);
        assertEquals("Custom error message for java.util.Date.", message);
    }

    public void testDefaultIndexedConversionErrorMessage() {
        SimpleAction action = new SimpleAction();
        container.inject(action);

        stack.push(action);

        String message = XWorkConverter.getConversionErrorMessage("beanList[0].name", String.class, stack);
        assertNotNull(message);
        assertEquals("Invalid field value for field \"beanList[0].name\".", message);
    }

    public void testCustomIndexedFieldConversionErrorMessage() {
        SimpleAction action = new SimpleAction();
        container.inject(action);

        stack.push(action);

        String message = XWorkConverter.getConversionErrorMessage("beanList[0].count", int.class, stack);
        assertNotNull(message);
        assertEquals("Custom error message for beanList.count.", message);
    }

    public void testCustomIndexedClassConversionErrorMessage() {
        SimpleAction action = new SimpleAction();
        container.inject(action);

        stack.push(action);

        String message = XWorkConverter.getConversionErrorMessage("beanList[0].birth", Date.class, stack);
        assertNotNull(message);
        assertEquals("Custom error message for java.util.Date.", message);
    }

    public void testCustomConversionErrorMessageForFieldWithQuotedKey() {
        stack.push(new StubTextProvider(Map.of("invalid.fieldvalue.quantities['blue-pens']", "Not a number of pens.")));

        String message = XWorkConverter.getConversionErrorMessage("quantities['blue-pens']", Integer.class, stack);

        assertEquals("Not a number of pens.", message);
    }

    public void testCustomClassConversionErrorMessageForFieldWithQuotedKey() {
        stack.push(new StubTextProvider(Map.of("invalid.fieldvalue.java.lang.Integer", "Not a number.")));

        String message = XWorkConverter.getConversionErrorMessage("quantities['blue-pens']", Integer.class, stack);

        assertEquals("Not a number.", message);
    }

    public void testDefaultConversionErrorMessageForFieldWithQuotedKey() {
        stack.push(new StubTextProvider(Map.of()));

        String message = XWorkConverter.getConversionErrorMessage("quantities['blue-pens']", Integer.class, stack);

        assertEquals("Invalid field value for field \"quantities['blue-pens']\".", message);
    }

    public void testConversionErrorMessageComesFromFirstTextProviderOnTheStack() {
        stack.push(new StubTextProvider(Map.of("invalid.fieldvalue.count", "Lower message.")));
        stack.push(new StubTextProvider(Map.of("invalid.fieldvalue.count", "Upper message.")));
        stack.push(new TestBean());

        String message = XWorkConverter.getConversionErrorMessage("count", int.class, stack);

        assertEquals("Upper message.", message);
    }

    public void testDefaultConversionErrorMessageWhenNoActionProvidesTexts() {
        stack.push(new TestBean());

        String message = XWorkConverter.getConversionErrorMessage("count", int.class, stack);

        assertEquals("Invalid field value for field \"count\".", message);
    }

    public void testDefaultConversionErrorMessageForFieldWithQuotedKeyWhenNoActionProvidesTexts() {
        stack.push(new TestBean());

        String message = XWorkConverter.getConversionErrorMessage("quantities['blue-pens']", Integer.class, stack);

        assertEquals("Invalid field value for field \"quantities['blue-pens']\".", message);
    }

    public void testIndexedConversionErrorMessageIsFormattedOnce() {
        SimpleAction action = new SimpleAction();
        container.inject(action);

        stack.push(action);

        String message = XWorkConverter.getConversionErrorMessage("beanList[0].title", String.class, stack);

        assertEquals("Can't read the title in row 1.", message);
    }

    public void testIndexedConversionErrorMessageIsFormattedOnceWhenNoActionProvidesTexts() {
        container.getInstance(LocalizedTextProvider.class).addDefaultResourceBundle("org/apache/struts2/SimpleAction");
        stack.push(new TestBean());

        String message = XWorkConverter.getConversionErrorMessage("beanList[0].title", String.class, stack);

        assertEquals("Can't read the title in row 1.", message);
    }

    public void testDefaultConversionErrorMessageWhenTextProviderAnswersWithTheKey() {
        stack.push(new StubTextProvider(Map.of()) {
            @Override
            public String getText(String key, String defaultValue, List<?> args, ValueStack stack) {
                return key;
            }
        });

        String message = XWorkConverter.getConversionErrorMessage("count", int.class, stack);

        assertEquals("Invalid field value for field \"count\".", message);
    }

    public void testLocalizedDateConversion() {
        Date date = new Date(System.currentTimeMillis());
        Locale locale = Locale.GERMANY;
        DateFormat df = DateFormat.getDateInstance(DateFormat.SHORT, locale);
        String dateString = df.format(date);
        context = ActionContext.of(context).withLocale(locale).getContextMap();

        assertEquals(dateString, converter.convertValue(context, null, null, null, date, String.class));
    }

    public void testStringToIntConversions() {
        SimpleAction action = new SimpleAction();
        action.setBean(new TestBean());

        stack.push(action);

        Map<String, Object> ognlStackContext = stack.getContext();
        ognlStackContext.put(XWorkConverter.REPORT_CONVERSION_ERRORS, Boolean.TRUE);

        assertEquals("Conversion should have failed.", OgnlRuntime.NoConversionPossible, converter.convertValue(ognlStackContext, action.getBean(), null, "count", "111.1", int.class));
        stack.pop();

        Map<String, ConversionData> conversionErrors = stack.getActionContext().getConversionErrors();
        assertNotNull(conversionErrors);
        assertEquals(1, conversionErrors.size());
    }

    public void testStringArrayToCollection() {
        List<String> list = new ArrayList<>();
        list.add("foo");
        list.add("bar");
        list.add("baz");
        assertEquals(list, converter.convertValue(context, null, null, null, new String[]{
                "foo", "bar", "baz"
        }, Collection.class));
    }

    public void testStringArrayToList() {
        List<String> list = new ArrayList<>();
        list.add("foo");
        list.add("bar");
        list.add("baz");
        assertEquals(list, converter.convertValue(context, null, null, null, new String[]{
                "foo", "bar", "baz"
        }, List.class));
    }

    public void testStringArrayToPrimitiveWrappers() {
        Long[] longs = (Long[]) converter.convertValue(context, null, null, null, new String[]{
                "123", "456"
        }, Long[].class);
        assertNotNull(longs);
        assertArrayEquals(new Long[]{123L, 456L}, longs);

        Integer[] ints = (Integer[]) converter.convertValue(context, null, null, null, new String[]{
                "123", "456"
        }, Integer[].class);
        assertNotNull(ints);
        assertArrayEquals(new Integer[]{123, 456}, ints);

        Double[] doubles = (Double[]) converter.convertValue(context, null, null, null, new String[]{
                "123", "456"
        }, Double[].class);
        assertNotNull(doubles);
        assertArrayEquals(new Double[]{123D, 456D}, doubles);

        Float[] floats = (Float[]) converter.convertValue(context, null, null, null, new String[]{
                "123", "456"
        }, Float[].class);
        assertNotNull(floats);
        assertArrayEquals(new Float[]{123F, 456F}, floats);

        Boolean[] booleans = (Boolean[]) converter.convertValue(context, null, null, null, new String[]{
                "true", "false"
        }, Boolean[].class);
        assertNotNull(booleans);
        assertArrayEquals(new Boolean[]{Boolean.TRUE, Boolean.FALSE}, booleans);
    }

    public void testStringArrayToPrimitives() {
        long[] longs = (long[]) converter.convertValue(context, null, null, null, new String[]{
                "123", "456"
        }, long[].class);
        assertNotNull(longs);
        assertArrayEquals(new long[]{123, 456}, longs);

        int[] ints = (int[]) converter.convertValue(context, null, null, null, new String[]{
                "123", "456"
        }, int[].class);
        assertNotNull(ints);
        assertArrayEquals(new int[]{123, 456}, ints);

        double[] doubles = (double[]) converter.convertValue(context, null, null, null, new String[]{
                "123", "456"
        }, double[].class);
        assertNotNull(doubles);
        assertArrayEquals(new double[]{123, 456}, doubles, 0.0);

        float[] floats = (float[]) converter.convertValue(context, null, null, null, new String[]{
                "123", "456"
        }, float[].class);
        assertNotNull(floats);
        assertArrayEquals(new float[]{123, 456}, floats, 0.0f);

        boolean[] booleans = (boolean[]) converter.convertValue(context, null, null, null, new String[]{
                "true", "false"
        }, boolean[].class);
        assertNotNull(booleans);
        assertArrayEquals(new boolean[]{true, false}, booleans);
    }

    public void testStringArrayToSet() {
        Set<String> list = new HashSet<>();
        list.add("foo");
        list.add("bar");
        list.add("baz");
        assertEquals(list, converter.convertValue(context, null, null, null, new String[]{
                "foo", "bar", "bar", "baz"
        }, Set.class));
    }

    public void testStringToCollectionConversion() {
        Map<String, Object> stackContext = stack.getContext();
        stackContext.put(ReflectionContextState.CREATE_NULL_OBJECTS, Boolean.TRUE);
        stackContext.put(ReflectionContextState.DENY_METHOD_EXECUTION, Boolean.TRUE);
        stackContext.put(XWorkConverter.REPORT_CONVERSION_ERRORS, Boolean.TRUE);

        User user = new User();
        stack.push(user);

        stack.setValue("list", "asdf");
        assertNotNull(user.getList());
        assertEquals(1, user.getList().size());
        assertEquals(String.class, user.getList().get(0).getClass());
        assertEquals("asdf", user.getList().get(0));
    }

    public void testStringToCustomTypeUsingCustomConverter() {
        // the converter needs to be registered as the Bar.class converter
        // it won't be detected from the Foo-conversion.properties
        // because the Foo-conversion.properties file is only used when converting a property of Foo
        converter.registerConverter(Bar.class.getName(), new FooBarConverter());

        Bar bar = (Bar) converter.convertValue(null, null, null, null, "blah:123", Bar.class);
        assertNotNull("conversion failed", bar);
        assertEquals(123, bar.getSomethingElse());
        assertEquals("blah", bar.getTitle());
    }

    public void testStringToCustomTypeUsingCustomConverterFromProperties() throws Exception {

        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        try {
            Thread.currentThread().setContextClassLoader(new ClassLoader(cl) {
                @Override
                public Enumeration<URL> getResources(String name) throws IOException {
                    if ("struts-conversion.properties".equals(name)) {
                        return new Enumeration<>() {
                            boolean done = false;

                            public boolean hasMoreElements() {
                                return !done;
                            }

                            public URL nextElement() {
                                if (done) {
                                    throw new RuntimeException("Conversion configuration loading " +
                                            "failed because it asked the enumeration for the next URL " +
                                            "too many times");
                                }

                                done = true;
                                return getClass().getResource("/org/apache/struts2/conversion/impl/test-struts-conversion.properties");
                            }
                        };
                    } else {
                        return super.getResources(name);
                    }
                }
            });
            setUp();
        } finally {
            Thread.currentThread().setContextClassLoader(cl);
        }
        Bar bar = (Bar) converter.convertValue(null, null, null, null, "blah:123", Bar.class);
        assertNotNull("conversion failed", bar);
        assertEquals(123, bar.getSomethingElse());
        assertEquals("blah", bar.getTitle());
    }

    public void testStringToPrimitiveWrappers() {
        assertEquals(123L, converter.convertValue(context, null, null, null, "123", Long.class));
        assertEquals(123, converter.convertValue(context, null, null, null, "123", Integer.class));
        assertEquals(123.5, converter.convertValue(context, null, null, null, "123.5", Double.class));
        assertEquals(123.5f, converter.convertValue(context, null, null, null, "123.5", float.class));
        assertEquals(false, converter.convertValue(context, null, null, null, "false", Boolean.class));
        assertEquals(true, converter.convertValue(context, null, null, null, "true", Boolean.class));
    }

    public void testStringToPrimitives() {
        assertEquals(123L, converter.convertValue(context, null, null, null, "123", long.class));
        assertEquals(123.5, converter.convertValue(context, null, null, null, "123.5", double.class));
        assertEquals(123.5f, converter.convertValue(context, null, null, null, "123.5", float.class));
        assertEquals(false, converter.convertValue(context, null, null, null, "false", boolean.class));
        assertEquals(true, converter.convertValue(context, null, null, null, "true", boolean.class));
        assertEquals(new BigDecimal("123.5"), converter.convertValue(context, null, null, null, "123.5", BigDecimal.class));
        assertEquals(new BigInteger("123"), converter.convertValue(context, null, null, null, "123", BigInteger.class));
    }

    public void testOverflows() {
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Double.MAX_VALUE + "1", double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Double.MIN_VALUE + "-1", double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Double.MAX_VALUE + "1", Double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Double.MIN_VALUE + "-1", Double.class));

        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Float.MAX_VALUE + "1", float.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Float.MIN_VALUE + "-1", float.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Float.MAX_VALUE + "1", Float.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Float.MIN_VALUE + "-1", Float.class));

        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Integer.MAX_VALUE + "1", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Integer.MIN_VALUE + "-1", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Integer.MAX_VALUE + "1", Integer.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Integer.MIN_VALUE + "-1", Integer.class));

        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Byte.MAX_VALUE + "1", byte.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Byte.MIN_VALUE + "-1", byte.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Byte.MAX_VALUE + "1", Byte.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Byte.MIN_VALUE + "-1", Byte.class));

        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Short.MAX_VALUE + "1", short.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Short.MIN_VALUE + "-1", short.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Short.MAX_VALUE + "1", Short.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Short.MIN_VALUE + "-1", Short.class));

        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Long.MAX_VALUE + "1", long.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Long.MIN_VALUE + "-1", long.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Long.MAX_VALUE + "1", Long.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, Long.MIN_VALUE + "-1", Long.class));
    }

    public void testStringToInt() {
        assertEquals(123, converter.convertValue(context, null, null, null, "123", int.class));
        context = ActionContext.of(context).withLocale(Locale.US).getContextMap();
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "123.12", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "123aa", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "aa123", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1,234", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1,23", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1,234.12", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1.234", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1.234,12", int.class));
        context = ActionContext.of(context).withLocale(Locale.GERMANY).getContextMap();
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "123.12", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "123aa", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "aa123", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1,234", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1,23", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1,234.12", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1.234", int.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1.234,12", int.class));
    }


    public void testStringToInteger() {
        assertEquals(123, converter.convertValue(context, null, null, null, "123", Integer.class));
        context = ActionContext.of(context).withLocale(Locale.US).getContextMap();
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "123.12", Integer.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "123aa", Integer.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "aa123", Integer.class));
        assertEquals(1234, converter.convertValue(context, null, null, null, "1,234", Integer.class));
        // WRONG: locale separator is wrongly placed
        assertEquals(123, converter.convertValue(context, null, null, null, "1,23", Integer.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1,234.12", Integer.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1.234", Integer.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1.234,12", Integer.class));

        context = ActionContext.of(context).withLocale(Locale.GERMANY).getContextMap();
        // WRONG: locale separator is wrongly placed
        assertEquals(12312, converter.convertValue(context, null, null, null, "123.12", Integer.class));
        assertEquals(1234, converter.convertValue(context, null, null, null, "1.234", Integer.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "123aa", Integer.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "aa123", Integer.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1,234", Integer.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1,234.12", Integer.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1,23", Integer.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1.234,12", Integer.class));
    }

    public void testStringToPrimitiveDouble() {
        assertEquals(123d, converter.convertValue(context, null, null, null, "123", double.class));
        context = ActionContext.of(context).withLocale(Locale.US).getContextMap();
        assertEquals(123.12, converter.convertValue(context, null, null, null, "123.12", double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "123aa", double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "aa123", double.class));
        assertEquals(1234d, converter.convertValue(context, null, null, null, "1,234", double.class));
        assertEquals(1234.12, converter.convertValue(context, null, null, null, "1,234.12", double.class));
        assertEquals(123d, converter.convertValue(context, null, null, null, "1,23", double.class));
        assertEquals(1.234, converter.convertValue(context, null, null, null, "1.234", double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1.234,12", double.class));

        context = ActionContext.of(context).withLocale(Locale.GERMANY).getContextMap();
        assertEquals(12312d, converter.convertValue(context, null, null, null, "123.12", double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "123aa", double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "aa123", double.class));
        assertEquals(1.234, converter.convertValue(context, null, null, null, "1,234", double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1,234.12", double.class));
        assertEquals(1.23, converter.convertValue(context, null, null, null, "1,23", double.class));
        assertEquals(1234d, converter.convertValue(context, null, null, null, "1.234", double.class));
        assertEquals(1234.12, converter.convertValue(context, null, null, null, "1.234,12", double.class));
    }

    public void testStringToDouble() {
        assertEquals(123d, converter.convertValue(context, null, null, null, "123", Double.class));
        context = ActionContext.of(context).withLocale(Locale.US).getContextMap();
        assertEquals(123.12, converter.convertValue(context, null, null, null, "123.12", Double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "123aa", Double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "aa123", Double.class));
        assertEquals(1234d, converter.convertValue(context, null, null, null, "1,234", Double.class));
        assertEquals(1234.12, converter.convertValue(context, null, null, null, "1,234.12", Double.class));
        // WRONG: locale separator is wrongly placed
        assertEquals(123d, converter.convertValue(context, null, null, null, "1,23", Double.class));
        assertEquals(1.234, converter.convertValue(context, null, null, null, "1.234", Double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1.234,12", Double.class));

        context = ActionContext.of(context).withLocale(Locale.GERMANY).getContextMap();
        // WRONG: locale separator is wrongly placed
        assertEquals(12312d, converter.convertValue(context, null, null, null, "123.12", Double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "123aa", Double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "aa123", Double.class));
        assertEquals(1.234, converter.convertValue(context, null, null, null, "1,234", Double.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "1,234.12", Double.class));
        assertEquals(1.23, converter.convertValue(context, null, null, null, "1,23", Double.class));
        assertEquals(1234d, converter.convertValue(context, null, null, null, "1.234", Double.class));
        assertEquals(1234.12, converter.convertValue(context, null, null, null, "1.234,12", Double.class));

    }

    public void testStringToEnum() {
        assertEquals(FurColor.BLACK, converter.convertValue(context, null, null, null, "BLACK", FurColor.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "black", FurColor.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "red", FurColor.class));
    }

    public void testStringToNumberIgnoresSurroundingWhitespace() {
        assertEquals(42L, converter.convertValue(context, null, null, null, " 42 ", Long.class));
        assertEquals(42L, converter.convertValue(context, null, null, null, new String[]{"\t42\n"}, Long.class));
        assertEquals(42, converter.convertValue(context, null, null, null, " 42 ", Integer.class));
        assertEquals((short) 42, converter.convertValue(context, null, null, null, " 42 ", Short.class));
        assertEquals(4.2f, converter.convertValue(context, null, null, null, " 4.2 ", Float.class));
        assertEquals(4.2, converter.convertValue(context, null, null, null, " 4.2 ", Double.class));
        assertEquals(4.2, converter.convertValue(context, null, null, null, " 4.2 ", double.class));
        assertEquals(new BigInteger("42"), converter.convertValue(context, null, null, null, " 42 ", BigInteger.class));
        assertEquals(new BigDecimal("4.2"), converter.convertValue(context, null, null, null, " 4.2 ", BigDecimal.class));
    }

    public void testStringToEnumIgnoresSurroundingWhitespace() {
        assertEquals(FurColor.BLACK, converter.convertValue(context, null, null, null, " BLACK ", FurColor.class));
        assertEquals(FurColor.BLACK, converter.convertValue(context, null, null, null, new String[]{"BLACK\t"}, FurColor.class));
    }

    public void testStringToBooleanIgnoresSurroundingWhitespace() {
        assertEquals(Boolean.TRUE, converter.convertValue(context, null, null, null, " true ", Boolean.class));
        assertEquals(Boolean.TRUE, converter.convertValue(context, null, null, null, " true ", boolean.class));
    }

    public void testStringToCharacterIgnoresSurroundingWhitespace() {
        assertEquals('x', converter.convertValue(context, null, null, null, " x", Character.class));
        assertEquals('x', converter.convertValue(context, null, null, null, " x", char.class));
    }

    public void testStringToJavaTimeIgnoresSurroundingWhitespace() {
        assertEquals(LocalDate.of(2001, 1, 10), converter.convertValue(context, null, null, null, " 2001-01-10 ", LocalDate.class));
        assertEquals(LocalDateTime.of(2001, 1, 10, 1, 2, 3),
                converter.convertValue(context, null, null, null, " 2001-01-10T01:02:03 ", LocalDateTime.class));
    }

    public void testStringArrayToArrayIgnoresSurroundingWhitespace() {
        assertArrayEquals(new Long[]{1L, 2L}, (Long[]) converter.convertValue(context, null, null, null, new String[]{" 1 ", "2 "}, Long[].class));
    }

    public void testWhitespaceOnlyConvertsToNullForBoxedTypes() {
        assertNull(converter.convertValue(context, null, null, null, "   ", Long.class));
        assertNull(converter.convertValue(context, null, null, null, "   ", Integer.class));
        assertNull(converter.convertValue(context, null, null, null, "   ", Double.class));
        assertNull(converter.convertValue(context, null, null, null, "   ", BigDecimal.class));
        assertNull(converter.convertValue(context, null, null, null, "   ", FurColor.class));
        assertNull(converter.convertValue(context, null, null, null, "   ", Boolean.class));
        assertNull(converter.convertValue(context, null, null, null, "   ", LocalDate.class));
    }

    public void testWhitespaceOnlyIsConversionErrorForIntegralPrimitives() {
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "   ", long.class));
        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, null, null, null, "   ", int.class));
    }

    public void testStringTargetsKeepSurroundingWhitespace() {
        assertEquals(" keep ", converter.convertValue(context, null, null, null, " keep ", String.class));
        assertEquals(" keep ", converter.convertValue(context, null, null, null, " keep ", Object.class));
        assertArrayEquals(new String[]{" keep "}, (String[]) converter.convertValue(context, null, null, null, new String[]{" keep "}, String[].class));
    }

    public void testRequestParameterBoundToStringKeepsSurroundingWhitespace() {
        assertEquals(" summer2026 ", converter.convertValue(context, null, null, null, new String[]{" summer2026 "}, String.class));
        assertEquals(" summer2026 ", converter.convertValue(context, null, null, null, new String[]{" summer2026 "}, CharSequence.class));
    }

    public void testCustomTypeConverterReceivesUntrimmedValue() {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());
        freshConverter.registerConverter(FurColor.class.getName(), (ctx, target, member, property, value, toType) -> value);

        assertEquals(" BLACK ", freshConverter.convertValue(context, null, null, null, " BLACK ", FurColor.class));
    }

    // Testing for null result on non-primitive Number types supplied as empty String or
    public void testNotPrimitiveDefaultsToNull() {
        assertNull(converter.convertValue(context, null, null, null, null, Double.class));
        assertNull(converter.convertValue(context, null, null, null, "", Double.class));

        assertNull(converter.convertValue(context, null, null, null, null, Integer.class));
        assertNull(converter.convertValue(context, null, null, null, "", Integer.class));

        assertNull(converter.convertValue(context, null, null, null, null, Float.class));
        assertNull(converter.convertValue(context, null, null, null, "", Float.class));

        assertNull(converter.convertValue(context, null, null, null, null, Character.class));
        assertNull(converter.convertValue(context, null, null, null, "", Character.class));

        assertNull(converter.convertValue(context, null, null, null, null, Long.class));
        assertNull(converter.convertValue(context, null, null, null, "", Long.class));

        assertNull(converter.convertValue(context, null, null, null, null, Short.class));
        assertNull(converter.convertValue(context, null, null, null, "", Short.class));

    }

    public void testConvertChar() {
        assertEquals('A', converter.convertValue(context, "A", char.class));
        assertEquals('Z', converter.convertValue(context, "Z", char.class));
        assertEquals('A', converter.convertValue(context, "A", Character.class));
        assertEquals('Z', converter.convertValue(context, "Z", Character.class));

        assertEquals('A', converter.convertValue(context, 'A', char.class));
        assertEquals('Z', converter.convertValue(context, 'Z', char.class));
        assertEquals('A', converter.convertValue(context, 'A', Character.class));
        assertEquals('Z', converter.convertValue(context, 'Z', Character.class));

        assertEquals('D', converter.convertValue(context, "DEF", char.class));
        assertEquals('X', converter.convertValue(context, "XYZ", Character.class));
        assertEquals(' ', converter.convertValue(context, " ", Character.class));
        assertEquals(' ', converter.convertValue(context, "   ", char.class));

        assertNull(converter.convertValue(context, "", char.class));
    }

    public void testConvertClass() {
        Class<?> clazz = (Class<?>) converter.convertValue(context, "java.util.Date", Class.class);
        assertEquals(Date.class.getName(), clazz.getName());

        Class<?> clazz2 = (Class<?>) converter.convertValue(context, "org.apache.struts2.util.Bar", Class.class);
        assertEquals(Bar.class.getName(), clazz2.getName());

        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, "org.apache.struts2.util.IDoNotExist", Class.class));

        assertEquals(OgnlRuntime.NoConversionPossible, converter.convertValue(context, new Bar(), Class.class)); // only supports string values
    }

    public void testConvertBoolean() {
        assertEquals(Boolean.TRUE, converter.convertValue(context, "true", Boolean.class));
        assertEquals(Boolean.FALSE, converter.convertValue(context, "false", Boolean.class));

        assertEquals(Boolean.TRUE, converter.convertValue(context, Boolean.TRUE, Boolean.class));
        assertEquals(Boolean.FALSE, converter.convertValue(context, Boolean.FALSE, Boolean.class));

        assertNull(converter.convertValue(context, null, Boolean.class));
        assertEquals(Boolean.TRUE, converter.convertValue(context, new Bar(), Boolean.class)); // Ognl converter will default to true
    }

    public void testConvertPrimitiveArraysToString() {
        assertEquals("2, 3, 1", converter.convertValue(context, new int[]{2, 3, 1}, String.class));
        assertEquals("100, 200, 300", converter.convertValue(context, new long[]{100, 200, 300}, String.class));
        assertEquals("1.5, 2.5, 3.5", converter.convertValue(context, new double[]{1.5, 2.5, 3.5}, String.class));
        assertEquals("true, false, true", converter.convertValue(context, new boolean[]{true, false, true}, String.class));
    }

    public void testConvertSameCollectionToCollection() {
        Collection<String> names = new ArrayList<>();
        names.add("XWork");
        names.add("Struts");

        Collection<String> col = (Collection<String>) converter.convertValue(context, names, Collection.class);
        assertSame(names, col);
    }

    public void testConvertSqlTimestamp() {
        assertNotNull(converter.convertValue(context, new Timestamp(new Date().getTime()), String.class));
        assertNotNull(converter.convertValue(null, new Timestamp(new Date().getTime()), String.class));
    }

    public void testValueStackWithTypeParameter() {
        stack.push(new Foo1());
        Bar1 bar = (Bar1) stack.findValue("bar", Bar1.class);
        assertNotNull(bar);
    }

    public void testNestedConverters() {
        Cat cat = new Cat();
        cat.setFoo(new Foo());
        stack.push(cat);
        stack.setValue("foo.number", "123");
        assertEquals(321, cat.getFoo().getNumber());
    }

    public void testCollectionConversion() {
        // given
        String[] col1 = new String[]{"1", "2", "ble", "3"};

        // when
        Object converted = converter.convertValue(context, new ListAction(), null, "ints", col1, List.class);

        // then
        assertEquals(converted, Arrays.asList(1, 2, 3));
    }

    public void testResolveKeyPrependsTheRulePrefix() {
        assertEquals("KeyProperty_annotatedBeanMap",
                XWorkConverter.resolveKey(ConversionType.CLASS, ConversionRule.KEY_PROPERTY, "annotatedBeanMap"));
        assertEquals("Element_annotatedBeanList",
                XWorkConverter.resolveKey(ConversionType.CLASS, ConversionRule.ELEMENT, "annotatedBeanList"));
        assertEquals("CreateIfNull_users",
                XWorkConverter.resolveKey(ConversionType.CLASS, ConversionRule.CREATE_IF_NULL, "users"));
    }

    @SuppressWarnings("deprecation")
    public void testResolveKeyLeavesAnAlreadyPrefixedKeyAlone() {
        assertEquals("KeyProperty_annotatedBeanMap",
                XWorkConverter.resolveKey(ConversionType.CLASS, ConversionRule.KEY_PROPERTY, "KeyProperty_annotatedBeanMap"));
        assertEquals("Key_beanMap",
                XWorkConverter.resolveKey(ConversionType.CLASS, ConversionRule.KEY, "Key_beanMap"));

        // COLLECTION and ELEMENT are interchangeable in DefaultConversionAnnotationProcessor and
        // DefaultObjectTypeDeterminer, so a key already carrying either prefix must be left alone
        // regardless of which of the two rules is declared.
        assertEquals("Element_users",
                XWorkConverter.resolveKey(ConversionType.CLASS, ConversionRule.COLLECTION, "Element_users"));
        assertEquals("Collection_users",
                XWorkConverter.resolveKey(ConversionType.CLASS, ConversionRule.ELEMENT, "Collection_users"));
    }

    public void testResolveKeyDoesNotPrefixPropertyOrMapRules() {
        assertEquals("someProperty",
                XWorkConverter.resolveKey(ConversionType.CLASS, ConversionRule.PROPERTY, "someProperty"));
        assertEquals("keyValues",
                XWorkConverter.resolveKey(ConversionType.CLASS, ConversionRule.MAP, "keyValues"));
    }

    public void testResolveKeyNeverPrefixesApplicationScopedKeys() {
        assertEquals("java.util.Date",
                XWorkConverter.resolveKey(ConversionType.APPLICATION, ConversionRule.PROPERTY, "java.util.Date"));
        assertEquals("java.util.Date",
                XWorkConverter.resolveKey(ConversionType.APPLICATION, ConversionRule.ELEMENT, "java.util.Date"));
    }

    public void testResolveKeyReturnsNullWhenNoNameIsAvailable() {
        assertNull(XWorkConverter.resolveKey(ConversionType.CLASS, ConversionRule.PROPERTY, null));
        assertNull(XWorkConverter.resolveKey(ConversionType.CLASS, ConversionRule.KEY, ""));
    }

    public void testExplicitMethodKeyGetsTheRulePrefix() {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());

        assertEquals("true", freshConverter.getConverter(ExplicitKeyConversionAction.class, "CreateIfNull_bareList"));
        assertNull(freshConverter.getConverter(ExplicitKeyConversionAction.class, "bareList"));
    }

    public void testClassLevelBareKeysGetTheRulePrefix() {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());

        assertEquals("id", freshConverter.getConverter(BareKeyConversionAction.class, "KeyProperty_annotatedBeanMap"));
        assertEquals(MyBean.class, freshConverter.getConverter(BareKeyConversionAction.class, "Element_annotatedBeanMap"));
        assertEquals("id", freshConverter.getConverter(BareKeyConversionAction.class, "KeyProperty_annotatedBeanList"));
        assertEquals(MyBean.class, freshConverter.getConverter(BareKeyConversionAction.class, "Element_annotatedBeanList"));
    }

    public void testClassLevelBareKeysMatchTheSpelledOutForm() {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());

        for (String key : new String[]{"KeyProperty_annotatedBeanMap", "Element_annotatedBeanMap",
                "KeyProperty_annotatedBeanList", "Element_annotatedBeanList"}) {
            assertEquals("mismatch for " + key,
                    freshConverter.getConverter(MyBeanAction.class, key),
                    freshConverter.getConverter(BareKeyConversionAction.class, key));
        }
    }

    public void testClassLevelEntriesAfterAKeyCollisionAreStillRegistered() {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());

        // supplied by the -conversion.properties file, so the annotation must not overwrite it
        assertEquals("true", freshConverter.getConverter(CollidingKeyConversionAction.class, "CreateIfNull_fromProperties"));
        // the entry after the collision used to be dropped by `break`
        assertEquals("true", freshConverter.getConverter(CollidingKeyConversionAction.class, "CreateIfNull_afterTheCollision"));
    }

    private static final String PROPERTIES_COLLISION_BASE_FILE =
            "org/apache/struts2/util/PropertiesCollisionBaseAction-conversion.properties";

    /**
     * The key a {@link Properties} load yields first for the given file. {@code Properties} extends
     * {@code Hashtable}, so the order is a function of the key strings rather than the file, and a
     * collision on any later key would leave the test above unable to detect the defect.
     */
    private static String firstKeyOf(String filename) throws IOException {
        Properties properties = new Properties();
        try (InputStream is = ClassLoaderUtil.getResourceAsStream(filename, XWorkConverterTest.class)) {
            properties.load(is);
        }
        return (String) properties.keySet().iterator().next();
    }

    /**
     * WW-5685, the properties-file counterpart of the test above and the realistic trigger for it.
     * The hierarchy walk reads the subclass file first and passes one accumulating mapping down, so
     * by the time the superclass file is read its shared key is taken. That collision used to
     * abandon the superclass file outright, dropping every other entry in it.
     */
    public void testPropertiesEntriesAfterAKeyCollisionAreStillRegistered() throws Exception {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());

        assertEquals("the fixture only discriminates while the shared key is read first; "
                        + "Properties iteration order has changed and it must be renamed again",
                "CreateIfNull_overridden", firstKeyOf(PROPERTIES_COLLISION_BASE_FILE));

        // the subclass file is read first, so it keeps the shared key
        assertEquals("fromSub",
                freshConverter.getConverter(PropertiesCollisionSubAction.class, "CreateIfNull_overridden"));

        for (String key : new String[]{"CreateIfNull_alpha", "CreateIfNull_bravo", "CreateIfNull_charlie"}) {
            assertEquals("superclass entry [" + key + "] was dropped after the collision", "true",
                    freshConverter.getConverter(PropertiesCollisionSubAction.class, key));
        }
    }

    public void testClassLevelEmptyKeyRegistersNoMapping() throws Exception {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());

        Map<String, Object> mapping = freshConverter.buildConverterMapping(EmptyKeyConversionAction.class);

        assertFalse("an empty class-level key must not register a \"\" mapping", mapping.containsKey(""));
        assertTrue("no mapping should have been registered at all", mapping.isEmpty());
    }

    public void testFieldLevelAnnotationDerivesKeyFromTheFieldName() {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());

        assertEquals("true", freshConverter.getConverter(FieldConversionAction.class, "CreateIfNull_fieldOnlyList"));
    }

    public void testMethodAnnotationWinsOverFieldAnnotation() {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());

        assertEquals(Long.class, freshConverter.getConverter(FieldConversionAction.class, "Key_contestedMap"));
    }

    /**
     * {@code processMethodAnnotations} gates its WARN logging to the hierarchy level whose {@code
     * clazz} matches {@code method.getDeclaringClass()}, so a misconfigured annotation on an
     * inherited method logs once instead of once per subclass. Gating logging alone is only safe
     * because registration still happens at the subclass level - before that subclass's own field
     * pass runs - as documented on {@code XWorkConverter#processFieldAnnotations}. {@link
     * InheritedMethodConversionSubAction} declares a contesting field annotation for the same
     * property the inherited setter claims; this asserts the inherited method annotation still wins,
     * which would break if registration were mistakenly gated along with logging.
     */
    public void testInheritedMethodAnnotationStillRegistersThroughASubclass() {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());

        assertEquals("true", freshConverter.getConverter(InheritedMethodConversionSubAction.class, "CreateIfNull_inheritedList"));
    }

    /**
     * Wires a fresh {@link StrutsTypeConverterHolder} into both {@code freshConverter} and its
     * {@link ConversionAnnotationProcessor}. The two are injected as independent singletons: an
     * {@code APPLICATION}-scoped {@link TypeConversion} is registered by the annotation processor
     * calling {@code TypeConverterHolder.addDefaultMapping} directly (bypassing the {@code mapping}
     * map {@code XWorkConverter} caches per-class), so swapping only {@code XWorkConverter}'s own
     * holder - as the other {@code freshConverter.setTypeConverterHolder(...)} tests in this file do
     * for class/method/field mappings - would silently observe the shared container-wide holder
     * instead of the one the test controls.
     */
    private XWorkConverter freshConverterWithIsolatedHolder(TypeConverterHolder holder) {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        DefaultConversionAnnotationProcessor freshProcessor = container.inject(DefaultConversionAnnotationProcessor.class);
        freshProcessor.setTypeConverterHolder(holder);
        freshConverter.setConversionAnnotationProcessor(freshProcessor);
        freshConverter.setTypeConverterHolder(holder);
        return freshConverter;
    }

    public void testApplicationScopedMethodWithoutKeyRegistersNoDefaultMapping() {
        StrutsTypeConverterHolder holder = new StrutsTypeConverterHolder();
        XWorkConverter freshConverter = freshConverterWithIsolatedHolder(holder);

        // forces the mapping to be built; the property itself does not need to resolve to anything
        freshConverter.getConverter(ApplicationScopedWithoutKeyConversionAction.class, "anything");

        assertFalse("a method-level APPLICATION conversion with no key must not register a default "
                        + "mapping under the derived member name, which lookup(String,boolean)/lookup(Class) never read",
                holder.containsDefaultMapping("applicationScopedMethod"));
    }

    public void testApplicationScopedFieldWithoutKeyRegistersNoDefaultMapping() {
        StrutsTypeConverterHolder holder = new StrutsTypeConverterHolder();
        XWorkConverter freshConverter = freshConverterWithIsolatedHolder(holder);

        freshConverter.getConverter(ApplicationScopedWithoutKeyConversionAction.class, "anything");

        assertFalse("a field-level APPLICATION conversion with no key must not register a default "
                        + "mapping under the derived member name, which lookup(String,boolean)/lookup(Class) never read",
                holder.containsDefaultMapping("applicationScopedField"));
    }

    public static class CountingXWorkConverter extends XWorkConverter {
        final AtomicInteger builds = new AtomicInteger();

        public CountingXWorkConverter() {
            super();
        }

        @Override
        protected Map<String, Object> buildConverterMapping(Class clazz) throws Exception {
            builds.incrementAndGet();
            return super.buildConverterMapping(clazz);
        }
    }

    public void testGetConverterBuildsMappingExactlyOncePerClass() {
        CountingXWorkConverter countingConverter = container.inject(CountingXWorkConverter.class);
        // a cold, dedicated holder so other tests' cached mappings cannot mask the behaviour
        countingConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());

        Object first = countingConverter.getConverter(User.class, "Collection_list");
        Object second = countingConverter.getConverter(User.class, "Collection_list");

        assertEquals(String.class, first);
        assertEquals(String.class, second);
        assertEquals(1, countingConverter.builds.get());
    }

    /**
     * {@code computeMappingIfAbsent} deliberately does not run the builder inside a lock (see
     * {@link org.apache.struts2.conversion.StrutsTypeConverterHolder#computeMappingIfAbsent}), so
     * under concurrent first access {@code buildConverterMapping} may run more than once. What must
     * still hold is that every caller converges on the same, correct result.
     */
    public void testGetConverterConvergesOnSameResultUnderConcurrency() throws Exception {
        final int threads = 16;
        CountingXWorkConverter countingConverter = container.inject(CountingXWorkConverter.class);
        countingConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();

        for (int t = 0; t < threads; t++) {
            futures.add(pool.submit(() -> {
                start.await();
                return countingConverter.getConverter(User.class, "Collection_list");
            }));
        }

        start.countDown();
        for (Future<Object> future : futures) {
            assertEquals(String.class, future.get(60, TimeUnit.SECONDS));
        }
        pool.shutdown();
    }

    public void testGetConverterReturnsNullForUnknownProperty() {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());

        assertNull(freshConverter.getConverter(User.class, "noSuchPropertyAnywhere"));
    }

    public void testGetConverterReturnsNullForNullProperty() {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());

        assertNull(freshConverter.getConverter(User.class, null));
    }

    /**
     * Minimal {@link FileManager} whose {@code fileNeedsReloading} answer is fixed at construction,
     * so {@code conditionalReload}'s branches can be driven deterministically without depending on
     * real file timestamps or the shared, statically-cached {@link org.apache.struts2.util.fs.DefaultFileManager}.
     * {@code loadFile} is never exercised through this seam: {@code XWorkConverter.fileManager} is
     * only ever read by {@code conditionalReload}'s {@code fileNeedsReloading} call - actual property
     * file parsing goes through {@link org.apache.struts2.conversion.impl.DefaultConversionFileProcessor}'s
     * own, separately-injected {@link FileManager}.
     */
    private static class StubFileManager implements FileManager {
        private final boolean needsReloading;

        StubFileManager(boolean needsReloading) {
            this.needsReloading = needsReloading;
        }

        @Override
        public void setReloadingConfigs(boolean reloadingConfigs) {
            // intentionally empty: this stub only controls fileNeedsReloading for the reload
            // tests, and nothing in conditionalReload reads back the reloading-configs flag
        }

        @Override
        public boolean fileNeedsReloading(String fileName) {
            return needsReloading;
        }

        @Override
        public boolean fileNeedsReloading(URL fileUrl) {
            return needsReloading;
        }

        @Override
        public InputStream loadFile(URL fileUrl) {
            throw new UnsupportedOperationException("not exercised via XWorkConverter.fileManager");
        }

        @Override
        public void monitorFile(URL fileUrl) {
            // intentionally empty: this stub only controls fileNeedsReloading for the reload
            // tests, and nothing in conditionalReload depends on file monitoring being registered
        }

        @Override
        public URL normalizeToFileProtocol(URL url) {
            return url;
        }

        @Override
        public boolean support() {
            return true;
        }

        @Override
        public boolean internal() {
            return true;
        }

        @Override
        public Collection<? extends URL> getAllPhysicalUrls(URL url) {
            return List.of(url);
        }
    }

    private static void setFileManager(XWorkConverter converter, FileManager fileManager) throws Exception {
        Field field = XWorkConverter.class.getDeclaredField("fileManager");
        field.setAccessible(true);
        field.set(converter, fileManager);
    }

    /**
     * Covers {@code conditionalReload}'s {@code reloadingConfigs == true} branch where the rebuilt
     * mapping is real (non-empty), so it is stored via {@code addMapping}. {@code User} has a real
     * {@code User-conversion.properties} on the test classpath (see {@code Collection_list} used
     * elsewhere in this file), so {@code buildConverterMapping} legitimately returns a non-empty
     * mapping both for the initial cache population and for the forced reload.
     */
    public void testConditionalReloadRebuildsRealMappingAndStoresItViaAddMapping() throws Exception {
        CountingXWorkConverter countingConverter = container.inject(CountingXWorkConverter.class);
        StrutsTypeConverterHolder holder = new StrutsTypeConverterHolder();
        countingConverter.setTypeConverterHolder(holder);
        countingConverter.setReloadingConfigs("true");
        setFileManager(countingConverter, new StubFileManager(true));

        Object converterForList = countingConverter.getConverter(User.class, "Collection_list");

        assertEquals(String.class, converterForList);
        assertEquals("buildConverterMapping must run once for the initial cache miss and once more "
                        + "for the forced reload",
                2, countingConverter.builds.get());
        assertFalse("the reload found a real mapping, so the class must not be negative-cached",
                holder.containsNoMapping(User.class));
    }

    /**
     * Toggles between a real and an empty mapping across successive {@code buildConverterMapping}
     * calls, so the forced reload in {@code conditionalReload} can be made to observe an empty
     * rebuild independently of any real property file's contents.
     */
    public static class ToggleXWorkConverter extends XWorkConverter {
        final AtomicInteger calls = new AtomicInteger();

        public ToggleXWorkConverter() {
            super();
        }

        @Override
        protected Map<String, Object> buildConverterMapping(Class clazz) {
            if (calls.incrementAndGet() == 1) {
                Map<String, Object> real = new HashMap<>();
                real.put("someProperty", "someConverter");
                return real;
            }
            return Collections.emptyMap();
        }
    }

    /**
     * Covers {@code conditionalReload}'s {@code reloadingConfigs == true} branch where the rebuilt
     * mapping is empty, so it is routed to {@code addNoMapping} instead of {@code addMapping}.
     */
    public void testConditionalReloadRebuildsEmptyMappingAndStoresItViaAddNoMapping() throws Exception {
        ToggleXWorkConverter toggleConverter = container.inject(ToggleXWorkConverter.class);
        StrutsTypeConverterHolder holder = new StrutsTypeConverterHolder();
        toggleConverter.setTypeConverterHolder(holder);
        toggleConverter.setReloadingConfigs("true");
        setFileManager(toggleConverter, new StubFileManager(true));

        Object resolvedConverter = toggleConverter.getConverter(User.class, "someProperty");

        assertNull("the reload rebuilt an empty mapping, so no converter can be found", resolvedConverter);
        assertEquals("buildConverterMapping must run once for the initial cache miss (real mapping) "
                        + "and once more for the forced reload (empty mapping)",
                2, toggleConverter.calls.get());
        assertTrue("an empty rebuild must negative-cache the class", holder.containsNoMapping(User.class));
    }

    /**
     * A {@code buildConverterMapping} that always fails with a checked exception, to drive
     * {@code buildConverterMappingUnchecked}'s wrapping of it as an unchecked
     * {@code IllegalStateException}, and {@code getConverter}'s {@code catch (Throwable)}
     * negative-caching of the failure.
     */
    public static class ThrowingXWorkConverter extends XWorkConverter {
        final AtomicInteger attempts = new AtomicInteger();

        public ThrowingXWorkConverter() {
            super();
        }

        @Override
        protected Map<String, Object> buildConverterMapping(Class clazz) throws Exception {
            attempts.incrementAndGet();
            throw new Exception("simulated checked failure building converter mapping for " + clazz);
        }
    }

    public void testGetConverterNegativeCachesOnBuildFailure() {
        ThrowingXWorkConverter throwingConverter = container.inject(ThrowingXWorkConverter.class);
        StrutsTypeConverterHolder holder = new StrutsTypeConverterHolder();
        throwingConverter.setTypeConverterHolder(holder);

        Object first = throwingConverter.getConverter(User.class, "Collection_list");
        assertNull(first);
        assertTrue("a build failure must negative-cache the class", holder.containsNoMapping(User.class));

        Object second = throwingConverter.getConverter(User.class, "Collection_list");
        assertNull(second);
        assertEquals("the negative cache must prevent a second build attempt",
                1, throwingConverter.attempts.get());
    }

    public static class Foo1 {
        public Bar1 getBar() {
            return new Bar1Impl();
        }
    }

    public interface Bar1 {
    }

    public static class Bar1Impl implements Bar1 {
    }

    @Override
    protected void setUp() throws Exception {
        super.setUp();

        converter = container.getInstance(XWorkConverter.class);

        ActionContext ac = ActionContext.getContext().withLocale(Locale.US);
        context = ac.getContextMap();
        stack = (OgnlValueStack) ac.getValueStack();
    }

    public static class LookupRecordingConverter extends XWorkConverter {
        final Map<String, TypeConverter> converters = new HashMap<>();
        final List<String> lookups = new ArrayList<>();

        public LookupRecordingConverter() {
            super();
        }

        @Override
        protected Object getConverter(Class clazz, String property) {
            String lookup = clazz.getSimpleName() + "#" + property;
            lookups.add(lookup);
            return converters.get(lookup);
        }
    }

    private LookupRecordingConverter lookupRecordingConverter() {
        LookupRecordingConverter recording = container.inject(LookupRecordingConverter.class);
        recording.setTypeConverterHolder(new StrutsTypeConverterHolder());
        return recording;
    }

    public void testCompoundRootTargetUsesTheLastAccessedBeanAndProperty() {
        LookupRecordingConverter recording = lookupRecordingConverter();
        recording.converters.put("User#name", (ctx, target, member, property, value, toClass) -> "converted " + property);
        context.put(XWorkConverter.LAST_BEAN_CLASS_ACCESSED, User.class);
        context.put(XWorkConverter.LAST_BEAN_PROPERTY_ACCESSED, "name");

        Object result = recording.convertValue(context, new CompoundRoot(), null, "argument", 1, String.class);

        assertEquals("converted name", result);
        assertEquals(List.of("User#name"), recording.lookups);
    }

    public void testCompoundRootTargetReportsTheErrorUnderTheLastAccessedProperty() {
        LookupRecordingConverter recording = lookupRecordingConverter();
        recording.converters.put("User#name", (ctx, target, member, property, value, toClass) -> {
            throw new IllegalArgumentException("expected");
        });
        context.put(XWorkConverter.LAST_BEAN_CLASS_ACCESSED, User.class);
        context.put(XWorkConverter.LAST_BEAN_PROPERTY_ACCESSED, "name");
        context.put(XWorkConverter.REPORT_CONVERSION_ERRORS, Boolean.TRUE);

        Object result = recording.convertValue(context, new CompoundRoot(), null, "argument", 1, String.class);

        assertEquals(TypeConverter.NO_CONVERSION_POSSIBLE, result);
        assertEquals(Set.of("name"), ActionContext.of(context).getConversionErrors().keySet());
    }

    public void testCompoundRootTargetWithoutALastPropertyUsesTheArguments() {
        LookupRecordingConverter recording = lookupRecordingConverter();
        context.put(XWorkConverter.LAST_BEAN_CLASS_ACCESSED, User.class);
        context.remove(XWorkConverter.LAST_BEAN_PROPERTY_ACCESSED);

        recording.convertValue(context, new CompoundRoot(), null, "argument", "1", Integer.class);

        assertEquals(List.of("CompoundRoot#argument"), recording.lookups);
    }

    public void testPropertyPathLookupFollowsThePropertyLookup() {
        LookupRecordingConverter recording = lookupRecordingConverter();
        recording.converters.put("User#cat.name", (ctx, target, member, property, value, toClass) -> "by path");
        context.put(XWorkConverter.LAST_BEAN_CLASS_ACCESSED, User.class);
        context.put(ReflectionContextState.CURRENT_PROPERTY_PATH, "cat");

        assertEquals("by path", recording.convertValue(context, new Cat(), null, "name", 1, String.class));
        assertEquals(List.of("Cat#name", "User#cat.name"), recording.lookups);
    }

    public void testPropertyLookupWinsOverThePropertyPathLookup() {
        LookupRecordingConverter recording = lookupRecordingConverter();
        recording.converters.put("Cat#name", (ctx, target, member, property, value, toClass) -> "by property");
        context.put(XWorkConverter.LAST_BEAN_CLASS_ACCESSED, User.class);
        context.put(ReflectionContextState.CURRENT_PROPERTY_PATH, "cat");

        assertEquals("by property", recording.convertValue(context, new Cat(), null, "name", 1, String.class));
        assertEquals(List.of("Cat#name"), recording.lookups);
    }

    public void testNullTargetSkipsThePropertyLookup() {
        LookupRecordingConverter recording = lookupRecordingConverter();
        context.put(XWorkConverter.LAST_BEAN_CLASS_ACCESSED, User.class);
        context.put(ReflectionContextState.CURRENT_PROPERTY_PATH, "cat");

        assertEquals(1, recording.convertValue(context, null, null, "name", "1", Integer.class));
        assertEquals(List.of("User#cat.name"), recording.lookups);
    }

    public void testNullContextSkipsThePropertyPathLookup() {
        LookupRecordingConverter recording = lookupRecordingConverter();
        recording.registerConverter(Foo.class.getName(), (ctx, target, member, property, value, toClass) -> "by class");

        assertEquals("by class", recording.convertValue(null, new Cat(), null, "name", "1", Foo.class));
        assertEquals(List.of("Cat#name"), recording.lookups);
    }

    public void testNullPropertyFallsBackToTheClassLevelConverter() {
        XWorkConverter freshConverter = container.inject(XWorkConverter.class);
        freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());
        freshConverter.registerConverter(Foo.class.getName(), (ctx, target, member, property, value, toClass) -> "by class");

        assertEquals("by class", freshConverter.convertValue(context, new Cat(), null, null, "1", Foo.class));
    }

    public void testConversionToStringUsesTheConverterOfTheValueClass() {
        LookupRecordingConverter recording = lookupRecordingConverter();
        recording.registerConverter(Cat.class.getName(), (ctx, target, member, property, value, toClass) -> "by value class");
        recording.registerConverter(String.class.getName(), (ctx, target, member, property, value, toClass) -> "by target class");

        assertEquals("by value class", recording.convertValue(context, null, null, null, new Cat(), String.class));
        assertEquals("by target class", recording.convertValue(context, null, null, null, new String[]{"a"}, String.class));
    }

    public void testExceptionFromTheConverterLookupPropagates() {
        XWorkConverter failing = new XWorkConverter() {
            @Override
            protected Object getConverter(Class clazz, String property) {
                throw new IllegalStateException("lookup failed");
            }
        };

        try {
            failing.convertValue(context, new Cat(), null, "name", "1", Integer.class);
            fail("the lookup exception must not become a conversion error");
        } catch (IllegalStateException e) {
            assertEquals("lookup failed", e.getMessage());
        }
    }

    public void testConversionWithoutADefaultConverter() {
        LookupRecordingConverter recording = lookupRecordingConverter();
        recording.setDefaultTypeConverter(null);
        context.put(XWorkConverter.REPORT_CONVERSION_ERRORS, Boolean.TRUE);

        assertEquals(5, recording.convertValue(context, null, null, "age", "5", Integer.class));
        assertEquals(TypeConverter.NO_CONVERSION_POSSIBLE,
                recording.convertValue(context, null, null, "age", "abc", Integer.class));
        assertEquals(Set.of("age"), ActionContext.of(context).getConversionErrors().keySet());
    }

}

class ListAction {

    private List<Integer> ints = new ArrayList<>();

    public List<Integer> getInts() {
        return ints;
    }

    public void setInts(List<Integer> ints) {
        this.ints = ints;
    }

}
