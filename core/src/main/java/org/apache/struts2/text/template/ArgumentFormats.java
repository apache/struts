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
package org.apache.struts2.text.template;

import org.apache.struts2.util.BigDecimalBounds;

import java.text.CompactNumberFormat;
import java.text.DateFormat;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Format;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * The format types and styles a message can ask for: those of {@link java.text.MessageFormat} in JDK 25,
 * available on every JDK the framework runs on. Only {@code list} depends on the JDK, see
 * {@link ListFormats}.
 *
 * @since 7.6.0
 */
final class ArgumentFormats {

    private static final String LIST_TYPE = "list";
    private static final Map<String, Function<Locale, NumberFormat>> NUMBER_STYLES = Map.of(
            "", NumberFormat::getInstance,
            "currency", NumberFormat::getCurrencyInstance,
            "percent", NumberFormat::getPercentInstance,
            "integer", NumberFormat::getIntegerInstance,
            "compact_short", locale -> NumberFormat.getCompactNumberInstance(locale, NumberFormat.Style.SHORT),
            "compact_long", locale -> NumberFormat.getCompactNumberInstance(locale, NumberFormat.Style.LONG));
    private static final Map<String, Integer> DATE_TIME_STYLES = Map.of(
            "", DateFormat.DEFAULT,
            "short", DateFormat.SHORT,
            "medium", DateFormat.MEDIUM,
            "long", DateFormat.LONG,
            "full", DateFormat.FULL);
    private static final Map<String, FormatStyle> TEMPORAL_STYLES = Map.of(
            "", FormatStyle.MEDIUM,
            "short", FormatStyle.SHORT,
            "medium", FormatStyle.MEDIUM,
            "long", FormatStyle.LONG,
            "full", FormatStyle.FULL);
    private static final Map<String, Creator> CREATORS = creators();

    private ArgumentFormats() {
    }

    @FunctionalInterface
    private interface Creator {
        Format create(String style, Locale locale);
    }

    private static Map<String, Creator> creators() {
        Map<String, Creator> creators = new HashMap<>();
        creators.put("number", ArgumentFormats::numberFormat);
        creators.put("date", (style, locale) -> dateOrTimeFormat(style, locale, DateFormat::getDateInstance));
        creators.put("time", (style, locale) -> dateOrTimeFormat(style, locale, DateFormat::getTimeInstance));
        creators.put("dtf_date", (style, locale) -> temporalFormat(style, locale, DateTimeFormatter::ofLocalizedDate));
        creators.put("dtf_time", (style, locale) -> temporalFormat(style, locale, DateTimeFormatter::ofLocalizedTime));
        creators.put("dtf_datetime", (style, locale) -> temporalFormat(style, locale, DateTimeFormatter::ofLocalizedDateTime));
        creators.put(LIST_TYPE, ListFormats::forStyle);
        Map.ofEntries(
                Map.entry("basic_iso_date", DateTimeFormatter.BASIC_ISO_DATE),
                Map.entry("iso_local_date", DateTimeFormatter.ISO_LOCAL_DATE),
                Map.entry("iso_offset_date", DateTimeFormatter.ISO_OFFSET_DATE),
                Map.entry("iso_date", DateTimeFormatter.ISO_DATE),
                Map.entry("iso_local_time", DateTimeFormatter.ISO_LOCAL_TIME),
                Map.entry("iso_offset_time", DateTimeFormatter.ISO_OFFSET_TIME),
                Map.entry("iso_time", DateTimeFormatter.ISO_TIME),
                Map.entry("iso_local_date_time", DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                Map.entry("iso_offset_date_time", DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                Map.entry("iso_zoned_date_time", DateTimeFormatter.ISO_ZONED_DATE_TIME),
                Map.entry("iso_date_time", DateTimeFormatter.ISO_DATE_TIME),
                Map.entry("iso_ordinal_date", DateTimeFormatter.ISO_ORDINAL_DATE),
                Map.entry("iso_week_date", DateTimeFormatter.ISO_WEEK_DATE),
                Map.entry("iso_instant", DateTimeFormatter.ISO_INSTANT),
                Map.entry("rfc_1123_date_time", DateTimeFormatter.RFC_1123_DATE_TIME)
        ).forEach((type, formatter) -> creators.put(type, (style, locale) -> formatter.toFormat()));
        return Map.copyOf(creators);
    }

    static void requireKnownType(String type) {
        if (!CREATORS.containsKey(type)) {
            throw new MessageTemplateException("Unknown format type: " + type);
        }
    }

    static Format create(String type, String style, Locale locale) {
        requireKnownType(type);
        try {
            return CREATORS.get(type).create(style, locale);
        } catch (MessageTemplateException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new MessageTemplateException("Not a " + type + " style: " + style, e);
        }
    }

    /**
     * The copies of a compact number format share their working state, so one of them cannot be kept and
     * copied for each use from several threads.
     */
    static boolean isSafeToCopy(Format format) {
        return !(format instanceof CompactNumberFormat);
    }

    /**
     * A compact number format works through every fraction digit, so the fraction-digit bound applies to
     * it as well.
     */
    static boolean exceedsBounds(Format format, Object value) {
        return BigDecimalBounds.exceedsMaxIntegerDigits(value)
                || format instanceof CompactNumberFormat && BigDecimalBounds.exceedsMaxFractionDigits(value);
    }

    /**
     * A list format formats its elements itself, so an element over the integer-digit bound is replaced
     * with its own text first.
     */
    static Object withBoundedElements(String type, Object value) {
        if (!LIST_TYPE.equals(type)) {
            return value;
        }
        if (value instanceof List<?> elements) {
            return elements.stream().map(ArgumentFormats::boundedElement).toList();
        }
        if (value instanceof Object[] elements) {
            return Arrays.stream(elements).map(ArgumentFormats::boundedElement).toArray();
        }
        return value;
    }

    private static Object boundedElement(Object element) {
        return BigDecimalBounds.exceedsMaxIntegerDigits(element) ? element.toString() : element;
    }

    /**
     * Finds a style keyword as {@link java.text.MessageFormat} does: surrounding blanks and letter case do
     * not count.
     */
    static <T> T named(Map<String, T> keywords, String style) {
        String trimmed = style.trim();
        for (Map.Entry<String, T> keyword : keywords.entrySet()) {
            if (keyword.getKey().equalsIgnoreCase(trimmed)) {
                return keyword.getValue();
            }
        }
        return null;
    }

    private static Format numberFormat(String style, Locale locale) {
        Function<Locale, NumberFormat> named = named(NUMBER_STYLES, style);
        return named != null ? named.apply(locale) : new DecimalFormat(style, DecimalFormatSymbols.getInstance(locale));
    }

    private static Format dateOrTimeFormat(String style, Locale locale, BiFunction<Integer, Locale, Format> named) {
        Integer namedStyle = named(DATE_TIME_STYLES, style);
        return namedStyle != null ? named.apply(namedStyle, locale) : new SimpleDateFormat(style, locale);
    }

    private static Format temporalFormat(String style, Locale locale, Function<FormatStyle, DateTimeFormatter> named) {
        FormatStyle namedStyle = named(TEMPORAL_STYLES, style);
        if (namedStyle != null) {
            return named.apply(namedStyle).withLocale(locale).toFormat();
        }
        // no locale here: MessageFormat leaves a java.time pattern on the JVM's default locale
        return DateTimeFormatter.ofPattern(style).toFormat();
    }
}
