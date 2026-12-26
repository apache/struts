# WW-6010 Double-control tags evaluate each attribute once — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** On `doubleselect`, `optiontransferselect` and `inputtransferselect`, a prefixed dynamic attribute and the second list's css and title attributes are evaluated once, as their siblings are.

**Architecture:** `UIBean.setDynamicAttributes` stays the only place that evaluates dynamic attributes on the JSP route, so the `prefixedDynamicAttributes` macro prints what it is given. `DoubleListUIBean` stops evaluating `doubleListCssClass`, `doubleListCssStyle` and `doubleListTitle`, so `doubleselect.ftl` is their only evaluation, per item.

**Tech Stack:** Java 17, FreeMarker templates, JUnit 3 tag tests (`AbstractUITagTest`), Maven wrapper.

**Spec:** `docs/superpowers/specs/2026-12-26-WW-6010-double-control-single-evaluation-design.md`

## Global Constraints

- Work in the worktree `.worktrees/WW-6010`, branch `WW-6010-double-control-single-evaluation`.
- Tests are JUnit 3 in these classes: only `public void testXxx()` methods run. No `@Test`, no JUnit 5.
- Read `GOOD_PRACTICES.md` before writing code. No code comments unless a rule there requires one.
- Every assertion compares exact rendered text. No assertion checks only that a value is absent.
- No change to `dynamic-attributes.ftl`, `doubleselect.ftl`, `Radio`, `CheckboxList`, `lazyEvaluation()`, the javatemplates plugin or `TestAction`.
- Run Maven as `./mvnw ... > <log> 2>&1; echo "exit=$?"` and judge by the exit code, not by a grep of the output.
- Stage explicit paths only. Commit messages: `WW-6010 <type>(core): <description>` with the trailer
  `Co-Authored-By: Claude Mythos 5.2 <noreply@anthropic.com>`.
- Commit messages, test names and any text that reaches the repository describe the change as the ticket does: an attribute evaluated twice where its sibling is evaluated once.

## Review Focus

- A non-string prefixed dynamic attribute from a FreeMarker tag (a number passed through `copyAttributes`): still rendered through `?string`. Pinned in Task 1, Step 1.
- A prefixed dynamic attribute holding plain text: unchanged. Pinned by the existing fixtures `DoubleSelect-5.txt`, `optiontransferselect-8.txt`, `inputtransferselect-2.txt`, which must not be edited.
- The xhtml theme, which includes the simple templates: the `optiontransferselect` and `inputtransferselect` tests below run on the default (xhtml) theme.
- `doubleListCssClass` naming a plain item property: still rendered per option. Pinned in Task 2, Step 1.
- The Velocity route stores attributes through the same `copyAttributes`; it has no test of its own and none is added.

---

### Task 1: The prefixed-attributes macro prints the stored value

**Files:**
- Modify: `core/src/main/resources/template/simple/prefixed-dynamic-attributes.ftl:27-31`
- Modify: `core/src/main/resources/template/html5/prefixed-dynamic-attributes.ftl:28-32`
- Test: `core/src/test/java/org/apache/struts2/views/jsp/ui/DoubleSelectTest.java`
- Test: `core/src/test/java/org/apache/struts2/views/jsp/ui/OptionTransferSelectTagTest.java`
- Test: `core/src/test/java/org/apache/struts2/views/jsp/ui/InputTransferSelectTagTest.java`

- [ ] **Step 1: Write the failing tests**

The ticket's example uses an action property `note` holding `%{1 + 1}`. `TestAction` has no such property and must not get one, so each test supplies it by pushing a map onto the stack:

```java
Map<String, Object> noteHolder = new HashMap<>();
noteHolder.put("note", "%{1 + 1}");
stack.push(noteHolder);
```

`DoubleSelectTest`, three tests. The first two build the tag or component with theme `simple`, `name="country"`, `doubleName="region"`, `list="list2"`, `doubleList="regions"`, `listKey="iso"`, `doubleListKey="key"`, `listValue="name"`, `doubleListValue="name"`, `formName="inputForm"`, and `list2` holding one `Country("France", "FR", [Region("Paris", "PA")])`.

