# WW-5911 Opt-in HTML escaping of text tag parameters — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `<s:text>` can HTML-escape its `<s:param>` values (globally via `struts.ui.escapeHtmlParams` or per tag via `escapeHtmlParams`), default off, while the bundle message stays unescaped.

**Architecture:** `Param` is untouched; the parent `Text` escapes text-typed params before `MessageFormat` runs, through the existing `TagEscaper`, with `EscapeConfig` carrying a new `EscapeTarget` (`VALUE` / `PARAM`) and origin `TEXT`. The JSP `TextTag` forwards the attribute only when set, so the global setting survives.

**Tech Stack:** Java 17, Struts core, JUnit 3/4 (match each file), AssertJ available.

**Spec:** `docs/superpowers/specs/2026-12-08-WW-5909-text-tag-escaping-decision-design.md`

## Global Constraints

- Ticket: commit messages start with `WW-5911` (this branch is named `WW-5909-text-param-escaping`; the PR title is `WW-5911 ...`).
- Setting key `struts.ui.escapeHtmlParams`, constant `StrutsConstants.STRUTS_UI_ESCAPE_HTML_PARAMS`, default `false`; tag attribute `escapeHtmlParams`.
- The `escapeHtml` default of `<s:text>` stays `false`; bundle message markup is never escaped by this feature.
- Every param except `null`, `Number`, `Date` and `Calendar` is escaped (as `toString()`); those four pass to `MessageFormat` unchanged (widened from "only `CharSequence`" in the final-review fix pass).
- Param escaping is skipped when `escapeHtml` or `escapeXml` is on for the tag.
- `Param.java` is not modified; no other parent tag changes.
- New class `EscapeTarget` gets a class-level `@since 7.6.0` only; new members on existing types (`EscapeConfig.target()`, `Builder.target(...)`, the constant, `Text`/`TextTag` setters) get `@since 7.6.0`.
- No `@StrutsTagAttribute` description may contain `<` (breaks the generated TLD/docs).
- Tests: JUnit 3 style in `TextTest`, `TextTagTest` (`testXxx`, no `@Test`); JUnit 4 in `EscapeConfigTest`.
- Stage explicit paths only (never `git add -A`); never `git stash`.
- The Version Notes 7.6.0 line goes on the restricted draft page at merge time, not in this branch.

## Review Focus

1. A param that is a `StringBuilder` or other non-`String` `CharSequence` must be escaped too (converted with `toString()`), not skipped — test in Task 2.
2. A `null` param must not throw and must render as `MessageFormat` renders `null` today — test in Task 2.
3. `escapeHtmlParams` with `escapeJavaScript` only (no `escapeHtml`/`escapeXml`): params are HTML-escaped, then the whole message JS-escaped — expected and documented, test in Task 2.
4. A `var`-assigned text (`var="x"`) with param escaping on stores the formatted message with escaped params — test in Task 2.
5. JSP tag pooling: after `doEndTag()` with clear-state on, `escapeHtmlParams` is reset to `null`, so a pooled tag does not leak `false` over the global `true` — test in Task 3.

---

### Task 1: `EscapeTarget` on `EscapeConfig`

