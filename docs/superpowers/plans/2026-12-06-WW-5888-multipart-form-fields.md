# WW-5888 Align multipart form field handling — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `jakarta` and `jakarta-stream` treat normal form fields identically on 7.x and on 6.x (same limit unit per line, same charset, `-1` = no limit, rejected field → `null`), and the File Upload docs say so.

**Architecture:** 7.x — one bounded, charset-aware reader `readFormField` in `AbstractMultiPartRequest` used by both parsers; one "negative = no limit" rule. 6.x — byte-based reading unchanged; fix `-1` and the stream parser's charset. Docs in the struts-site repo.

**Tech Stack:** Java (7.x: 17, 6.x: 8), commons-fileupload2 (7.x) / commons-fileupload 1.x (6.x), JUnit 4 + AssertJ (7.x tests), JUnit 3/4 mixed (6.x tests).

**Spec:** `docs/superpowers/specs/2026-12-06-WW-5888-multipart-form-fields-design.md`

## Global Constraints

- 7.x counts `struts.multipart.maxStringLength` in **characters**; 6.x keeps **bytes**. Never change the 6.x unit.
- A negative `maxStringLength` (and `null`) means no limit, on both lines, in both parsers.
- Rejected field → `getParameterValues(name)` returns `null`; the error key stays `struts.messages.upload.error.parameter.too.long` with args `{fieldName, maxStringLength, actualLength}`.
- Protected method signatures `JakartaMultiPartRequest#processNormalFormField(DiskFileItem, Charset)`, `JakartaStreamMultiPartRequest#processFileItemAsFormField(FileItemInput)` (7.x) and `processFileItemStreamAsFormField(FileItemStream)` (6.x) stay unchanged.
- New member on existing class gets `@since 7.6.0` in its Javadoc. No placeholder TODOs.
- Commit messages: `WW-5888 <type>(core): ...`, ending with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Stage explicit paths only (never `git add -A`, never `git stash`).
- Run Maven as `./mvnw ... -DskipAssembly`, logging to a file and checking the exit code, not a grep.

## Review Focus

1. Field length exactly equal to the limit — accepted by both parsers (7.x Task 1, 6.x Task 4).
2. Empty field (`""`) — still bound as `""` by `jakarta` after its `getSize() == 0` branch is removed (Task 2).
3. Same field name sent twice, first value oversized, second short — `getParameterValues` is `["short"]` in both parsers (Task 2).
4. Request with no character encoding — both 7.x parsers fall back to `struts.i18n.encoding` (`defaultEncoding`) (Task 3).
5. Multi-byte text under a character limit but over it in bytes — accepted on 7.x by both parsers (Task 2).

---

## 7.x — worktree `.worktrees/WW-5888`, branch `WW-5888-multipart-form-fields`

Paths below are under `core/src/main/java/org/apache/struts2/dispatcher/multipart/` (main) and
`core/src/test/java/org/apache/struts2/dispatcher/multipart/` (test).
Test command for the package: `./mvnw test -DskipAssembly -pl core -Dtest='*MultiPartRequest*Test' > /private/tmp/claude-501/s/225669552572/scratchpad/mvn.log 2>&1; echo $?` (exit 0 = pass).

### Task 1: Shared `readFormField` and the `-1` rule

**Files:**
- Modify: `AbstractMultiPartRequest.java` (add `readFormField`, guard in `exceedsMaxStringLength(String, long)`, `maxStringLengthCap()`)
- Modify: `JakartaStreamMultiPartRequest.java` (delete private `readStream`, call `readFormField` with `StandardCharsets.UTF_8` for now — Task 3 swaps the charset)
- Test: `AbstractMultiPartRequestTest.java`, `JakartaStreamMultiPartRequestTest.java`

**Interfaces:**
- Produces: `protected long readFormField(InputStream inputStream, Charset charset, StringBuilder result, long maxLength) throws IOException` — decodes with `charset`, appends at most `maxLength` chars to `result`, reads to end of stream, returns total char count, closes `inputStream`.
- Produces: `protected long maxStringLengthCap()` (Javadoc `@since 7.6.0`) — `Long.MAX_VALUE` when `maxStringLength` is `null` or negative, else `maxStringLength`.
- Produces: `exceedsMaxStringLength(String, long)` returns `false` when `maxStringLength` is `null` or negative.

