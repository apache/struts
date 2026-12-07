# WW-5895 URL tag encoding — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `s:url` percent-encodes its `value` (invalid characters only) and `anchor` (fragment rules), using
new methods on the replaceable `UrlEncoder` bean, which `StrutsWebJarUrlProvider` also adopts.

**Architecture:** Three `default` methods on `org.apache.struts2.url.UrlEncoder`; the character-table work
lives in a package-private helper so the interface defaults (UTF-8) and `StrutsUrlEncoder` (configured
charset) share one implementation. `ServletUrlRenderer.renderUrl` applies them; WebJars switches its private
helper to the bean.

**Tech Stack:** Java 17, Struts DI (`@Inject`), JUnit 4 + JUnit 3-style `XWorkTestCase`, AssertJ.

**Spec:** `docs/superpowers/specs/2026-12-07-WW-5895-url-tag-encoding-design.md`

## Global Constraints

- Worktree `.worktrees/WW-5895`, branch `WW-5895-url-tag-encoding`; every commit message starts `WW-5895 `.
- Space is always `%20`, never `+`, in the new methods.
- Percent-encoding uses uppercase hex (`%3C`, not `%3c`).
- This is URL encoding, never HTML escaping.
- `null` input to any new method returns `null`.
- Match each test file's existing style: `StrutsUrlEncoderTest` and `StrutsWebJarUrlProviderTest` are JUnit 4
  (`@Test`); `URLTagTest` is JUnit 3 (`public void testXxx()`, no annotation).
- No null guard for the injected `UrlEncoder` in production code; tests that use `new` inject one.
- No member-level `@since` on the new helper class; new methods on the existing interface get `@since 7.6.0`.
- Run Maven as `./mvnw ... -DskipAssembly`, log to a file, and check the exit code.

## Review Focus

1. Anchor that itself contains `#` → must become `%23`, else the browser sees a second fragment. (Task 1 test.)
2. Lone or malformed `%` (`50%`, `%zz`) in an anchor → `%25`; a valid `%2F` stays. (Task 1 test.)
3. Non-ASCII anchor with `struts.i18n.encoding=ISO-8859-1` → bytes in that charset (`é` → `%E9`), UTF-8 by
   default (`%C3%A9`). (Task 1 test.)
4. `s:url` with neither `value` nor `action` and no action invocation → `encodeUrl(null)` must not throw.
   (Task 1 null test; Task 2 relies on it.)
5. A third-party `UrlEncoder` that implements only the two abstract methods → gets working defaults.
   (Task 1 test.)

---

### Task 1: Encoding methods on `UrlEncoder`

**Files:**
- Create: `core/src/main/java/org/apache/struts2/url/UrlPercentEncoding.java` (package-private final class)
- Modify: `core/src/main/java/org/apache/struts2/url/UrlEncoder.java`
- Modify: `core/src/main/java/org/apache/struts2/url/StrutsUrlEncoder.java`
- Test: `core/src/test/java/org/apache/struts2/url/StrutsUrlEncoderTest.java`

**Interfaces:**
- Produces, on `UrlEncoder` (all `default`, `@since 7.6.0`):
  - `String encodePathSegment(String input)` — body: `encode(input).replace("+", "%20")` (null → null).
    Not overridden in `StrutsUrlEncoder`.
  - `String encodeFragment(String input)` — default: `UrlPercentEncoding.encodeFragment(input, UTF_8)`.
  - `String encodeUrl(String input)` — default: `UrlPercentEncoding.encodeInvalid(input, UTF_8)`.
- Produces, `UrlPercentEncoding` (package-private, static only, private constructor):
  - `static String encodeFragment(String input, Charset charset)` — keeps RFC 3986 fragment characters:
    `A-Z a-z 0-9 - . _ ~ ! $ & ' ( ) * + , ; = : @ / ?`, and `%` only when followed by two hex digits;
    every other character is encoded as the `%XX` bytes of that character in `charset`.
  - `static String encodeInvalid(String input, Charset charset)` — encodes only: space, `"`, `<`, `>`,
    backtick, `{`, `}`, `|`, `\`, `^`, control characters (`< 0x20` and `0x7F`), and non-ASCII (bytes in
    `charset`). Everything else, `%` and `#` included, is kept.
