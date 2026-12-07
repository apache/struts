# WW-5903 Bound BigDecimal integer digits on conversion — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Reject a request-derived `BigDecimal` with more than 340 integer digits where it is converted (core
`NumberConverter`, the JSON plugin, the four REST handlers), and add the 1000-character limit to the JSON plugin
and to the XStream and Juneau handlers.

**Architecture:** `BigDecimalBounds` (core) holds both limits and one bounded parse helper. Each conversion site
checks with it and throws its own library's exception. REST handlers are hooked inside each library's own
`BigDecimal` parsing: a Jackson deserializer, an XStream converter and a Juneau swap.

**Tech Stack:** Java 17, Maven (`./mvnw`), JUnit 3/4 + AssertJ, Jackson 2.23, XStream 1.4.21, Juneau 9.2.2.

**Spec:** `docs/superpowers/specs/2026-12-07-WW-5903-bound-bigdecimal-on-bind-design.md`

## Global Constraints

- Integer-digit limit: `BigDecimalBounds.MAX_INTEGER_DIGITS = 340` (existing). Integer digits = `(long) precision() - scale()`.
- Length limit: `BigDecimalBounds.MAX_NUMBER_LENGTH = 1000`, moved from `NumberConverter`'s private constant.
- Neither limit is configurable.
- Exception message for the digit limit, everywhere: `"Number has too many integer digits: " + digits + ", the maximum is " + MAX_INTEGER_DIGITS`.
  For the length limit, keep the existing wording: `"Number too long: " + length + " characters, the maximum is " + MAX_NUMBER_LENGTH`.
- New types use the `Struts*` prefix, never `XWork*`. New classes carry a class-level `@since 7.6.0` only. Members
  added to the existing `BigDecimalBounds` get `@since 7.6.0` each.
- Tests: open the target file and match its style. JUnit 3 (`extends XWorkTestCase`/`TestCase`, `testXxx`, no
  `@Test`) or JUnit 4 (`org.junit.Test`). No Jupiter.
- Public wording (Javadoc, commit messages) stays functional: about output size and number formats, nothing else.
- Build with `./mvnw`, log to a file, check the exit code. Commit messages: `WW-5903 <description>` plus the
  Co-Authored-By trailer. Stage explicit paths, never `git add -A`.

## Review Focus

1. **Negative values.** `-1E100000` must be rejected like `1E100000` (`precision - scale` ignores the sign). Tests in Tasks 1, 4 and 5.
2. **Collection elements.** A `List<BigDecimal>` parameter given `1E100000` must not end up holding that value. Test in Task 1 (end-to-end).
3. **JSON number tokens.** The JSON plugin's reader turns a numeric token into a `Double`, so `1.0E300` arrives as a `Double` and must still bind (301 digits). Test in Task 2.
4. **An action's own XStream.** An action implementing `XStreamProvider` builds its own `XStream`. The bounded converter must still apply. Test in Task 4.
5. **Large negative exponents.** `1E-100000` has a negative integer-digit count and must keep binding (a non-goal, pinned so a later change notices). Tests in Tasks 1 and 3.

---

### Task 1: Core limits and NumberConverter

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/util/BigDecimalBounds.java`
- Modify: `core/src/main/java/org/apache/struts2/conversion/impl/NumberConverter.java:38-50`
- Create: `core/src/test/java/org/apache/struts2/util/BigDecimalBoundsTest.java` (JUnit 4, AssertJ)
- Modify: `core/src/test/java/org/apache/struts2/conversion/impl/NumberConverterTest.java` (JUnit 3)
- Create: `core/src/test/java/org/apache/struts2/interceptor/parameter/ParametersInterceptorBigDecimalBoundTest.java` (JUnit 3, modelled on `ParametersInterceptorWhitespaceTest`)

**Interfaces:**
- Produces (in `BigDecimalBounds`):
  - `public static final int MAX_NUMBER_LENGTH = 1000;`
  - `public static long integerDigits(BigDecimal value)`: returns `(long) value.precision() - value.scale()`. `exceedsMaxIntegerDigits` is refactored to use it.
  - `public static BigDecimal parseBounded(String text)`: throws `NumberFormatException` with the Global Constraints messages when `text.length() > MAX_NUMBER_LENGTH` (checked before parsing) or when the parsed value has more integer digits than `MAX_INTEGER_DIGITS`. A malformed `text` throws `new BigDecimal`'s own `NumberFormatException`.
  - Class Javadoc widened: the bounds apply when a value is converted from text as well as when it is formatted.

- [ ] **Step 1: Write failing tests in `BigDecimalBoundsTest`**

```java
static final String DIGITS_340 = "1" + "0".repeat(339);
static final String DIGITS_341 = "1" + "0".repeat(340);

