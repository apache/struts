# WW-5929 Framework reads the stack top without evaluating `top` — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Struts' own tags, templates, interceptors and javatemplates handlers read the top of the value stack through `peek()` / a new `peekString()`, never by evaluating the OGNL expression `top`.

**Architecture:** One new `default` method on `ValueStack`, overridden in `OgnlValueStack` to convert `peek()` with the stack's `XWorkConverter`. Every framework site that evaluates `"top"` switches to it. Templates and javatemplates treat a `listKey`/`listValue` of `'top'` (the `ListUIBean` default, which stays in 7.x) as "not set".

**Tech Stack:** Java 17, OGNL 3.4.x, FreeMarker templates, JUnit 3/4 + EasyMock (javatemplates) + AssertJ.

**Spec:** `docs/superpowers/specs/2026-12-13-WW-5929-framework-top-to-peek-design.md`

## Global Constraints

- Fix version 7.7.0. No public API removed or changed, only `ValueStack.peekString()` added as a `default` method.
- Rendered output unchanged: every existing rendering test passes with its expected `.txt`/strings untouched.
- `CompoundRootAccessor`, `OgnlUtil.getRealTarget`, `ListUIBean`'s `"top"` defaults and the Javadoc `value="top"` examples are not touched.
- Tests: additions to existing classes match their style (most here are JUnit 3, `testXxx`); a new test class is JUnit 4. No Jupiter.
- No comments by default; no member `@since`. Commits prefixed `WW-5929`, staged by explicit path (never `git add -A`).
- Build: `./mvnw … -DskipAssembly > <log> 2>&1; echo "exit=$?"` and read the exit code, not a grep.

## Review Focus

1. **A `null` element in a list tag's list.** Today `listKey="top"` takes the `attributes.listKey??` branch, whose `stack.findValue(...)??` check turns `null` into `''`. The new `peek` branch must render `''` too, not fail with a FreeMarker null error. The test goes in Task 3.
2. **An application that explicitly writes `listKey="top"`.** It gets the same `<option>` output as before. That falls out of the `!= 'top'` rule; the Task 3 proof test covers it, because the default is literally `"top"`.
3. **A Map list.** `ListUIBean` passes `key`/`value`, so the `peek` branch is never taken and Map rendering is unchanged. Covered by the existing `Select`/`Radio` Map tests; no new test.
4. **A non-String element with locale formatting** (a `Date` or `BigDecimal` in a German locale) as an `<option>` label. `peekString()` must format it exactly like `findString("top")`. Covered by the Task 1 parity test plus one Task 3 rendering test with a `BigDecimal` list under `Locale.GERMANY`.
5. **`<s:property/>` with no value inside an iterator over `null`s, with `default` set.** `peekString()` returns `null`, so the default is written. The test goes in Task 2.

---