- `StrutsUrlEncoder` overrides `encodeFragment` / `encodeUrl` to pass `Charset` resolved from its `encoding`
  field; an unsupported name logs a warning and falls back to UTF-8 (same tone as the existing `encode`).

- [ ] **Step 1: Write the failing tests** in `StrutsUrlEncoderTest` (JUnit 4, existing `encoder` field):

```java
@Test public void encodeFragmentEncodesInvalidCharacters() {
    assertEquals("a%20b%22x", encoder.encodeFragment("a b\"x"));
}
@Test public void encodeFragmentKeepsHashRouteAndQuery() {
    assertEquals("/users/1?tab=a", encoder.encodeFragment("/users/1?tab=a"));
}
@Test public void encodeFragmentKeepsValidPercentEscapes() {
    assertEquals("a%20b", encoder.encodeFragment("a%20b"));
}
@Test public void encodeFragmentEncodesLonePercent() {
    assertEquals("50%25%25zz", encoder.encodeFragment("50%%zz"));
}
@Test public void encodeFragmentEncodesHash() {
    assertEquals("a%23b", encoder.encodeFragment("a#b"));
}
@Test public void encodeFragmentUsesUtf8ByDefault() {
    assertEquals("%C3%A9", encoder.encodeFragment("é"));
}
@Test public void encodeFragmentUsesConfiguredEncoding() {
    encoder.setEncoding("ISO-8859-1");
    assertEquals("%E9", encoder.encodeFragment("é"));
}
@Test public void encodeUrlKeepsValidAbsoluteUrl() {
    assertEquals("https://example.org/a%20b/c;x=1/d.html",
        encoder.encodeUrl("https://example.org/a%20b/c;x=1/d.html"));
}
@Test public void encodeUrlEncodesOnlyInvalidCharacters() {
    assertEquals("dir/a%20b%22x%3C%3E%60%7B%7D%7C%5C%5E.html#s",
        encoder.encodeUrl("dir/a b\"x<>`{}|\\^.html#s"));
}
@Test public void encodeUrlEncodesControlCharacters() {
    assertEquals("a%0Ab%09c%7F", encoder.encodeUrl("a\nb\tc\u007F"));
}
@Test public void encodePathSegmentMatchesWebJarRules() {
    assertEquals("a%20b%2F%3Bc%25%7E*", encoder.encodePathSegment("a b/;c%~*"));
}
@Test public void newMethodsReturnNullForNull() {
    assertNull(encoder.encodeFragment(null));
    assertNull(encoder.encodeUrl(null));
    assertNull(encoder.encodePathSegment(null));
}
@Test public void thirdPartyEncoderGetsDefaults() {
    UrlEncoder custom = new UrlEncoder() {
        public String encode(String input, String encoding) { return encoder.encode(input, encoding); }
        public String encode(String input) { return encoder.encode(input); }
    };
    assertEquals("a%20b", custom.encodeFragment("a b"));
    assertEquals("a%20b", custom.encodeUrl("a b"));
    assertEquals("a%20b", custom.encodePathSegment("a b"));
}
```

- [ ] **Step 2: Run, expect compile failure** (methods don't exist)

Run: `./mvnw test -DskipAssembly -pl core -Dtest=StrutsUrlEncoderTest > /private/tmp/claude-501/s/483839661029/scratchpad/t1.log 2>&1; echo $?`
Expected: non-zero, `cannot find symbol ... encodeFragment`.

- [ ] **Step 3: Implement** `UrlPercentEncoding`, the three defaults on `UrlEncoder`, and the two overrides in
  `StrutsUrlEncoder`, per the Interfaces block. Walk the input by code point; encode a code point by
  `new String(Character.toChars(cp)).getBytes(charset)` and emit each byte as `%XX`. Use a `boolean[128]`
  (or `BitSet`) for each keep-table.

- [ ] **Step 4: Run, expect pass** — same command, exit code `0`, `Tests run: N, Failures: 0, Errors: 0`.

- [ ] **Step 5: Commit**

```bash
git add core/src/main/java/org/apache/struts2/url/UrlPercentEncoding.java \
  core/src/main/java/org/apache/struts2/url/UrlEncoder.java \
  core/src/main/java/org/apache/struts2/url/StrutsUrlEncoder.java \
  core/src/test/java/org/apache/struts2/url/StrutsUrlEncoderTest.java