**Files:**
- Create: `core/src/main/java/org/apache/struts2/components/escape/EscapeTarget.java`
- Modify: `core/src/main/java/org/apache/struts2/components/escape/EscapeConfig.java`
- Modify: `core/src/main/java/org/apache/struts2/components/escape/TagEscaper.java` (Javadoc: also escapes the text tag's params)
- Test: `core/src/test/java/org/apache/struts2/components/escape/EscapeConfigTest.java`

**Interfaces:**
- Produces: `enum EscapeTarget { VALUE, PARAM }`; `EscapeConfig.target(): EscapeTarget`; `EscapeConfig.Builder.target(EscapeTarget): Builder` (non-null, `Objects.requireNonNull`); builder default `VALUE`; `target` included in `equals`, `hashCode`, `toString` (`", target=" + target`).

- [ ] **Step 1: Write failing tests** in `EscapeConfigTest` (JUnit 4):

```java
@Test
public void builderDefaultsTargetToValue() {
    assertEquals(EscapeTarget.VALUE, EscapeConfig.builder(TagOrigin.TEXT).build().target());
}

@Test
public void builderSetsTarget() {
    assertEquals(EscapeTarget.PARAM, EscapeConfig.builder(TagOrigin.TEXT).target(EscapeTarget.PARAM).build().target());
}

@Test
public void configsDifferingOnlyInTargetAreNotEqual() {
    assertNotEquals(EscapeConfig.builder(TagOrigin.TEXT).html(true).build(),
            EscapeConfig.builder(TagOrigin.TEXT).html(true).target(EscapeTarget.PARAM).build());
}

@Test(expected = NullPointerException.class)
public void builderRejectsNullTarget() {
    EscapeConfig.builder(TagOrigin.TEXT).target(null);
}
```

- [ ] **Step 2: Run, expect compilation failure**

Run: `./mvnw -q test -DskipAssembly -pl core -Dtest=EscapeConfigTest > /private/tmp/claude-501/s/294389615393/scratchpad/ww5911.log 2>&1; echo $?`
Expected: non-zero, `cannot find symbol ... EscapeTarget`

- [ ] **Step 3: Implement** `EscapeTarget` (Javadoc: "Which part of a tag's output a {@link TagEscaper} is escaping: the rendered value, or a parameter handed to the tag by a nested param tag") and the `EscapeConfig`/`Builder` members above.

- [ ] **Step 4: Run** `./mvnw -q test -DskipAssembly -pl core -Dtest='EscapeConfigTest,StrutsTagEscaperTest,PropertyTest,TextTest'` — expected exit 0. (Existing `equals` assertions in `PropertyTest`/`TextTest` keep passing because the default is `VALUE`.)

- [ ] **Step 5: Commit**

```bash
git add core/src/main/java/org/apache/struts2/components/escape/EscapeTarget.java core/src/main/java/org/apache/struts2/components/escape/EscapeConfig.java core/src/main/java/org/apache/struts2/components/escape/TagEscaper.java core/src/test/java/org/apache/struts2/components/escape/EscapeConfigTest.java
git commit -m "WW-5911 feat(tags): add EscapeTarget to EscapeConfig"
```

### Task 2: `Text` escapes its params

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/StrutsConstants.java` (next to `STRUTS_UI_ESCAPE_HTML_BODY`)
- Modify: `core/src/main/resources/org/apache/struts2/default.properties` (commented example after the `struts.ui.escapeHtmlBody` block)
- Modify: `core/src/main/java/org/apache/struts2/components/Text.java`
- Test: `core/src/test/java/org/apache/struts2/components/TextTest.java`
- Test resource: `core/src/test/resources/org/apache/struts2/TestAction.properties` (add `foo.escape.params=<b>{0}</b> {1,number,integer}`)

**Interfaces:**
- Consumes: `EscapeTarget`, `EscapeConfig.Builder.target(...)` from Task 1.
- Produces: `public static final String STRUTS_UI_ESCAPE_HTML_PARAMS = "struts.ui.escapeHtmlParams";`
  `Text.setEscapeHtmlParams(boolean)` (with `@StrutsTagAttribute(description="Whether to HTML-escape the values of nested param tags before they are formatted into the message; the message itself is not escaped. Defaults to the struts.ui.escapeHtmlParams setting", type="Boolean", defaultValue="false")`),
  `@Inject(value = StrutsConstants.STRUTS_UI_ESCAPE_HTML_PARAMS, required = false) Text.setDefaultEscapeHtmlParams(String)` (`BooleanUtils.toBoolean`; distinct name so OGNL/FreeMarker never see an overloaded `escapeHtmlParams` property),
  `boolean Text.escapeHtmlParams()` accessor (used by Task 3's test). Both setters write one `boolean escapeHtmlParams` field; injection runs before tag attributes are applied, so the attribute wins.

- [ ] **Step 1: Write failing tests** in `TextTest` (JUnit 3; push `new TestAction()` on the stack as `testTextXmlSupersedesHtml` does; add params with `text.addParameter(...)` before `render`). Add a `ListRecordingTagEscaper implements TagEscaper` inner class that records every `(config, value)` call in a list and returns the value unchanged.

```java
public void testParamsNotEscapedByDefault() {            // "<i>x</i>", 5  -> "<b><i>x</i></b> 5"
public void testEscapeHtmlParamsEscapesTextParamsOnly() { // setEscapeHtmlParams(true) -> "<b>&lt;i&gt;x&lt;/i&gt;</b> 5"
public void testEscapeHtmlParamsEscapesStringBuilder() {  // new StringBuilder("<i>") -> "<b>&lt;i&gt;</b> 5"
public void testEscapeHtmlParamsKeepsNullParam() {        // null, 5 -> "<b>null</b> 5"
public void testEscapeHtmlParamsSkippedWhenEscapeHtml() { // escapeHtml + escapeHtmlParams, "<i>" -> "&lt;b&gt;&lt;i&gt;&lt;/b&gt; 5" (escaped once)
public void testEscapeHtmlParamsSkippedWhenEscapeXml() {  // escapeXml + escapeHtmlParams, "<i>" -> "&lt;b&gt;&lt;i&gt;&lt;/b&gt; 5"
public void testEscapeHtmlParamsThenJavaScript() {        // escapeJavaScript + escapeHtmlParams, "<i>" -> "<b>&lt;i&gt;<\\/b> 5" (Java literal)
public void testEscapeHtmlParamsAppliesToVar() {          // setVar("msg"), then stack.findValue("#msg") == "<b>&lt;i&gt;</b> 5", writer empty
public void testCustomTagEscaperReceivesParamTarget() {
    // ListRecordingTagEscaper, setEscapeHtmlParams(true), params "<i>", 5
    // calls.get(0).config == EscapeConfig.builder(TagOrigin.TEXT).target(EscapeTarget.PARAM).html(true).build()
    // calls.get(0).value == "<i>"; calls.size() == 2 (one param, one VALUE call for the message)
    // calls.get(1).config.target() == EscapeTarget.VALUE
}
public void testInjectedDefaultEnablesParamEscaping() {   // setDefaultEscapeHtmlParams("true") -> escaped
public void testAttributeOverridesInjectedDefault() {     // setDefaultEscapeHtmlParams("true"); setEscapeHtmlParams(false) -> not escaped
```

Message key for all: `foo.escape.params`; expected strings as in the comments.

- [ ] **Step 2: Run, expect failure**

Run: `./mvnw -q test -DskipAssembly -pl core -Dtest=TextTest > /private/tmp/claude-501/s/294389615393/scratchpad/ww5911.log 2>&1; echo $?` — expected non-zero (missing setters).

- [ ] **Step 3: Implement** the constant, the `default.properties` lines

```properties
### Sets a global flag which HTML-escapes the values of param tags nested in the text tag
### before they are formatted into the message; the message itself is not escaped.
### You can control this flag per tag, e.g.: <s:text name="..." escapeHtmlParams="true">...</s:text>
### and this take precedence over the global flag
# struts.ui.escapeHtmlParams=true
```

and in `Text.end()`: when `escapeHtmlParams && !escapeHtml && !escapeXml`, pass `TextProviderHelper.getText` a new list where each `CharSequence` param is replaced by `tagEscaper.escape(paramConfig, param.toString())` (`paramConfig = EscapeConfig.builder(TagOrigin.TEXT).target(EscapeTarget.PARAM).html(true).build()`); otherwise pass `values` unchanged. Do not mutate `values`. Add the `escapeHtmlParams` line to the Javadoc params snippet.

- [ ] **Step 4: Run** `./mvnw -q test -DskipAssembly -pl core -Dtest='TextTest,TextTagTest' > /private/tmp/claude-501/s/294389615393/scratchpad/ww5911.log 2>&1; echo $?` — expected 0.

- [ ] **Step 5: Commit**

```bash
git add core/src/main/java/org/apache/struts2/StrutsConstants.java core/src/main/resources/org/apache/struts2/default.properties core/src/main/java/org/apache/struts2/components/Text.java core/src/test/java/org/apache/struts2/components/TextTest.java core/src/test/resources/org/apache/struts2/TestAction.properties
git commit -m "WW-5911 feat(tags): opt-in HTML escaping of text tag params"
```

### Task 3: JSP `TextTag` attribute honours the global setting

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/views/jsp/TextTag.java`
- Create: `core/src/test/resources/struts-escape-params.xml` (same location and shape as `struts-escape-body.xml`, constant `struts.ui.escapeHtmlParams` = `true`)
- Test: `core/src/test/java/org/apache/struts2/views/jsp/TextTagTest.java`

**Interfaces:**
- Consumes: `Text.setEscapeHtmlParams(boolean)`, `Text.escapeHtmlParams()` from Task 2.
- Produces: `protected Boolean escapeHtmlParams;` (null default), `public void setEscapeHtmlParams(boolean)`; `populateParams()` calls `text.setEscapeHtmlParams(escapeHtmlParams)` only when non-null; `clearTagStateForTagPoolingServers()` sets it to `null`.

- [ ] **Step 1: Write failing tests** in `TextTagTest` (JUnit 3), modelled on `SubmitTest.testInjectEscapeHtmlBodyFlag` (`initDispatcherWithConfigs("struts-default.xml, struts-escape-params.xml")`, `createMocks()`, fresh `TextTag` with `setPageContext(pageContext)`):

```java
public void testInjectEscapeHtmlParamsFlag()                 // after doStartTag: ((Text) tag.getComponent()).escapeHtmlParams() is true
public void testTagAttributeTakesPrecedenceOverInjectEscapeHtmlParamsFlag() // setEscapeHtmlParams(false) -> false
public void testInjectEscapeHtmlParamsFlagEscapesRenderedParam() // name foo.escape.params, addParameter("<i>"), addParameter(5) -> writer "<b>&lt;i&gt;</b> 5"
public void testEscapeHtmlParams_clearTagStateSet()           // pattern of testEscapeHtml_clearTagStateSet with setEscapeHtmlParams(true); reflection-equal to fresh tag afterwards
```

- [ ] **Step 2: Run** `./mvnw -q test -DskipAssembly -pl core -Dtest=TextTagTest > /private/tmp/claude-501/s/294389615393/scratchpad/ww5911.log 2>&1; echo $?` — expected non-zero.

- [ ] **Step 3: Implement** the `TextTag` changes above.

- [ ] **Step 4: Run** `./mvnw -q test -DskipAssembly -pl core -Dtest='TextTagTest,TextTest' > /private/tmp/claude-501/s/294389615393/scratchpad/ww5911.log 2>&1; echo $?` — expected 0.

- [ ] **Step 5: Commit**

```bash
git add core/src/main/java/org/apache/struts2/views/jsp/TextTag.java core/src/test/resources/struts-escape-params.xml core/src/test/java/org/apache/struts2/views/jsp/TextTagTest.java
git commit -m "WW-5911 feat(tags): escapeHtmlParams attribute on the JSP text tag"
```

### Task 4: Threat model describes the text tag

**Files:**
- Modify: `THREAT_MODEL.md` — revision note at the top (same style as the existing revision lines ~36-40), §8 item 8 (~line 409), §11a (~line 536-541), the §13 table row (~line 713)

- [ ] **Step 1: Edit** with these meanings (wording is the builder's):
  - §8.8: a message the text tag reads from the application's resource bundle is the application's own markup and is written as is, like a tag body; the values of param tags nested in the text tag are HTML-escaped when the application turns it on with `escapeHtmlParams` or `struts.ui.escapeHtmlParams` (off by default).
  - §11a new bullet: "The text tag writes my message / param unescaped" — the message is the application's resource and param escaping is opt-in (§8.8), `BY-DESIGN`; the key written when no message matches comes from the template's `name` attribute — application responsibility.
  - §13 row: append "text tag messages are application markup; text tag params escaped only on opt-in (`escapeHtmlParams`, `struts.ui.escapeHtmlParams`)".
- [ ] **Step 2: Verify** `grep -n "escapeHtmlParams" THREAT_MODEL.md` shows §8.8, §11a and the table row.
- [ ] **Step 3: Commit** `git add THREAT_MODEL.md && git commit -m "WW-5911 docs: describe text tag message and param escaping in the threat model"`

### Task 5: Full verification

- [ ] **Step 1:** `./mvnw test -DskipAssembly -pl core > /private/tmp/claude-501/s/294389615393/scratchpad/ww5911-core.log 2>&1; echo $?` — expected `0`; on failure read the surefire summary in the log.
- [ ] **Step 2:** `git status --porcelain` — no `??` probe files left behind.