@Test public void parseBoundedAcceptsMaxIntegerDigits()   { assertThat(parseBounded(DIGITS_340)).isEqualTo(new BigDecimal(DIGITS_340)); }
@Test public void parseBoundedAcceptsDoubleMaxValue()     { String s = new BigDecimal(Double.MAX_VALUE).toPlainString(); assertThat(parseBounded(s)).isEqualTo(new BigDecimal(s)); }
@Test public void parseBoundedAcceptsLargeNegativeExponent() { assertThat(parseBounded("1E-100000")).isEqualTo(new BigDecimal("1E-100000")); }
@Test public void parseBoundedRejectsOneDigitOverMax()    { assertThatThrownBy(() -> parseBounded(DIGITS_341)).isInstanceOf(NumberFormatException.class).hasMessage("Number has too many integer digits: 341, the maximum is 340"); }
@Test public void parseBoundedRejectsLargeExponent()      { assertThatThrownBy(() -> parseBounded("1E100000")).isInstanceOf(NumberFormatException.class).hasMessageContaining("100001"); }
@Test public void parseBoundedRejectsNegativeLargeExponent() { assertThatThrownBy(() -> parseBounded("-1E100000")).isInstanceOf(NumberFormatException.class); }
@Test public void parseBoundedRejectsOverLongTextBeforeParsing() { assertThatThrownBy(() -> parseBounded("1".repeat(1001))).isInstanceOf(NumberFormatException.class).hasMessage("Number too long: 1001 characters, the maximum is 1000"); }
@Test public void integerDigitsOfScaledValue()            { assertThat(integerDigits(new BigDecimal("12.50"))).isEqualTo(2); }
```

- [ ] **Step 2: Add failing tests to `NumberConverterTest`** (JUnit 3, `en_US` context via the file's `createContextWithLocale`, `toType = BigDecimal.class`)

  - `testBigDecimalWithMaxIntegerDigitsIsAccepted`: `DIGITS_340` converts to `new BigDecimal(DIGITS_340)`.
  - `testBigDecimalOverMaxIntegerDigitsIsRejected`: `DIGITS_341` throws `TypeConversionException`, message starts with `"Number has too many integer digits"`.
  - `testBigDecimalWithLargeExponentIsRejected`: `"1E100000"` and `"-1E100000"` both throw `TypeConversionException`.
  - `testBigDecimalOverrideOfConvertToBigDecimalIsStillBounded`: an anonymous `NumberConverter` whose `convertToBigDecimal` returns `new BigDecimal("1E100000")` still throws `TypeConversionException` from `convertValue`.
  - The existing `testStringToBigDecimalConversionPL` (309 integer digits) must still pass unchanged.

- [ ] **Step 3: Write failing end-to-end test `ParametersInterceptorBigDecimalBoundTest`**

  Copy the harness from `ParametersInterceptorWhitespaceTest`: `requireAnnotations=true`, `apply(...)`, `conversionErrors()`. The action has `@StrutsParameter` setters for `BigDecimal amount`, `List<BigDecimal> amounts` and `String name`.
  - `testOverLimitAmountIsConversionErrorAndLeftUnset`: `apply(amount=["1E100000"], name=["bound"])` → `getAmount()` is null, `getName()` is `"bound"`, `conversionErrors()` contains key `"amount"`.
  - `testOverLimitCollectionElementIsNotBound`: `apply(amounts=["1E100000"])` → `getAmounts()` is null or contains no element with `integerDigits(e) > 340`, and `conversionErrors()` is not empty.
  - `testOrdinaryAmountBinds`: `apply(amount=["12.50"])` → `new BigDecimal("12.50")`, no conversion errors.
  - `testLargeNegativeExponentBinds`: `apply(amount=["1E-100000"])` → `new BigDecimal("1E-100000")`.

- [ ] **Step 4: Run the tests to verify they fail**

Run: `./mvnw -q test -DskipAssembly -pl core -Dtest='BigDecimalBoundsTest,NumberConverterTest,ParametersInterceptorBigDecimalBoundTest' > /private/tmp/claude-501/s/536990146829/scratchpad/t1.log 2>&1; echo exit=$?`
Expected: exit≠0. `BigDecimalBoundsTest` fails to compile (`parseBounded` is undefined). Once it compiles, the over-limit tests fail.

- [ ] **Step 5: Implement**

  - `BigDecimalBounds`: add `MAX_NUMBER_LENGTH`, `integerDigits`, `parseBounded` per the Interfaces block.
  - `NumberConverter`: delete the private `MAX_NUMBER_LENGTH` and reference `BigDecimalBounds.MAX_NUMBER_LENGTH`. In `convertValue`, in the `toType == BigDecimal.class` branch, keep the `convertToBigDecimal(context, stringValue)` result in a local variable. If `BigDecimalBounds.exceedsMaxIntegerDigits(result)`, throw `TypeConversionException` with the digit message (use `integerDigits`). The check goes in `convertValue`, not in `convertToBigDecimal`.

- [ ] **Step 6: Run the tests to verify they pass, plus the whole conversion package**

Run: `./mvnw -q test -DskipAssembly -pl core -Dtest='BigDecimalBoundsTest,NumberConverterTest,ParametersInterceptorBigDecimalBoundTest,StringConverterTest,*Conversion*Test' > /private/tmp/claude-501/s/536990146829/scratchpad/t1.log 2>&1; echo exit=$?`
Expected: `exit=0`.

- [ ] **Step 7: Install core for the plugin tasks, then commit**

Run: `./mvnw -q install -DskipAssembly -DskipTests -pl core` (exit 0). Plugins resolve core from the local repo.

```bash
git add core/src/main/java/org/apache/struts2/util/BigDecimalBounds.java core/src/main/java/org/apache/struts2/conversion/impl/NumberConverter.java core/src/test/java/org/apache/struts2/util/BigDecimalBoundsTest.java core/src/test/java/org/apache/struts2/conversion/impl/NumberConverterTest.java core/src/test/java/org/apache/struts2/interceptor/parameter/ParametersInterceptorBigDecimalBoundTest.java
git commit -m "WW-5903 Reject a converted BigDecimal with more integer digits than the bound"
```

---

### Task 2: JSON plugin

**Files:**
- Modify: `plugins/json/src/main/java/org/apache/struts2/json/JSONPopulator.java:129-132`
- Modify: `plugins/json/src/test/java/org/apache/struts2/json/JSONPopulatorTest.java` (JUnit 4; uses the existing test `Bean` with `bigDecimal` and `bigInteger` properties)

**Interfaces:**
- Consumes: `BigDecimalBounds.MAX_NUMBER_LENGTH`, `BigDecimalBounds.exceedsMaxIntegerDigits(Object)`, `BigDecimalBounds.integerDigits(BigDecimal)` (Task 1).

- [ ] **Step 1: Write failing tests** (populate a `Bean` through `populator.populateObject(bean, Map.of("bigDecimal", value))`)

  - `testBigDecimalOverMaxIntegerDigitsIsRejected`: value `"1E100000"` → `JSONException` with a message starting `"Number has too many integer digits"`.
  - `testBigDecimalOverLongStringIsRejected`: value `"1".repeat(1001)` → `JSONException` with message `"Number too long: 1001 characters, the maximum is 1000"`.
  - `testBigIntegerOverLongStringIsRejected`: key `"bigInteger"`, value `"1".repeat(1001)` → `JSONException`, same message.
  - `testBigDecimalWithMaxIntegerDigitsIsAccepted`: `"1" + "0".repeat(339)` binds.
  - `testBigDecimalFromDoubleTokenIsAccepted`: value `Double.valueOf(1.0E300)` binds as `new BigDecimal("1.0E300")`.

- [ ] **Step 2: Run them to verify they fail**

Run: `./mvnw -q test -DskipAssembly -pl plugins/json -Dtest=JSONPopulatorTest > /private/tmp/claude-501/s/536990146829/scratchpad/t2.log 2>&1; echo exit=$?`
Expected: exit≠0. The two over-limit `BigDecimal` tests and the `BigInteger` test fail.

- [ ] **Step 3: Implement**

  In `convert`, keep `value.toString()` in a local variable. In both the `BigDecimal` and `BigInteger` branches, throw `JSONException` with the length message when it is longer than `MAX_NUMBER_LENGTH`, before parsing. In the `BigDecimal` branch, throw `JSONException` with the digit message when the parsed value `exceedsMaxIntegerDigits`. A malformed string keeps today's behaviour, an uncaught `NumberFormatException`.

- [ ] **Step 4: Run the whole JSON plugin to verify it passes**

Run: `./mvnw -q test -DskipAssembly -pl plugins/json > /private/tmp/claude-501/s/536990146829/scratchpad/t2.log 2>&1; echo exit=$?`
Expected: `exit=0`.

- [ ] **Step 5: Commit**

```bash
git add plugins/json/src/main/java/org/apache/struts2/json/JSONPopulator.java plugins/json/src/test/java/org/apache/struts2/json/JSONPopulatorTest.java
git commit -m "WW-5903 Bound the length and integer digits of numbers the JSON plugin binds"
```

---

### Task 3: REST plugin, Jackson JSON and XML

**Files:**
- Create: `plugins/rest/src/main/java/org/apache/struts2/rest/handler/jackson/StrutsBoundedBigDecimalDeserializer.java`
- Modify: `plugins/rest/src/main/java/org/apache/struts2/rest/handler/JacksonJsonHandler.java:43-44`
- Modify: `plugins/rest/src/main/java/org/apache/struts2/rest/handler/JacksonXmlHandler.java:49-54`
- Create: `plugins/rest/src/test/java/org/apache/struts2/rest/handler/AmountBean.java` (a bean with a `BigDecimal amount` getter and setter, shared by Tasks 3 to 5)
- Modify: `plugins/rest/src/test/java/org/apache/struts2/rest/handler/JacksonJsonHandlerTest.java` (JUnit 3 `TestCase`)
- Modify: `plugins/rest/src/test/java/org/apache/struts2/rest/handler/JacksonXmlHandlerTest.java` (JUnit 3 `XWorkTestCase`)

**Interfaces:**
- Consumes: `BigDecimalBounds.exceedsMaxIntegerDigits`, `integerDigits` (Task 1).
- Produces: `public class StrutsBoundedBigDecimalDeserializer extends NumberDeserializers.BigDecimalDeserializer`. It overrides `deserialize(JsonParser, DeserializationContext)`, calls `super`, and throws `ctxt.weirdNumberException(value, BigDecimal.class, <digit message>)` over the limit. A `public static SimpleModule module()` returns `new SimpleModule().addDeserializer(BigDecimal.class, new StrutsBoundedBigDecimalDeserializer())`. Jackson's own `StreamReadConstraints` already caps the number length at 1000.

- [ ] **Step 1: Write failing tests**, all through `handler.toObject(new MockActionInvocation(), reader, new AmountBean())`

  - JSON: `testToObjectRejectsBigDecimalOverMaxIntegerDigits`: `{"amount":1E100000}`, `{"amount":"1E100000"}` and `{"amount":1e100000}` each throw an exception assignable to `IOException` (Jackson's `InvalidFormatException`).
  - JSON: `testToObjectAcceptsBigDecimalWithinBound`: `{"amount":12.50}` → `new BigDecimal("12.50")`, and `{"amount":"1E-100000"}` → `new BigDecimal("1E-100000")`.
  - XML: `testToObjectRejectsBigDecimalOverMaxIntegerDigits`: `<AmountBean><amount>1E100000</amount></AmountBean>` throws `IOException`.
  - XML: `testToObjectAcceptsBigDecimalWithinBound`: `<amount>12.50</amount>` binds.

- [ ] **Step 2: Run them to verify they fail**

Run: `./mvnw -q test -DskipAssembly -pl plugins/rest -Dtest='JacksonJsonHandlerTest,JacksonXmlHandlerTest' > /private/tmp/claude-501/s/536990146829/scratchpad/t3.log 2>&1; echo exit=$?`
Expected: exit≠0. The rejection tests fail because the value binds.

- [ ] **Step 3: Implement** the deserializer and register `StrutsBoundedBigDecimalDeserializer.module()` on both mappers. In `JacksonXmlHandler`, register it after the existing two modules. Order doesn't matter for a `Deserializers` provider, but don't touch the modifier-order comment.

- [ ] **Step 4: Run the whole REST plugin to verify it passes**

Run: `./mvnw -q test -DskipAssembly -pl plugins/rest > /private/tmp/claude-501/s/536990146829/scratchpad/t3.log 2>&1; echo exit=$?`
Expected: `exit=0`. This includes the authorization-context tests, so the bounded deserializer must also work under `AuthorizingValueDeserializer`.

- [ ] **Step 5: Commit**

```bash
git add plugins/rest/src/main/java/org/apache/struts2/rest/handler/jackson/StrutsBoundedBigDecimalDeserializer.java plugins/rest/src/main/java/org/apache/struts2/rest/handler/JacksonJsonHandler.java plugins/rest/src/main/java/org/apache/struts2/rest/handler/JacksonXmlHandler.java plugins/rest/src/test/java/org/apache/struts2/rest/handler/AmountBean.java plugins/rest/src/test/java/org/apache/struts2/rest/handler/JacksonJsonHandlerTest.java plugins/rest/src/test/java/org/apache/struts2/rest/handler/JacksonXmlHandlerTest.java
git commit -m "WW-5903 Bound BigDecimal integer digits in the Jackson REST handlers"
```

---

### Task 4: REST plugin, XStream

**Files:**
- Create: `plugins/rest/src/main/java/org/apache/struts2/rest/handler/xstream/StrutsBoundedBigDecimalConverter.java`
- Modify: `plugins/rest/src/main/java/org/apache/struts2/rest/handler/XStreamHandler.java:74-90` (`createXStream`)
- Modify: `plugins/rest/src/test/java/org/apache/struts2/rest/handler/XStreamHandlerTest.java` (JUnit 3)

**Interfaces:**
- Consumes: `BigDecimalBounds.parseBounded(String)` (Task 1); `AmountBean` (Task 3).
- Produces: `public class StrutsBoundedBigDecimalConverter extends BigDecimalConverter`, overriding `fromString(String)` to return `BigDecimalBounds.parseBounded(str)`. XStream wraps the `NumberFormatException` in a `ConversionException`.

- [ ] **Step 1: Write failing tests.** Give the test's `SimpleAction` `AmountBean` in `allowedClasses()`, and add an `AmountProviderAction extends SimpleAction implements XStreamProvider` whose `createXStream()` returns `new XStream(new StaxDriver())` with alias `"amount-bean"` → `AmountBean`.

  - `testXmlToObjectRejectsBigDecimalOverMaxIntegerDigits`: `<org.apache.struts2.rest.handler.AmountBean><amount>1E100000</amount></org.apache.struts2.rest.handler.AmountBean>` → `ConversionException`. Same for `-1E100000`.
  - `testXmlToObjectRejectsOverLongNumber`: `<amount>` holding `"1".repeat(1001)` → `ConversionException`.
  - `testXmlToObjectAcceptsBigDecimalWithinBound`: `<amount>12.50</amount>` binds.
  - `testProviderBuiltXStreamIsBounded`: with `AmountProviderAction`, `<amount-bean><amount>1E100000</amount></amount-bean>` → `ConversionException`.

- [ ] **Step 2: Run them to verify they fail**

Run: `./mvnw -q test -DskipAssembly -pl plugins/rest -Dtest=XStreamHandlerTest > /private/tmp/claude-501/s/536990146829/scratchpad/t4.log 2>&1; echo exit=$?`
Expected: exit≠0.

- [ ] **Step 3: Implement** the converter. In `createXStream`, call `stream.registerConverter(new StrutsBoundedBigDecimalConverter())` once, after the `if/else` and before the permissions. Registering it later than XStream's default converter makes it take precedence for `BigDecimal`.

- [ ] **Step 4: Run the whole REST plugin to verify it passes**

Run: `./mvnw -q test -DskipAssembly -pl plugins/rest > /private/tmp/claude-501/s/536990146829/scratchpad/t4.log 2>&1; echo exit=$?`
Expected: `exit=0`.

- [ ] **Step 5: Commit**

```bash
git add plugins/rest/src/main/java/org/apache/struts2/rest/handler/xstream/StrutsBoundedBigDecimalConverter.java plugins/rest/src/main/java/org/apache/struts2/rest/handler/XStreamHandler.java plugins/rest/src/test/java/org/apache/struts2/rest/handler/XStreamHandlerTest.java
git commit -m "WW-5903 Bound BigDecimal length and integer digits in the XStream REST handler"
```

---

### Task 5: REST plugin, Juneau

**Files:**
- Create: `plugins/rest/src/main/java/org/apache/struts2/rest/handler/juneau/StrutsBoundedBigDecimalSwap.java`
- Modify: `plugins/rest/src/main/java/org/apache/struts2/rest/handler/JuneauXmlHandler.java:68`
- Modify: `plugins/rest/src/test/java/org/apache/struts2/rest/handler/JuneauXmlHandlerTest.java` (JUnit 3)

**Interfaces:**
- Consumes: `BigDecimalBounds.parseBounded(String)` (Task 1); `AmountBean` (Task 3).
- Produces: `public class StrutsBoundedBigDecimalSwap extends org.apache.juneau.swap.StringSwap<BigDecimal>`, with a public no-arg constructor (Juneau instantiates it), overriding `unswap(BeanSession, String, ClassMeta<?>)` to return `BigDecimalBounds.parseBounded(text)`. The handler's field becomes `XmlParser.create().swaps(StrutsBoundedBigDecimalSwap.class).build()`. The serializer is not changed.

- [ ] **Step 1: Write failing tests**, through `handler.toObject(ai, reader, new AmountBean())`

  - `testXmlToObjectRejectsBigDecimalOverMaxIntegerDigits`: `<object><amount>1E100000</amount></object>` → `IOException` (wrapping Juneau's `ParseException`). Same for `-1E100000`.
  - `testXmlToObjectRejectsOverLongNumber`: `"1".repeat(1001)` → `IOException`.
  - `testXmlToObjectAcceptsBigDecimalWithinBound`: `<amount>12.50</amount>` → `new BigDecimal("12.50")`.

- [ ] **Step 2: Run them to verify they fail**

Run: `./mvnw -q test -DskipAssembly -pl plugins/rest -Dtest=JuneauXmlHandlerTest > /private/tmp/claude-501/s/536990146829/scratchpad/t5.log 2>&1; echo exit=$?`
Expected: exit≠0.

- [ ] **Step 3: Implement** the swap and replace `XmlParser.DEFAULT` in the handler.

- [ ] **Step 4: Run the whole REST plugin plus core to verify it passes**

Run: `./mvnw -q test -DskipAssembly -pl core,plugins/json,plugins/rest > /private/tmp/claude-501/s/536990146829/scratchpad/t5.log 2>&1; echo exit=$?`
Expected: `exit=0`.

- [ ] **Step 5: Commit**

```bash
git add plugins/rest/src/main/java/org/apache/struts2/rest/handler/juneau/StrutsBoundedBigDecimalSwap.java plugins/rest/src/main/java/org/apache/struts2/rest/handler/JuneauXmlHandler.java plugins/rest/src/test/java/org/apache/struts2/rest/handler/JuneauXmlHandlerTest.java
git commit -m "WW-5903 Bound BigDecimal length and integer digits in the Juneau REST handler"
```

---

## After the branch

- `git status` for stray `??` probe files before the last commit. Then code review, `/security-review` with SECURITY.md and THREAT_MODEL.md read, and a PR titled `WW-5903 Bound BigDecimal integer digits where request input is converted`.
- After merge: a behaviour-change line on the 7.6.0 Version Notes draft page (page 467435895).