git commit -m "WW-5895 Add fragment, URL and path-segment encoding to UrlEncoder"
```

---

### Task 2: URL tag encodes `value` and `anchor`

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/components/ServletUrlRenderer.java` (`renderUrl`, ~L96-110;
  new setter next to `setUrlHelper` ~L62)
- Test: `core/src/test/java/org/apache/struts2/views/jsp/URLTagTest.java`

**Interfaces:**
- Consumes: `UrlEncoder.encodeUrl(String)`, `UrlEncoder.encodeFragment(String)` from Task 1.
- Produces: `@Inject public void setUrlEncoder(UrlEncoder urlEncoder)` on `ServletUrlRenderer`.

- [ ] **Step 1: Write the failing tests** in `URLTagTest` (JUnit 3 style; `setUp` gives `tag`, `writer`,
  `request`; follow `testAnchor` ~L736 and the action+anchor test ~L860 for setup):

  - `testValueIsUrlEncoded`: `tag.setValue("dir/a b\"x.html")` → `writer.toString()` is
    `"dir/a%20b%22x.html"`.
  - `testAnchorIsUrlEncoded`: value `"list.action"`, anchor `"a b\"x"` → `"list.action#a%20b%22x"`.
  - `testValueAndAnchorEncodedWithVar`: same value/anchor as above plus `tag.setVar("u")` → `writer` is empty,
    `request.getAttribute("u")` and `stack.findValue("#u")` (or how existing `var` tests read it) equal
    `"dir/a%20b%22x.html#a%20b%22x"` with value `"dir/a b\"x.html"`.
  - `testAbsoluteValueWithEscapesAndPathParamsUnchanged`: value
    `"https://example.org/a%20b/c;x=1/d.html"` → output identical.
  - `testAnchorWithNestedParam`: value `"list.action"`, anchor `"a b\"x"`, nested `ParamTag` `p` =
    `%{'a b"x'}` (use the `ParamTag` pattern at ~L866) → `"list.action?p=a+b%22x#a%20b%22x"`.
  - `testAnchorWithAction`: copy the action+anchor test at ~L860 with anchor `"a b\"x"`; assert the output
    ends with `"#a%20b%22x"` and its prefix equals what that test produces today.
  - `testHashRouteAnchorUnchanged`: value `"app.html"`, anchor `"/users/1"` → `"app.html#/users/1"`.

- [ ] **Step 2: Run, expect failures** on the encoded expectations (the hash-route and absolute-URL tests may
  already pass)

Run: `./mvnw test -DskipAssembly -pl core -Dtest=URLTagTest > /private/tmp/claude-501/s/483839661029/scratchpad/t2.log 2>&1; echo $?`
Expected: non-zero; failures show `dir/a b"x.html` / `#a b"x` as actual.

- [ ] **Step 3: Implement** in `renderUrl`: in the `else` branch, pass `urlEncoder.encodeUrl(_value)` to `buildUrl`
  (after the existing `?` strip); wrap the evaluated anchor: `result += '#' + urlEncoder.encodeFragment(anchor)`. Add the `@Inject` setter.

- [ ] **Step 4: Run, expect pass** — same command, exit `0`; all 60 pre-existing `URLTagTest` tests still pass
  unchanged.