### Task 1: `ValueStack.peekString()` and the `OgnlValueStack` override

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/util/ValueStack.java` (next to `peek()`, line ~132)
- Modify: `core/src/main/java/org/apache/struts2/ognl/OgnlValueStack.java` (next to `peek()`, line ~493)
- Modify: `docs/superpowers/specs/2026-12-13-WW-5929-framework-top-to-peek-design.md` header: `Ticket: WW-5929 (to be filed)` → `Ticket: WW-5929`; `Status: draft for approval` → `Status: approved`
- Test: `core/src/test/java/org/apache/struts2/ognl/OgnlValueStackTest.java` (JUnit 3, `testXxx`)

**Interfaces:**
- Produces: `String ValueStack.peekString()`: the `default` returns `findString("top")`; `OgnlValueStack` returns `null` for a `null` top, otherwise `(String) converter.convertValue(getContext(), peek(), String.class)`. No OGNL parse.

- [ ] **Step 1: Write the failing parity test**

`testPeekStringMatchesFindStringTop`. Set the stack's ActionContext locale to `Locale.GERMANY`. For each value below: push it, `assertEquals(vs.findString("top"), vs.peekString())`, then pop. Values:
- `"abc"`
- `1234.5d`
- `new BigDecimal("1234.50")`
- `Integer.valueOf(7)`
- `new java.util.Date(0)`
- `new java.sql.Date(0)`
- `new java.sql.Timestamp(0)`
- `new String[]{"a","b"}`
- `List.of(1, 2)`
- `new Object()` (no converter, so `toString` or whatever `findString` gives)
- `null`

Also add `testPeekStringIgnoresTopExpressionOverride`: push `"real"`, `vs.setExprOverrides(Map.of("top", "'overridden'"))`, then assert `vs.findString("top")` is `"overridden"` and `vs.peekString()` is `"real"`.

- [ ] **Step 2: Run, expect a compile failure (no `peekString`)**

`./mvnw test -DskipAssembly -pl core -Dtest=OgnlValueStackTest > /tmp/ww5929-t1.log 2>&1; echo "exit=$?"`

- [ ] **Step 3: Add the `default` method to `ValueStack` and the override to `OgnlValueStack`**

Javadoc on the interface method says it returns the top object converted to `String` the way `findString` converts, without evaluating an expression. If a parity value differs (for example the array or the `Object` case), match the `findString("top")` result in the override. Do not change the test: the spec pins parity.

- [ ] **Step 4: Run, expect PASS**

Same command; `exit=0`.

- [ ] **Step 5: Commit**

```bash
git add core/src/main/java/org/apache/struts2/util/ValueStack.java core/src/main/java/org/apache/struts2/ognl/OgnlValueStack.java core/src/test/java/org/apache/struts2/ognl/OgnlValueStackTest.java docs/superpowers/specs/2026-12-13-WW-5929-framework-top-to-peek-design.md
git commit -m "WW-5929 Add ValueStack.peekString() to read the stack top as a String without OGNL"
```

### Task 2: Core Java call sites

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/components/Set.java:95`: `o = stack.peek();` (the `stack` local already exists)
- Modify: `core/src/main/java/org/apache/struts2/components/IteratorComponent.java:271-274`: when `value == null && begin == null && end == null`, `iteratorTarget = stack.peek()`, else `findValue(value)`. Stop assigning `"top"` to the `value` field.
- Modify: `core/src/main/java/org/apache/struts2/components/Property.java:144-153`: when `value == null`, `actualValue = getStack().peekString()`; otherwise keep `stripExpression` + `findValue(value, String.class, throwExceptionOnELFailure)`. Stop assigning `"top"` to the field. Drop the now-misleading "exception: don't call findString()" comment only if it no longer describes the code.
- Modify: `core/src/main/java/org/apache/struts2/views/jsp/iterator/SortIteratorTag.java:126`: `sourceAttr == null ? getStack().peek() : findValue(sourceAttr)`. Drop the `requireNonNullElse` import if unused.
- Modify: `core/src/main/java/org/apache/struts2/views/jsp/iterator/SubsetIteratorTag.java:210`: `source = getStack().peek();`
- Modify: `core/src/main/java/org/apache/struts2/interceptor/StrutsConversionErrorInterceptor.java:81`: `return escape(stack.peekString());`
- Modify: `apps/showcase/src/main/java/org/apache/struts2/showcase/UITagExample.java:138`: `stack.peek()`
- Test: `core/src/test/java/org/apache/struts2/views/jsp/PropertyTagTest.java`, `SetTagTest`, `IteratorTagTest`, `SortIteratorTagTest`, `SubsetIteratorTagTest` (all under `core/src/test/java/org/apache/struts2/views/jsp/…`; locate with `git ls-files '*SetTagTest.java'` etc.), and `core/src/test/java/org/apache/struts2/interceptor/StrutsConversionErrorInterceptorTest.java`. Match each class's style.

**Interfaces:**
- Consumes: `ValueStack.peek()`, `ValueStack.peekString()` (Task 1).

**Empty stack:** each site above runs during tag rendering or interceptor invocation with the action on the stack, so no `isEmpty()` guard. If an existing test constructs one of these with an empty stack and now fails with `IndexOutOfBoundsException`, stop and report rather than guard silently.

- [ ] **Step 1: Write one failing "top is not evaluated" test per site**