```java
public void testPrefixedDynamicAttributeIsEvaluatedOnce() throws Exception {
    // JSP route: DoubleSelectTag, then
    tag.setDynamicAttribute(null, "data-note", "%{note}");
    tag.setDynamicAttribute(null, "second-data-note", "%{note}");
    tag.doStartTag();
    tag.doEndTag();

    assertEquals(2, StringUtils.countMatches(writer.toString(), " data-note=\"%{1 + 1}\""));
}

public void testPrefixedDynamicAttributeOfFreemarkerTagIsRenderedAsWritten() throws Exception {
    // FreeMarker route: new DoubleSelect(stack, request, response), container.inject(bean),
    // attributes in a LinkedHashMap<String, Object> including
    attributes.put("data-note", "%{note}");
    attributes.put("second-data-note", "%{note}");
    bean.copyAttributes(attributes);
    bean.start(writer);
    bean.end(writer, "");

    assertEquals(2, StringUtils.countMatches(writer.toString(), " data-note=\"%{note}\""));
}

public void testPrefixedDynamicAttributeOfFreemarkerTagKeepsNonStringValue() throws Exception {
    // same FreeMarker route, with
    attributes.put("second-data-count", 5);
    // ...
    assertEquals(1, StringUtils.countMatches(writer.toString(), " data-count=\"5\""));
}
```

`OptionTransferSelectTagTest`, one test, set up as `testDynamicAttributes` there (default theme):

```java
public void testPrefixedDynamicAttributeIsEvaluatedOnce() throws Exception {
    tag.setDynamicAttribute(null, "data-note", "%{note}");
    tag.setDynamicAttribute(null, "right-data-note", "%{note}");
    // ...
    assertEquals(2, StringUtils.countMatches(writer.toString(), " data-note=\"%{1 + 1}\""));
}
```

`InputTransferSelectTagTest`, one test, set up as `testDynamicAttributes` there (default theme):

```java
public void testPrefixedDynamicAttributeIsEvaluatedOnce() throws Exception {
    tag.setDynamicAttribute(null, "data-note", "%{note}");
    tag.setDynamicAttribute(null, "input-data-note", "%{note}");
    // ...
    assertEquals(2, StringUtils.countMatches(writer.toString(), " data-note=\"%{1 + 1}\""));
}
```

`StringUtils` is `org.apache.commons.lang3.StringUtils`.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='DoubleSelectTest,OptionTransferSelectTagTest,InputTransferSelectTagTest' > core/target/ww6010-t1-red.log 2>&1; echo "exit=$?"`

Expected: exit 1. The four `...IsEvaluatedOnce` / `...IsRenderedAsWritten` tests fail with `expected:<2> but was:<1>`. `testPrefixedDynamicAttributeOfFreemarkerTagKeepsNonStringValue` passes already; it pins behaviour that must survive.

- [ ] **Step 3: Change the macro in both themes**

In `prefixedDynamicAttributes`, a string value is assigned as stored: the `struts.translateVariables(keyValue)!keyValue` call is replaced by `keyValue`. The non-string branch (`keyValue?string`) and everything else in the macro stay. The html5 copy gets the same change and keeps its own whitespace directives (`<#t/>`).

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='DoubleSelectTest,OptionTransferSelectTagTest,InputTransferSelectTagTest' > core/target/ww6010-t1-green.log 2>&1; echo "exit=$?"`

Expected: exit 0. `git status --short` shows no changed `.txt` fixture.

- [ ] **Step 5: Commit**

```bash
git add core/src/main/resources/template/simple/prefixed-dynamic-attributes.ftl \
        core/src/main/resources/template/html5/prefixed-dynamic-attributes.ftl \
        core/src/test/java/org/apache/struts2/views/jsp/ui/DoubleSelectTest.java \
        core/src/test/java/org/apache/struts2/views/jsp/ui/OptionTransferSelectTagTest.java \
        core/src/test/java/org/apache/struts2/views/jsp/ui/InputTransferSelectTagTest.java \
  && git commit -m "WW-6010 fix(core): print a prefixed dynamic attribute of the double-control tags as stored"
