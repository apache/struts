# WW-5897 URL Encoder Charset Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `StrutsUrlEncoder` resolves `struts.i18n.encoding` once, with one warning and a UTF-8 fallback, never returns its input unencoded because of an encoding name, and always encodes WebJar path segments as UTF-8.

**Architecture:** `setEncoding` validates the configured name once and stores a known-good charset name. Every method encodes with it. `encode(input, name)` falls back to it when the caller's name is unsupported. The `UrlEncoder.encodePathSegment` interface default pins UTF-8, so `StrutsWebJarUrlProvider` is untouched.

**Tech Stack:** Java 17, JUnit 4, AssertJ, Log4j2 (`org.apache.struts2.test.LogCapture` for log assertions).

**Spec:** `docs/superpowers/specs/2026-12-07-WW-5897-url-encoder-charset-design.md`

## Global Constraints

- The tests are JUnit 4 (`org.junit.Test`), matching `StrutsUrlEncoderTest` and `StrutsWebJarUrlProviderTest`. Never use Jupiter.
- Commit messages start with `WW-5897 ` and end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Default code comments: none. No member-level `@since` on existing types beyond what is already there.
- Don't change the encoding rules (which characters each method encodes). Only the charset changes.
- Build with `./mvnw`, log to a file, and check Maven's exit code. Never trust a grep pipe.

## Review Focus

1. Serializing the encoder: `UrlEncoder extends Serializable`, but `java.nio.charset.Charset` isn't serializable. Store the resolved charset as its **name** (`String`), not as a `Charset` field. This deviates from the spec's wording "keeps a `Charset` field" to avoid a `NotSerializableException` (and Sonar S1948). Task 1 pins this with a round-trip test.
2. An empty or `null` `struts.i18n.encoding` keeps UTF-8 and logs no warning. Pinned in Task 1.
3. `setEncoding` called again with a valid name after an unsupported one: the valid one wins. Pinned in Task 1.
4. `encode(input, null)`: `Charset.forName(null)` throws `IllegalArgumentException`, so the method must fall back, not throw. Pinned in Task 1.
5. Illegal charset names (`IllegalCharsetNameException`, e.g. `"not a charset!"`), as opposed to unsupported ones: same fallback. Pinned in Task 1.

---

### Task 1: Resolve the charset once in `StrutsUrlEncoder`

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/url/StrutsUrlEncoder.java`
- Test: `core/src/test/java/org/apache/struts2/url/StrutsUrlEncoderTest.java`
- Test: `core/src/test/java/org/apache/struts2/webjars/StrutsWebJarUrlProviderTest.java`

**Interfaces:**
- Consumes: `UrlPercentEncoding.encodeFragment(String, Charset)` and `UrlPercentEncoding.encodeInvalid(String, Charset)` (existing).
- Produces: unchanged public API — `setEncoding(String)`, `encode(String)`, `encode(String, String)`, `encodeFragment(String)`, `encodeUrl(String)`.

- [ ] **Step 1: Write the failing tests in `StrutsUrlEncoderTest`**

Change the existing `testEncodeException` expectation from `"a b"` to `"a+b"`. Add the following, using `LogCapture` (`try (LogCapture logs = new LogCapture(StrutsUrlEncoder.class))`) and `org.apache.logging.log4j.Level`:

```java
@Test
public void unsupportedEncodingEncodesEverythingAndWarnsOnce() {
    try (LogCapture logs = new LogCapture(StrutsUrlEncoder.class)) {
        encoder.setEncoding("UNKNOWN-8");
        for (int i = 0; i < 2; i++) {
            assertEquals("a+b%C3%A9", encoder.encode("a bé"));
            assertEquals("a%20b%3B%C3%A9", encoder.encodePathSegment("a b;é"));
            assertEquals("a%20b%C3%A9", encoder.encodeFragment("a bé"));
            assertEquals("a%20b%C3%A9", encoder.encodeUrl("a bé"));
        }
        assertEquals(1, logs.messages(Level.WARN).size());
    }
}