Same shape everywhere: push the real object, call `stack.setExprOverrides(Map.of("top", "'overridden'"))`, exercise the tag or interceptor, and assert it used the real object.
- `PropertyTagTest.testNoValueWritesStackTopNotTopExpression`: push `"real"`, run `<s:property/>` with no value, and assert the output is `real`.
- `PropertyTagTest.testNoValueWithNullTopWritesDefault`: push `null`, set `default` to `dflt`, and assert the output is `dflt` (Review Focus 5).
- `SetTagTest`: no value and no body, so assert the variable equals the pushed object.
- `IteratorTagTest`: no value/begin/end, with `List.of("a","b")` pushed, so assert two iterations over `a`, `b`.
- `SortIteratorTagTest` / `SubsetIteratorTagTest`: no `source`, with a list pushed, so assert the sorted or subset output comes from that list. The override would otherwise give a non-iterable String.
- `StrutsConversionErrorInterceptorTest`: set the override on the invocation stack, then assert the override expr produced for a conversion error carries the original value, not `overridden`.

- [ ] **Step 2: Run, expect the new tests to FAIL and the old ones to pass**

`./mvnw test -DskipAssembly -pl core -Dtest='PropertyTagTest,SetTagTest,IteratorTagTest,SortIteratorTagTest,SubsetIteratorTagTest,StrutsConversionErrorInterceptorTest' > /tmp/ww5929-t2.log 2>&1; echo "exit=$?"`

- [ ] **Step 3: Apply the six core edits and the showcase edit listed under Files**

- [ ] **Step 4: Run the same command, expect `exit=0`; then compile showcase**

`./mvnw -q compile -DskipAssembly -pl apps/showcase -am > /tmp/ww5929-t2b.log 2>&1; echo "exit=$?"`

- [ ] **Step 5: Commit**

Stage the seven main files and the touched tests by path.
`git commit -m "WW-5929 Read the stack top with peek() in core tags, iterator tags and the conversion error interceptor"`

### Task 3: Core FreeMarker list templates and config-browser

**Files (core `src/main/resources/template/`):**
- `simple/`: `select.ftl`, `checkboxlist.ftl`, `radiomap.ftl`, `combobox.ftl`, `doubleselect.ftl`, `optiontransferselect.ftl`
- `html5/`: `select.ftl`, `checkboxlist.ftl`, `radiomap.ftl`, `combobox.ftl`
- `plugins/config-browser/src/main/resources/config-browser/tigris-macros.ftl:94`: `stack.peekString()`
- Test: `core/src/test/java/org/apache/struts2/views/jsp/ui/SelectTest.java`, `CheckboxListTest.java`, `RadioTest.java` (JUnit 3, `AbstractUITagTest`)

**Interfaces:**
- Consumes: `stack.peek()`, `stack.peekString()` (Task 1), callable from FTL because `OgnlValueStack` declares them.

**The rule, applied to every `stack.findValue('top')` / `stack.findString('top')` in the files above:**
- The guarding condition `<#if attributes.X??>` becomes `<#if attributes.X?? && attributes.X != 'top'>`. X is `listKey`, `listValue`, `doubleListKey` or `doubleListValue`, whichever guards it.
- In the else-branch, `findValue('top')` becomes `peek()` and `findString('top')` becomes `peekString()`.
- **Null parity:** where the guarded branch handles a null value (`stack.findValue(attributes.listKey)??` → `''` in `select`, `checkboxlist`, `radiomap`), the else-branch handles a null top the same way: key and key-string `''`, value `''`. Where the guarded branch has no null handling (`combobox`, `doubleselect`, `optiontransferselect`), keep none.
- `git grep -n "'top')" -- '*.ftl'` must return nothing in these files when done.

- [ ] **Step 1: Write the failing tests**

In `SelectTest`:
- `testListElementsRenderWhenTopExpressionOverridden` (simple theme): list `List.of("a","b")` with no listKey/listValue, and `stack.setExprOverrides(Map.of("top", "'overridden'"))`. Assert the output has `<option value="a">a</option>` and `<option value="b">b</option>` and no `overridden`.
- `testListElementsRenderWhenTopExpressionOverriddenHtml5`: the same with theme `html5`.
- `testNullListElementRendersEmptyOption`: list `Arrays.asList("a", null)`. Assert it renders without exception and has `<option value=""></option>` (Review Focus 1). Run this one against `main` behaviour first: it should already pass there. It is a regression guard, not a red test.
- `testBigDecimalLabelsUseLocaleFormatting`: list `List.of(new BigDecimal("1234.5"))` under `Locale.GERMANY`. Assert the option label equals `stack.findString` of that value, computed in the test by pushing the value and calling `findString("top")` (Review Focus 4).