```

The commit body says: the component evaluates the attribute on the JSP route since WW-5117, so the macro no longer evaluates it again; a FreeMarker or Velocity tag now renders a prefixed attribute as written, as it does the unprefixed one.

---

### Task 2: `DoubleListUIBean` passes the second list's css and title attributes as written

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/components/DoubleListUIBean.java:154-162`
- Test: `core/src/test/java/org/apache/struts2/views/jsp/ui/DoubleSelectTest.java`

- [ ] **Step 1: Write the tests**

Both use the tag setup of Task 1 (theme `simple`, one country, one region `Region("Paris", "PA")`), so the script holds one option line group for `countryGroup[0][0]`.

```java
public void testSecondListCssAndTitleAreReadFromEachItem() throws Exception {
    tag.setDoubleListCssClass("name");
    tag.setDoubleListCssStyle("key");
    tag.setDoubleListTitle("name");
    // ...
    String html = writer.toString();
    assertTrue(html.contains("countryGroup[0][0].setAttribute(\"class\",\"Paris\");"));
    assertTrue(html.contains("countryGroup[0][0].setAttribute(\"style\",\"PA\");"));
    assertTrue(html.contains("countryGroup[0][0].setAttribute(\"title\",\"Paris\");"));
}

public void testSecondListCssAndTitleAreEvaluatedOnce() throws Exception {
    ((TestAction) action).setFoo("key");
    tag.setDoubleListCssClass("%{foo}");
    tag.setDoubleListCssStyle("%{foo}");
    tag.setDoubleListTitle("%{foo}");
    // ...
    String html = writer.toString();
    assertTrue(html.contains("countryGroup[0][0].setAttribute(\"class\",\"\");"));
    assertTrue(html.contains("countryGroup[0][0].setAttribute(\"style\",\"\");"));
    assertTrue(html.contains("countryGroup[0][0].setAttribute(\"title\",\"\");"));
}
```

The second test is the sibling's behaviour: `listCssClass="%{foo}"` is not a per-item property and renders no value.

- [ ] **Step 2: Run the tests to verify the second one fails**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='DoubleSelectTest' > core/target/ww6010-t2-red.log 2>&1; echo "exit=$?"`

Expected: exit 1. `testSecondListCssAndTitleAreReadFromEachItem` passes (the control). `testSecondListCssAndTitleAreEvaluatedOnce` fails: the output holds `setAttribute("class","PA")`.

- [ ] **Step 3: Pass the three attributes as written**

In `DoubleListUIBean.evaluateExtraParams`, `doubleListCssClass`, `doubleListCssStyle` and `doubleListTitle` are added with `addParameter(name, value)` without `findString`. The `!= null` conditions stay.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='DoubleSelectTest,OptionTransferSelectTagTest,InputTransferSelectTagTest' > core/target/ww6010-t2-green.log 2>&1; echo "exit=$?"`

Expected: exit 0.

- [ ] **Step 5: Commit**

```bash
git add core/src/main/java/org/apache/struts2/components/DoubleListUIBean.java \
        core/src/test/java/org/apache/struts2/views/jsp/ui/DoubleSelectTest.java \
  && git commit -m "WW-6010 fix(core): pass the css and title attributes of the second list to the template as written"
```

The commit body says: the template reads them as a property of each item, as it reads `listCssClass`, `listCssStyle` and `listTitle`; a `%{...}` value is no longer evaluated first.

---

### Task 3: Whole-module check

- [ ] **Step 1: Run the core tests**

Run: `./mvnw test -DskipAssembly -pl core > core/target/ww6010-core.log 2>&1; echo "exit=$?"`

Expected: exit 0. A failure in `DateTest.testJavaSqlDate` alone is a known flake on older branches and is rerun once before it is reported.

- [ ] **Step 2: Confirm the diff**

Run: `git diff --stat origin/main...HEAD`

Expected: two `.ftl` files, `DoubleListUIBean.java`, three test classes, the spec and this plan. No `.txt` fixture, no other template.

The branch is not pushed by this plan. Before a push: the `reviewing-code-quality` skill on the final branch, an independent code review, then the `reviewing-security-before-pr` skill. The PR description carries the two behaviour changes from the spec's Constraints section for the 7.6.0 Version Notes.
