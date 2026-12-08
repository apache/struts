# WW-5907 JSP submit tag honours `struts.ui.escapeHtmlBody` Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A JSP `<s:submit>` without an `escapeHtmlBody` attribute keeps the injected global `struts.ui.escapeHtmlBody` value instead of overwriting it with `false`.

**Architecture:** `SubmitTag` holds the attribute as a nullable `Boolean` and passes it to the `Submit` component only when the tag set it, mirroring `AnchorTag`. The pooled-tag reset clears it.

**Tech Stack:** Java 17, JUnit 3-style `AbstractUITagTest`, Maven (`./mvnw`).

**Spec:** `docs/superpowers/specs/2026-12-08-WW-5907-submit-escape-html-body-design.md`

## Global Constraints

- `SubmitTag.setEscapeHtmlBody(boolean)` keeps its signature (TLD and callers unchanged).
- No changes to `Submit`, `Component`, templates, the TLD or other tags.
- Tests are JUnit 3 style (`testXxx()` methods in `SubmitTest`), never Jupiter.
- Commit messages start with `WW-5907`; stage explicit paths, never `git add -A`.
- Same change later goes to `support/struts-6-x-x` as a separate PR (not part of this plan's tasks).

## Review Focus

- Rendered output, not just the component flag: global `true` + body `<b>x</b>` must render `&lt;b&gt;x&lt;/b&gt;` in the simple theme — pinned by `testInjectEscapeHtmlBodyFlagEscapesRenderedBody` in Task 1.
- A pooled tag that had `escapeHtmlBody=true` must not leak it into the next use — pinned by `testEscapeHtmlBody_clearTagStateSet` in Task 1.
- Explicit `true` with global unset still escapes — pinned by `testTagAttributeTrueWithoutGlobalFlag` in Task 1.

---

### Task 1: SubmitTag keeps the global escapeHtmlBody unless the tag sets it

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/views/jsp/ui/SubmitTag.java` (field, `populateParams()`, `clearTagStateForTagPoolingServers()`)
- Test: `core/src/test/java/org/apache/struts2/views/jsp/ui/SubmitTest.java`

**Interfaces:**
- Produces: `protected Boolean escapeHtmlBody` (null by default) in `SubmitTag`; `public void setEscapeHtmlBody(boolean)` unchanged.

- [ ] **Step 1: Write the failing tests** in `SubmitTest`, modelled on `AnchorTest.testInjectEscapeHtmlBodyFlag` (lines ~296–339). The first three start with `initDispatcherWithConfigs("struts-default.xml, struts-escape-body.xml"); createMocks();` and create the tag as the existing tests do (`new SubmitTag()`, `setPageContext(pageContext)`).

  - `testInjectEscapeHtmlBodyFlag` — no attribute; after `doStartTag()`: `assertTrue(((Submit) tag.getComponent()).escapeHtmlBody())`.
  - `testTagAttributeTakesPrecedenceOverInjectEscapeHtmlBodyFlag` — `tag.setEscapeHtmlBody(false)`; `assertFalse(...escapeHtmlBody())`.
  - `testInjectEscapeHtmlBodyFlagEscapesRenderedBody` — theme `simple`, `type="button"`, body `<b>x</b>` via `StrutsBodyContent`; after `doEndTag()`: `assertTrue(writer.toString().contains("&lt;b&gt;x&lt;/b&gt;"))` and `assertFalse(writer.toString().contains("<b>x</b>"))`.
  - `testTagAttributeTrueWithoutGlobalFlag` — default config, `tag.setEscapeHtmlBody(true)`; `assertTrue(...escapeHtmlBody())` (passes today; guards the explicit path).
  - `testEscapeHtmlBody_clearTagStateSet` — follow `testButtonSimpleWithBody_clearTagStateSet`: `setPerformClearTagStateForTagPoolingServers(true)`, `setEscapeHtmlBody(true)`, `doStartTag()`, `setComponentTagClearTagState(tag, true)`, `doEndTag()`; then `assertTrue(strutsBodyTagsAreReflectionEqual(tag, freshTag))`.

- [ ] **Step 2: Run them and confirm the expected failures**

  Run: `./mvnw -q test -DskipAssembly -pl core -Dtest=SubmitTest > /private/tmp/claude-501/s/881865949309/scratchpad/ww5907-red.log 2>&1; echo exit=$?`
  Expected: non-zero exit; `testInjectEscapeHtmlBodyFlag`, `testInjectEscapeHtmlBodyFlagEscapesRenderedBody` and `testEscapeHtmlBody_clearTagStateSet` fail; the other two pass.

- [ ] **Step 3: Implement in `SubmitTag`**

  Field `protected Boolean escapeHtmlBody;` (no initialiser). `populateParams()` calls `submit.setEscapeHtmlBody(escapeHtmlBody)` only when it is non-null. `clearTagStateForTagPoolingServers()` sets `this.escapeHtmlBody = null`. Setter body unchanged (autoboxes).

- [ ] **Step 4: Run `SubmitTest` and the neighbouring JSP UI tests**

  Run: `./mvnw -q test -DskipAssembly -pl core -Dtest='SubmitTest,AnchorTest,*TagTest' > /private/tmp/claude-501/s/881865949309/scratchpad/ww5907-green.log 2>&1; echo exit=$?`
  Expected: `exit=0`.

- [ ] **Step 5: Run the full core module**

  Run: `./mvnw -q test -DskipAssembly -pl core > /private/tmp/claude-501/s/881865949309/scratchpad/ww5907-core.log 2>&1; echo exit=$?`
  Expected: `exit=0` (known flake: `DateTest.testJavaSqlDate` — rerun once if it alone fails).

- [ ] **Step 6: Commit**

  ```bash
  git add core/src/main/java/org/apache/struts2/views/jsp/ui/SubmitTag.java core/src/test/java/org/apache/struts2/views/jsp/ui/SubmitTest.java
  git commit -m "WW-5907 Honour struts.ui.escapeHtmlBody in the JSP submit tag"
  ```

## After the plan

- Code review (`/code-review` or an independent agent), `/security-review` per `pr_guideline.md`, then the PR on `main`.
- Cherry-pick onto a branch from `origin/support/struts-6-x-x` for the 6.14.0 PR (check the 6.x `SubmitTest` helpers exist; the 6.x reset uses `== false`).
- Version Notes lines on the 7.6.0 and 6.14.0 draft pages when each PR merges.