- [ ] **Step 5: Run neighbouring tag tests**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='AnchorTagTest,FormTagTest,ServletUrlRendererTest,URLTagTest' > /private/tmp/claude-501/s/483839661029/scratchpad/t2b.log 2>&1; echo $?`
Expected: exit `0` (drop any name that doesn't exist; Surefire fails on an unmatched pattern only with
`-Dsurefire.failIfNoSpecifiedTests`, which is not set).

- [ ] **Step 6: Commit**

```bash
git add core/src/main/java/org/apache/struts2/components/ServletUrlRenderer.java \
  core/src/test/java/org/apache/struts2/views/jsp/URLTagTest.java
git commit -m "WW-5895 Percent-encode value and anchor in the URL tag"
```

---

### Task 3: WebJars use the `UrlEncoder` bean

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/webjars/StrutsWebJarUrlProvider.java` (`encodeSegments`
  ~L119, add setter beside the other `@Inject` setters)
- Modify tests that `new StrutsWebJarUrlProvider()`:
  `core/src/test/java/org/apache/struts2/webjars/StrutsWebJarUrlProviderTest.java:39`,
  `core/src/test/java/org/apache/struts2/components/WebJarTest.java:93,112,147`,
  `core/src/test/java/org/apache/struts2/dispatcher/DefaultStaticContentLoaderWebJarTest.java:74,107`

**Interfaces:**
- Consumes: `UrlEncoder.encodePathSegment(String)` from Task 1.
- Produces: `@Inject public void setUrlEncoder(UrlEncoder urlEncoder)` on `StrutsWebJarUrlProvider`.

- [ ] **Step 1: Make the tests inject the encoder** — each `new StrutsWebJarUrlProvider()` gets
  `setUrlEncoder(new StrutsUrlEncoder())` (in `WebJarTest`, introduce a small local helper if three copies get
  noisy). No expectation changes.

- [ ] **Step 2: Run, expect compile failure** (`setUrlEncoder` doesn't exist)

Run: `./mvnw test -DskipAssembly -pl core -Dtest='StrutsWebJarUrlProviderTest,WebJarTest,DefaultStaticContentLoaderWebJarTest' > /private/tmp/claude-501/s/483839661029/scratchpad/t3.log 2>&1; echo $?`
Expected: non-zero, `cannot find symbol ... setUrlEncoder`.

- [ ] **Step 3: Implement** — add the setter; `encodeSegments` becomes an instance method mapping each segment
  through `urlEncoder.encodePathSegment`; drop the now-unused `URLEncoder` / `StandardCharsets` imports.

- [ ] **Step 4: Run, expect pass** — same command, exit `0`; `encodesFilePathWithoutChangingSegmentSeparators`
  and `encodesSemicolonInUrlButKeepsItInResourcePath` pass with their merged expectations untouched.

- [ ] **Step 5: Full core test run**

Run: `./mvnw test -DskipAssembly -pl core > /private/tmp/claude-501/s/483839661029/scratchpad/core.log 2>&1; echo $?`
Expected: exit `0`. (`DateTest.testJavaSqlDate` is fixed on main; any other red is real.)

- [ ] **Step 6: Commit**

```bash
git add core/src/main/java/org/apache/struts2/webjars/StrutsWebJarUrlProvider.java \
  core/src/test/java/org/apache/struts2/webjars/StrutsWebJarUrlProviderTest.java \
  core/src/test/java/org/apache/struts2/components/WebJarTest.java \
  core/src/test/java/org/apache/struts2/dispatcher/DefaultStaticContentLoaderWebJarTest.java
git commit -m "WW-5895 Encode WebJar path segments through the UrlEncoder bean"
```

---

## After the branch (not tasks)

- Code review, `/security-review` + `SECURITY.md`/`THREAT_MODEL.md` read, then PR `WW-5895 ...`.
- After merge: one Breaking-changes line on the 7.6.0 Version Notes draft page (raw spaces/quotes in `value` or
  `anchor` are now percent-encoded; WebJar URLs follow `struts.i18n.encoding`).