Add one override test each to `CheckboxListTest` and `RadioTest` (simple theme), in the same shape as the first `SelectTest` test.

- [ ] **Step 2: Run, expect the override tests to FAIL**

`./mvnw test -DskipAssembly -pl core -Dtest='SelectTest,CheckboxListTest,RadioTest' > /tmp/ww5929-t3.log 2>&1; echo "exit=$?"`

- [ ] **Step 3: Apply the rule to the 10 core templates and switch the config-browser line**

- [ ] **Step 4: Run all core UI tag tests, expect `exit=0` with no `.txt` fixture changed**

`./mvnw test -DskipAssembly -pl core -Dtest='org.apache.struts2.views.jsp.ui.*Test' > /tmp/ww5929-t3b.log 2>&1; echo "exit=$?"`, then `git status --short core/src/test/resources` shows nothing.
`./mvnw test -DskipAssembly -pl plugins/config-browser -am > /tmp/ww5929-t3c.log 2>&1; echo "exit=$?"`

- [ ] **Step 5: Commit**

`git commit -m "WW-5929 Read list elements with peek() in the simple and html5 list templates"`

### Task 4: javatemplates handlers

**Files:**
- Modify: `plugins/javatemplates/src/main/java/org/apache/struts2/views/java/simple/AbstractTagHandler.java`: add the helper
- Modify: `CheckboxListHandler.java:57,61`, `RadioHandler.java:50,57`, `SelectHandler.java:83,86,135,137` (same package): replace each `findValue(x != null ? x : "top")` / `stack.findValue(x != null ? x : "top")` with the helper
- Test: `plugins/javatemplates/src/test/java/org/apache/struts2/views/java/simple/SelectTest.java` (JUnit 3, EasyMock nice mock `stack`)

**Interfaces:**
- Consumes: `ValueStack.peek()`.
- Produces: `protected Object findListItemValue(String expr)` in `AbstractTagHandler`: returns `context.getStack().peek()` when `expr == null || "top".equals(expr)`, else `findValue(expr)`. It uses `peek()`, not `peekString()`, because the handlers call `toString()` on the raw object today.

- [ ] **Step 1: Write the failing test**

`SelectTest.testListWithoutKeyReadsStackTopNotTopExpression`: a tag with `list` set to a 1-element list and `listKey`/`listValue` set to `"top"`, as `ListUIBean` passes them. Before replay, `expect(stack.peek()).andReturn("a").anyTimes()` and `expectFind("top", "overridden")`. Assert the output has `<option value="a">a</option>` and no `overridden`. Follow the existing tests for how expectations get registered before the mock is replayed.

- [ ] **Step 2: Run, expect FAIL**

`./mvnw test -DskipAssembly -pl plugins/javatemplates -Dtest=SelectTest > /tmp/ww5929-t4.log 2>&1; echo "exit=$?"`

- [ ] **Step 3: Add `findListItemValue` and switch the 8 sites**

- [ ] **Step 4: Run the whole javatemplates module, expect `exit=0`**

`./mvnw test -DskipAssembly -pl plugins/javatemplates > /tmp/ww5929-t4b.log 2>&1; echo "exit=$?"`

- [ ] **Step 5: Commit**

`git commit -m "WW-5929 Read list elements with peek() in the javatemplates list handlers"`

### Task 5: Whole-branch verification

- [ ] **Step 1: The grep proves no framework site evaluates `top`**

`git grep -n -F '"top"' -- '*/src/main/*.java'` should list only the `CompoundRootAccessor`, `OgnlUtil`, `ListUIBean` and Javadoc lines. `git grep -n -F "('top')" -- '*.ftl'` should be empty.

- [ ] **Step 2: Full build of the affected modules**

`./mvnw test -DskipAssembly -pl core,plugins/javatemplates,plugins/config-browser,apps/showcase -am -DskipITs > /tmp/ww5929-full.log 2>&1; echo "exit=$?"`. Expect `exit=0`.

- [ ] **Step 3: Before pushing**

Code review (`/code-review` or an independent agent), the `reviewing-code-quality` skill, then the `reviewing-security-before-pr` skill. Not part of the implementer's task; the session owner runs them.