@Test
public void illegalEncodingNameFallsBackToUtf8() {
    encoder.setEncoding("not a charset!");
    assertEquals("%C3%A9", encoder.encode("é"));
}

@Test
public void emptyOrNullEncodingKeepsUtf8WithoutWarning() {
    try (LogCapture logs = new LogCapture(StrutsUrlEncoder.class)) {
        encoder.setEncoding("");
        encoder.setEncoding(null);
        assertEquals("%C3%A9", encoder.encode("é"));
        assertEquals(0, logs.messages(Level.WARN).size());
    }
}

@Test
public void validEncodingReplacesEarlierFallback() {
    encoder.setEncoding("UNKNOWN-8");
    encoder.setEncoding("ISO-8859-1");
    assertEquals("%E9", encoder.encode("é"));
}

@Test
public void explicitUnsupportedEncodingUsesConfiguredCharset() {
    encoder.setEncoding("ISO-8859-1");
    assertEquals("%E9", encoder.encode("é", "UNKNOWN-8"));
    assertEquals("%E9", encoder.encode("é", null));
}

@Test
public void survivesSerialization() throws Exception
// setEncoding("ISO-8859-1"); serialize + deserialize with ObjectOutputStream/ObjectInputStream
// over a byte array; assertEquals("%E9", copy.encode("é"));
```

- [ ] **Step 2: Write the ticket's WebJar test in `StrutsWebJarUrlProviderTest`**

```java
@Test
public void encodesSemicolonAndSpaceTheSameUnderUnsupportedEncoding() {
    String utf8 = provider.resolveUrl("ww5866-test/theme;dark.css", request).orElseThrow();
    String spaced = provider.resolveUrl("jquery/dir one/a b;c.js", request).orElseThrow();

    StrutsUrlEncoder unsupported = new StrutsUrlEncoder();
    unsupported.setEncoding("UNKNOWN-8");
    provider.setUrlEncoder(unsupported);

    assertThat(utf8).isEqualTo("/myapp/static/webjars/ww5866-test/1.0.0/theme%3Bdark.css");
    assertThat(spaced).endsWith("/dir%20one/a%20b%3Bc.js");
    assertThat(provider.resolveUrl("ww5866-test/theme;dark.css", request)).hasValue(utf8);
    assertThat(provider.resolveUrl("jquery/dir one/a b;c.js", request)).hasValue(spaced);
}
```

- [ ] **Step 3: Run the tests to verify they fail**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='StrutsUrlEncoderTest,StrutsWebJarUrlProviderTest' > /private/tmp/claude-501/s/873135128621/scratchpad/ww5897-t1.log 2>&1; echo exit=$?`
Expected: exit≠0. `unsupportedEncodingEncodesEverythingAndWarnsOnce`, `illegalEncodingNameFallsBackToUtf8`, `explicitUnsupportedEncodingUsesConfiguredCharset`, `testEncodeException` and the WebJar test fail (unencoded output or more than one warning). `survivesSerialization` may already pass.

- [ ] **Step 4: Implement in `StrutsUrlEncoder`**

- Replace the `encoding` field with `private String charsetName = StandardCharsets.UTF_8.name();`.
- `setEncoding(String)`: if not empty, `charsetName = Charset.forName(encoding).name()`. On `IllegalArgumentException`, `LOG.warn` once with the rejected name and keep UTF-8 (`charsetName = UTF_8.name()`, so a later valid call still replaces it, and an unsupported one after a valid one falls back to UTF-8).
- Private `Charset charset()` returns `Charset.forName(charsetName)`. The name is already validated, so it never throws and never warns.
- `encode(String)` → `URLEncoder.encode(input, charset())`.
- `encode(String, String)`: resolve the given name with `Charset.forName`. On `IllegalArgumentException`, log a warning and use `charset()`. Encode with `URLEncoder.encode(input, Charset)`, which removes the `UnsupportedEncodingException` catch.
- `encodeFragment` / `encodeUrl` pass `charset()`. Remove the old warning-per-call helper.

- [ ] **Step 5: Run the tests to verify they pass**