- [ ] **Step 1: Move the `readStream` tests.** Cut `readStreamProperlyHandlesResources`, `readStreamKeepsAtMostMaxLengthCharacters`, `readStreamCountsCharactersNotBytes`, `readStreamHandlesExceptionsProperly`, `readStreamHandlesEmptyStream`, `readStreamHandlesLargeData` and the reflective `readStream` helper from `JakartaStreamMultiPartRequestTest` into `AbstractMultiPartRequestTest`, renamed `readFormField*`, calling `multiPart.readFormField(input, StandardCharsets.UTF_8, result, max)` directly (no reflection; `readFormFieldHandlesExceptionsProperly` asserts `IOException` "Simulated stream failure" directly). Add:

```java
@Test
public void readFormFieldDecodesWithGivenCharset() throws IOException {
    InputStream input = new ByteArrayInputStream("zażółć".getBytes(Charset.forName("ISO-8859-2")));
    StringBuilder result = new StringBuilder();
    assertThat(multiPart.readFormField(input, Charset.forName("ISO-8859-2"), result, Long.MAX_VALUE)).isEqualTo(6L);
    assertThat(result.toString()).isEqualTo("zażółć");
}

@Test
public void negativeMaxStringLengthDisablesTheLimit() throws IOException {
    mockRequest.setContent((formField("longText", "very long text") + endline + "--" + boundary + "--")
            .getBytes(StandardCharsets.UTF_8));
    multiPart.setMaxStringLength("-1");
    multiPart.parse(mockRequest, tempDir);
    assertThat(multiPart.getErrors()).isEmpty();
    assertThat(multiPart.getParameterValues("longText")).containsExactly("very long text");
}

@Test
public void fieldAtMaxStringLengthIsAccepted() throws IOException {
    mockRequest.setContent((formField("text", "0123456789") + endline + "--" + boundary + "--")
            .getBytes(StandardCharsets.UTF_8));
    multiPart.setMaxStringLength("10");
    multiPart.parse(mockRequest, tempDir);
    assertThat(multiPart.getErrors()).isEmpty();
    assertThat(multiPart.getParameterValues("text")).containsExactly("0123456789");
}
```

- [ ] **Step 2: Run, expect FAIL** — compile error (`readFormField` undefined).
- [ ] **Step 3: Implement** `readFormField`, `maxStringLengthCap()` and the guard in `AbstractMultiPartRequest`; in `JakartaStreamMultiPartRequest` replace `readStream(..., maxStringLength != null ? maxStringLength : Long.MAX_VALUE)` with `readFormField(fileItemInput.getInputStream(), StandardCharsets.UTF_8, fieldValue, maxStringLengthCap())` and delete `readStream`. Fix the Javadoc `@see` links that named `readStream`.
- [ ] **Step 4: Run the package tests, expect PASS** (exit 0).
- [ ] **Step 5: Commit** — `WW-5888 fix(core): share a bounded form field reader and treat a negative maxStringLength as no limit`.

### Task 2: `jakarta` reads fields through `readFormField`; rejected field → `null`

**Files:**
- Modify: `JakartaMultiPartRequest.java` — `processNormalFormField(DiskFileItem, Charset)`
- Test: `AbstractMultiPartRequestTest.java`, `JakartaMultiPartRequestTest.java`

**Interfaces:**
- Consumes: `readFormField(InputStream, Charset, StringBuilder, long)`, `maxStringLengthCap()` from Task 1.

- [ ] **Step 1: Write failing tests.** Also move `maxStringLengthReportsActualLengthOfLargeField` unchanged from `JakartaStreamMultiPartRequestTest` into `AbstractMultiPartRequestTest`, so it runs against `jakarta` too.

