# WW-5903 Bound the integer digits of a BigDecimal where request input is converted

Fix version 7.6.0.

## Intent

A `BigDecimal` that comes from a request can have an exponent of any size: `1E100000` is 8 characters and has
100,001 integer digits. The framework's own rendering already limits this. `StringConverter` (WW-5828), the number
tag and localized message arguments (WW-5836) fall back to `BigDecimal.toString()` above
`BigDecimalBounds.MAX_INTEGER_DIGITS`. A format the framework does not control writes every digit: a FreeMarker
interpolation, `?string` with or without a pattern, a `number_format` setting, or formatting in application code.

A render-side limit has to be repeated for every way of rendering and cannot reach a format chosen in a template.
Limiting the value where request input becomes a `BigDecimal` covers all of them.

## Goals

- `NumberConverter` rejects a converted `BigDecimal` with more than `MAX_INTEGER_DIGITS` (340) integer digits. The
  rejection is reported as the usual field conversion error, the same way an over-long number is rejected today.
- The JSON plugin (`JSONPopulator`) applies the same limit when it binds a `BigDecimal` from a request body.
- The JSON plugin also applies the WW-5834 limit of 1000 characters before it parses a `BigDecimal` or `BigInteger`
  from a JSON string. Today that parse has no length limit.
- The REST plugin applies the integer-digit limit in every content type handler that deserializes a `BigDecimal`:
  Jackson JSON, Jackson XML, XStream and Juneau XML. XStream and Juneau also get the 1000-character limit before
  they parse.

## Non-goals

- The render-side limits in `StringConverter`, the number tag and `BoundedMessageFormat` stay. They still cover
  values that do not come from a request.
- `BigInteger` in the REST handlers is not limited. It has no exponent, so its digits are bounded by the size of
  the body.
- No limit on values with a large negative exponent (a large scale). This change is only about integer digits.
- The limit is not configurable, matching the existing render-side limits.
- Custom `ContentTypeHandler` implementations supplied by applications are not changed.

## Behaviour change

A value with more than 340 integer digits is bound today and rendered in scientific notation by the framework's
tags. After this change it is rejected: a field conversion error for request parameters, and a failed body for the
JSON and REST plugins, the same outcome as a malformed body today. Every value that fits in a `double` stays within
the limit (`Double.MAX_VALUE` has 309 integer digits).

## Approaches (REST plugin)

- **A. Limit the value inside each handler's own parsing. Chosen.** A bounded deserializer, converter or swap
  rejects the value while it is being parsed. This covers both REST routes: the direct `toObject` call when
  `requireAnnotations` is off, and the two-phase copy when it is on. When `requireAnnotations` is off, nothing but
  the handler sees the value.
- **B. One check over the result graph in `ContentTypeInterceptor`.** Rejected. On the direct route the value is
  already set on the action, so a rejection would mean undoing it. It needs a reflective walk over arbitrary action
  graphs (cycles, collections, fields without getters). And it runs too late to stop XStream or Juneau from parsing
  an over-long string.
- **C. Limit only in core and leave request bodies to the application.** Rejected: it leaves the body routes
  unlimited, which the ticket explicitly names.

Probe (2026-12-07; Jackson 2.23.0, XStream 1.4.21, Juneau 9.2.2): with default settings all four handlers' parsers
bind `1E100000` with 100,001 integer digits. A Jackson `SimpleModule` deserializer that extends
`NumberDeserializers.BigDecimalDeserializer`, an XStream converter that extends `BigDecimalConverter`, and a Juneau
`StringSwap<BigDecimal>` on a parser built with `XmlParser.create().swaps(...)` each rejected `1E100000` and accepted
`12.50`. Jackson's default `StreamReadConstraints` already limits a number to 1000 characters. XStream and Juneau
call `new BigDecimal(text)` with no length limit.

## Design

- **Shared limits.** `BigDecimalBounds` keeps `MAX_INTEGER_DIGITS` and `exceedsMaxIntegerDigits(Object)`, and gains
  a public `MAX_NUMBER_LENGTH = 1000` moved from `NumberConverter`. Its Javadoc is widened from formatting to
  conversion. Each call site throws its own library's exception type.
- **Core.** `NumberConverter.convertValue` checks the result of `convertToBigDecimal(...)` after that call returns,
  not inside it. `convertToBigDecimal` is `protected`, so a subclass that overrides it is still checked. Over the
  limit, it throws a `TypeConversionException` whose message states the number of integer digits and the maximum,
  in the same wording as the existing "Number too long" message.
- **JSON plugin.** In `JSONPopulator.convert`, the `BigDecimal` and `BigInteger` branches reject a
  `value.toString()` longer than `MAX_NUMBER_LENGTH` before they parse it. The `BigDecimal` branch then rejects a
  result that `exceedsMaxIntegerDigits`. Both throw `JSONException`.
- **REST, Jackson.** A bounded `BigDecimal` deserializer, registered on the `ObjectMapper` of both
  `JacksonJsonHandler` and `JacksonXmlHandler`. Over the limit it throws through
  `DeserializationContext.weirdNumberException`, which produces an `InvalidFormatException`.
- **REST, XStream.** A bounded converter extending `BigDecimalConverter`, registered in
  `XStreamHandler.createXStream` after both branches. That covers the default instance and one an action builds
  through `XStreamProvider`. It checks the length before parsing and the integer digits after.
- **REST, Juneau.** `JuneauXmlHandler` replaces `XmlParser.DEFAULT` with a parser built with a bounded
  `StringSwap<BigDecimal>`. It checks the length before parsing and the integer digits after.

## Tests

- Each limited path gets a test for `1E100000` (rejected), exactly 340 integer digits (accepted), 341 (rejected),
  `new BigDecimal(Double.MAX_VALUE)` as text (accepted) and an ordinary value such as `12.50` (accepted, unchanged).
- The JSON plugin and the XStream and Juneau handlers each get a test for a 1001-character number (rejected before
  parsing).
- Each test file is opened first and its existing style matched: JUnit 3 (`XWorkTestCase`, `testXxx`) or JUnit 4.
- One end-to-end test sends a request parameter through `ParametersInterceptor` and checks that the over-limit value
  becomes a field conversion error and leaves the property unset.

## Left to the builder

- Class names for the Jackson deserializer, XStream converter and Juneau swap (`Struts*` prefix for new types, never
  `XWork*`), and where in the REST plugin they live.
- Exact exception messages, consistent with the existing "Number too long" wording.
- After merge: a behaviour-change line on the 7.6.0 Version Notes draft page.