Run: same command as Step 3.
Expected: `exit=0`. All of `StrutsUrlEncoderTest` and `StrutsWebJarUrlProviderTest` pass.

- [ ] **Step 6: Commit**

```bash
git add core/src/main/java/org/apache/struts2/url/StrutsUrlEncoder.java \
  core/src/test/java/org/apache/struts2/url/StrutsUrlEncoderTest.java \
  core/src/test/java/org/apache/struts2/webjars/StrutsWebJarUrlProviderTest.java
git commit -m "WW-5897 Resolve the URL encoding charset once in StrutsUrlEncoder"
```

### Task 2: Always encode WebJar path segments as UTF-8

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/url/UrlEncoder.java` (the `encodePathSegment` default and its Javadoc)
- Test: `core/src/test/java/org/apache/struts2/url/StrutsUrlEncoderTest.java`
- Test: `core/src/test/java/org/apache/struts2/webjars/StrutsWebJarUrlProviderTest.java`

**Interfaces:**
- Consumes: `UrlEncoder.encode(String input, String encoding)`. After Task 1, `StrutsUrlEncoder` never returns unencoded input from it.
- Produces: `default String encodePathSegment(String input)` — `null` for `null`; otherwise UTF-8 percent-encoding with `+` → `%20`, independent of `struts.i18n.encoding`.

- [ ] **Step 1: Write the failing tests**

In `StrutsUrlEncoderTest`:

```java
@Test
public void encodePathSegmentAlwaysUsesUtf8() {
    encoder.setEncoding("ISO-8859-2");
    assertEquals("%C3%A9%20x", encoder.encodePathSegment("é x"));
    assertEquals("%E9+x", encoder.encode("é x"));
}
```

In `StrutsWebJarUrlProviderTest`:

```java
@Test
public void encodesNonAsciiFileNamesAsUtf8UnderAnyEncoding() {
    String utf8 = provider.resolveUrl("jquery/dir one/café;x.js", request).orElseThrow();
    StrutsUrlEncoder iso = new StrutsUrlEncoder();
    iso.setEncoding("ISO-8859-2");
    provider.setUrlEncoder(iso);

    assertThat(utf8).endsWith("/dir%20one/caf%C3%A9%3Bx.js");
    assertThat(provider.resolveUrl("jquery/dir one/café;x.js", request)).hasValue(utf8);
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='StrutsUrlEncoderTest,StrutsWebJarUrlProviderTest' > /private/tmp/claude-501/s/873135128621/scratchpad/ww5897-t2.log 2>&1; echo exit=$?`
Expected: exit≠0. Both new tests fail with `%E9` where `%C3%A9` is expected.

- [ ] **Step 3: Implement `UrlEncoder.encodePathSegment`**

The body becomes `input == null ? null : encode(input, StandardCharsets.UTF_8.name()).replace("+", "%20")`. In the Javadoc, add that the segment is always encoded as UTF-8, whatever the default encoding, because servlet containers decode request paths as UTF-8.

- [ ] **Step 4: Run the tests to verify they pass**

Run: same command as Step 2.
Expected: `exit=0`. `thirdPartyEncoderGetsDefaults` still passes.

- [ ] **Step 5: Run the wider affected tests**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='StrutsUrlEncoderTest,StrutsWebJarUrlProviderTest,WebJarTest,DefaultStaticContentLoaderWebJarTest,URLTagTest,*QueryStringBuilder*Test,*UrlHelper*Test' -Dsurefire.failIfNoSpecifiedTests=false > /private/tmp/claude-501/s/873135128621/scratchpad/ww5897-wide.log 2>&1; echo exit=$?`
Expected: `exit=0`.

- [ ] **Step 6: Commit**

```bash
git add core/src/main/java/org/apache/struts2/url/UrlEncoder.java \
  core/src/test/java/org/apache/struts2/url/StrutsUrlEncoderTest.java \
  core/src/test/java/org/apache/struts2/webjars/StrutsWebJarUrlProviderTest.java
git commit -m "WW-5897 Always encode WebJar path segments as UTF-8"
```