```java
// AbstractMultiPartRequestTest
@Test
public void rejectedFieldIsAbsent() throws IOException {   // item 5
    mockRequest.setContent((formField("longText", "very long text") + endline + "--" + boundary + "--")
            .getBytes(StandardCharsets.UTF_8));
    multiPart.setMaxStringLength("10");
    multiPart.parse(mockRequest, tempDir);
    assertThat(multiPart.getParameterValues("longText")).isNull();
}

@Test
public void rejectedValueDoesNotDropOtherValuesOfSameField() throws IOException {
    mockRequest.setContent((formField("multi", "very long text") + formField("multi", "short")
            + endline + "--" + boundary + "--").getBytes(StandardCharsets.UTF_8));
    multiPart.setMaxStringLength("10");
    multiPart.parse(mockRequest, tempDir);
    assertThat(multiPart.getParameterValues("multi")).containsExactly("short");
}

@Test
public void emptyFieldIsBoundAsEmptyString() throws IOException {
    mockRequest.setContent((formField("empty", "") + endline + "--" + boundary + "--")
            .getBytes(StandardCharsets.UTF_8));
    multiPart.parse(mockRequest, tempDir);
    assertThat(multiPart.getParameterValues("empty")).containsExactly("");
}

@Test
public void maxStringLengthCountsCharactersNotBytes() throws IOException {
    mockRequest.setContent((formField("text", "ąęś") + endline + "--" + boundary + "--")
            .getBytes(StandardCharsets.UTF_8));
    multiPart.setMaxStringLength("3");
    multiPart.parse(mockRequest, tempDir);
    assertThat(multiPart.getErrors()).isEmpty();
    assertThat(multiPart.getParameterValues("text")).containsExactly("ąęś");
}

// JakartaMultiPartRequestTest — item 1: oversized field is never fully decoded
@Test
public void oversizedFieldIsReadOnlyUpToTheLimit() throws IOException {
    // subclass JakartaMultiPartRequest overriding readFormField: call super, record result.length()
    // parse formField("longText", "x".repeat(100_000)) with setMaxStringLength("10")
    // assert: recorded lengths == [10], getParameterValues("longText") is null,
    //         error args == {"longText", 10L, 100_000L}
}
```

- [ ] **Step 2: Run, expect FAIL** — `rejectedFieldIsAbsent` (empty array from `jakarta`), `oversizedFieldIsReadOnlyUpToTheLimit` (no `readFormField` call).
- [ ] **Step 3: Implement.** In `processNormalFormField`: read `item.getInputStream()` via `readFormField(..., charset, value, maxStringLengthCap())`; return on `exceedsMaxStringLength(fieldName, length)`; only then `parameters.computeIfAbsent(fieldName, ...).add(value.toString())`. Remove the `getSize() == 0` branch and the redundant `parameters.put`. Update the method Javadoc steps and `@see` to `readFormField` / `exceedsMaxStringLength(String, long)`. Leave `exceedsMaxStringLength(String, String)` in place (protected API).
- [ ] **Step 4: Run the package tests, expect PASS** (exit 0).
- [ ] **Step 5: Commit** — `WW-5888 fix(core): bound form field decoding in the jakarta parser and drop rejected fields`.

### Task 3: `jakarta-stream` decodes with the request charset

**Files:**
- Modify: `JakartaStreamMultiPartRequest.java` — private `Charset charset` field set in `processUpload` from `readCharsetEncoding(request)`; used in `processFileItemAsFormField`
- Test: `AbstractMultiPartRequestTest.java`

- [ ] **Step 1: Write failing tests.**

```java
@Test
public void fieldIsDecodedWithRequestEncoding() throws IOException {
    Charset latin2 = Charset.forName("ISO-8859-2");
    mockRequest.setCharacterEncoding(latin2.name());
    mockRequest.setContent((formField("text", "zażółć") + endline + "--" + boundary + "--").getBytes(latin2));
    multiPart.parse(mockRequest, tempDir);
    assertThat(multiPart.getParameterValues("text")).containsExactly("zażółć");
}

@Test
public void fieldFallsBackToDefaultEncoding() throws IOException {
    Charset latin2 = Charset.forName("ISO-8859-2");
    mockRequest.setCharacterEncoding(null);
    multiPart.setDefaultEncoding(latin2.name());
    mockRequest.setContent((formField("text", "zażółć") + endline + "--" + boundary + "--").getBytes(latin2));
    multiPart.parse(mockRequest, tempDir);
    assertThat(multiPart.getParameterValues("text")).containsExactly("zażółć");
}
```

- [ ] **Step 2: Run, expect FAIL** for `JakartaStreamMultiPartRequestTest` only (garbled value); `jakarta` passes.
- [ ] **Step 3: Implement** the field and replace `StandardCharsets.UTF_8` in `processFileItemAsFormField`; update the `readFormField` Javadoc on the stream path if it still says UTF-8.
- [ ] **Step 4: Run the package tests, expect PASS**, then the full core suite: `./mvnw test -DskipAssembly -pl core > /private/tmp/claude-501/s/225669552572/scratchpad/mvn-core.log 2>&1; echo $?` → 0.
- [ ] **Step 5: Commit** — `WW-5888 fix(core): decode jakarta-stream form fields with the request encoding`.

---

## 6.x — worktree `.worktrees/WW-5888-6x`, branch `WW-5888-multipart-form-fields-6x` off `origin/support/struts-6-x-x`

### Task 4: `-1` and the stream parser's charset (6.x)

6.x has no `AbstractMultiPartRequestTest`; each test goes into **both** parser test files, in that
file's style (`JakartaMultiPartRequestTest` is JUnit 3 `testXxx` on `StrutsInternalTestCase`;
`JakartaStreamMultiPartRequestTest` is JUnit 4 with the `formFieldRequest(name, bytes)` helper).

**Files:**
- Modify: `AbstractMultiPartRequest.java` — `exceedsMaxStringLength(String, long)` ignores a negative limit
- Modify: `JakartaStreamMultiPartRequest.java` — `readFormField` cap is `Long.MAX_VALUE` for `null` or negative; private `String charset` set in `processUpload` to `request.getCharacterEncoding()`, else `defaultEncoding`; `processFileItemStreamAsFormField` decodes with `fieldBytes.toString(charset)`, keeping `fieldBytes.toString()` only when both are `null`
- Leave `JakartaMultiPartRequest.java` unchanged (spec: WW-633 path)
- Test: both 6.x parser test files

- [ ] **Step 1: Create the worktree** — `git worktree add .worktrees/WW-5888-6x -b WW-5888-multipart-form-fields-6x origin/support/struts-6-x-x`.
- [ ] **Step 2: Write failing tests**, in both files unless noted:
  - `negativeMaxStringLengthDisablesTheLimit`: `setMaxStringLength("-1")`, field `"very long text"` → no errors, values `["very long text"]`.
  - `fieldAtMaxStringLengthIsAccepted`: limit `"10"`, value `"0123456789"` → accepted (jakarta file only; stream already has `formFieldAtMaxStringLengthIsAccepted`).
  - `fieldIsDecodedWithRequestEncoding`: request encoding `ISO-8859-2`, value `"zażółć"` encoded ISO-8859-2 → values `["zażółć"]`.
  - `rejectedFieldIsAbsent` (stream file only; jakarta has `testFormFieldOverMaxStringLengthIsRejected`): already covered by `formFieldOverMaxStringLengthIsRejected` — no new test, confirm it asserts `null`.
- [ ] **Step 3: Run**, `./mvnw test -DskipAssembly -pl core -Dtest='JakartaMultiPartRequestTest,JakartaStreamMultiPartRequestTest' > /private/tmp/claude-501/s/225669552572/scratchpad/mvn-6x.log 2>&1; echo $?` → expect FAIL on the `-1` tests (both) and the charset test (stream).
- [ ] **Step 4: Implement** as listed under Files.
- [ ] **Step 5: Run the same command, expect exit 0**, then `./mvnw test -DskipAssembly -pl core` → 0.
- [ ] **Step 6: Commit** — `WW-5888 fix(core): treat a negative maxStringLength as no limit and decode jakarta-stream fields with the request encoding (6.x)`.

---

## Docs — struts-site, worktree off `origin/main`, branch `WW-5888-normal-field-size-limit`

### Task 5: "Normal Field Size Limit" sections

**Files:**
- Modify: `source/core-developers/file-upload.md` (section at "### Normal Field Size Limit")
- Modify: `source/core-developers/action-file-upload.md` (same section)

- [ ] **Step 1: Edit both sections** to state: the limit applies to both `jakarta` and `jakarta-stream`; it is counted in characters since Struts 7.6.0 and in bytes on 6.x; `-1` disables it; a rejected field is not bound and adds the `struts.messages.upload.error.parameter.too.long` error. Replace "4096 bytes" accordingly; fix the "defeault" typo while there.
- [ ] **Step 2: Check the rendered Markdown** (`git diff`), no other sections touched.
- [ ] **Step 3: Commit** — `WW-5888 docs: describe the normal field size limit for both parsers`.

---

## After merge (not tasks)

- Add to the 7.6.0 Version Notes draft page: `jakarta` now returns `null` (not an empty array) for a form field rejected by `maxStringLength`; `maxStringLength=-1` now disables the limit instead of rejecting every field.
- Same `-1` line for 6.14.0 notes.
