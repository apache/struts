# WW-6011 Chain result and action tag check the action name they compute — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A chain result and the action tag refuse a target whose action name or namespace does not match `struts.allowed.action.names` / `struts.allowed.namespace.names`, as the action mapper does for a name from a URL.

**Architecture:** A new singleton bean, `ActionNameChecker`, holds the two patterns. `ActionChainResult` and `ActionComponent` ask it before they call `ActionProxyFactory.createActionProxy`. `AbstractMatcher.convertParam` additionally quotes the wildcard-matched text it substitutes.

**Tech Stack:** Java 17, the Struts container (`struts-beans.xml`, `StrutsBeanSelectionProvider`), JUnit 4 for new test classes, JUnit 3 where an existing class is extended, Maven wrapper.

**Spec:** `docs/superpowers/specs/2026-12-26-WW-6011-check-computed-action-names-design.md`

## Global Constraints

- Work in the worktree `.worktrees/WW-6011`, branch `WW-6011-check-computed-action-names`.
- Read `GOOD_PRACTICES.md` before writing code. No code comments unless a rule there requires one.
- New test classes are JUnit 4 (`StrutsJUnit4InternalTestCase` when they need the container). A test added to an existing JUnit 3 class is `public void testXxx()`. Never JUnit 5. Expected value first in assertions.
- New test configuration files are named `struts-<topic>.xml`. No new property on the shared `TestAction`.
- The new collaborator is injected by the container only: no default instance in the field, no null guard. Tests that build `ActionChainResult` or `ActionComponent` by hand set it through the setter.
- Default patterns, copied from `DefaultActionMapper`: action names `[a-zA-Z0-9._!/\-]*`, namespaces `[a-zA-Z0-9._/\-]*`.
- A refused name never falls back to the default action.
- Run Maven as `./mvnw ... > <log> 2>&1; echo "exit=$?"` and judge by the exit code. Before the first build `core/target` does not exist: log to the session scratchpad until it does.
- Stage explicit paths only. Commit messages: `WW-6011 <type>(core): <description>` with the trailer `Co-Authored-By: Claude Mythos 5.2 <noreply@anthropic.com>`.
- Commit messages, test names, messages and any text that reaches the repository describe the change as the ticket does: a computed target name gets the check a name from a URL gets.

## Review Focus

- An empty action name: matches the pattern (`*`), so it is passed on and fails as before in the proxy. Pinned in Task 1.
- A name with a character outside ASCII (`zażółć`): refused at the defaults, accepted with a widened pattern. Pinned in Task 1.
- A chain target written as `name!method`: `!` is in the default pattern, so it is passed on unchanged. Pinned in Task 2.
- A `null` namespace (a hand-built invocation, or an action tag whose namespace expression gives nothing): not checked, passed on as before. Pinned in Task 2 and Task 3.
- Chain and action-tag targets in the repository's own applications and plugin tests whose names fall outside the default pattern: searched for in Task 5.

---

### Task 1: `ActionNameChecker` bean

**Files:**
- Create: `core/src/main/java/org/apache/struts2/dispatcher/mapper/ActionNameChecker.java`
- Create: `core/src/main/java/org/apache/struts2/dispatcher/mapper/StrutsActionNameChecker.java`
- Modify: `core/src/main/resources/struts-beans.xml` (next to the `ContextPathProvider` bean)
- Modify: `core/src/main/java/org/apache/struts2/StrutsConstants.java`
- Modify: `core/src/main/java/org/apache/struts2/config/StrutsBeanSelectionProvider.java` (the Javadoc table row and the `alias` line, as for `ContextPathProvider`)
- Test: `core/src/test/java/org/apache/struts2/dispatcher/mapper/StrutsActionNameCheckerTest.java` (JUnit 4)

**Interfaces:**
- Produces:
  ```java
  public interface ActionNameChecker {
      boolean isAllowedActionName(String name);
      boolean isAllowedNamespace(String namespace);
  }
  ```
  `StrutsActionNameChecker implements ActionNameChecker`, with
  `@Inject(value = StrutsConstants.STRUTS_ALLOWED_ACTION_NAMES, required = false) public void setAllowedActionNames(String pattern)` and
  `@Inject(value = StrutsConstants.STRUTS_ALLOWED_NAMESPACE_NAMES, required = false) public void setAllowedNamespaceNames(String pattern)`.
  Both methods return `false` for `null`.
  `StrutsConstants.STRUTS_ACTION_NAME_CHECKER = "struts.actionNameChecker"`.

- [ ] **Step 1: Write the failing test**

`StrutsActionNameCheckerTest`, plain JUnit 4, one checker built with `new StrutsActionNameChecker()`:

```java
@Test public void acceptsNamesOfTheDefaultPattern()      // "item-books", "a/b_c.d", "edit!save", ""  -> true
@Test public void refusesNamesOutsideTheDefaultPattern() // "%{1 + 1}", "${kind}", "item books", "zażółć", null -> false
@Test public void acceptsNamespacesOfTheDefaultPattern() // "", "/", "/items/old-ones" -> true
@Test public void refusesNamespacesOutsideTheDefaultPattern() // "/it ems", "%{ns}", "/a!b", null -> false
@Test public void widenedPatternsAcceptWhatTheDefaultsRefuse()
    // setAllowedActionNames("[\\p{L}0-9 ._!/\\-]*") -> "zażółć" and "item books" true, "%{1 + 1}" still false
    // setAllowedNamespaceNames("[a-zA-Z0-9 ._/\\-]*") -> "/it ems" true
```

A second class, or a method in an existing container test of the same package, asserts that
`container.getInstance(ActionNameChecker.class)` is a `StrutsActionNameChecker`.

- [ ] **Step 2: Run it to verify it fails**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='StrutsActionNameCheckerTest' > <log> 2>&1; echo "exit=$?"`
Expected: exit 1, compilation error — the two types do not exist.

- [ ] **Step 3: Implement the interface, the default implementation and the wiring**

Wiring follows `ContextPathProvider` line for line: `<bean type="...ActionNameChecker" name="struts" class="...StrutsActionNameChecker" scope="singleton"/>`, the constant with its Javadoc, the table row and `alias(ActionNameChecker.class, StrutsConstants.STRUTS_ACTION_NAME_CHECKER, builder, props)`.

- [ ] **Step 4: Run the test to verify it passes**

Same command. Expected: exit 0.

- [ ] **Step 5: Commit**

`WW-6011 feat(core): add a bean that checks an action name and a namespace against the allowed patterns`

---

### Task 2: The chain result checks its target

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/result/ActionChainResult.java` (`execute`, a new setter)
- Create: `core/src/test/resources/struts-chain-target-names.xml`
- Test: `core/src/test/java/org/apache/struts2/result/ActionChainResultTargetNameTest.java` (JUnit 4, `StrutsJUnit4InternalTestCase`)
- Modify: existing tests that execute a hand-built `ActionChainResult` (`ChainResultTest`, and any other the run in Step 4 shows)

**Interfaces:**
- Consumes: `ActionNameChecker` (Task 1).
- Produces: `@Inject public void setActionNameChecker(ActionNameChecker actionNameChecker)` on `ActionChainResult`.

- [ ] **Step 1: Write the failing tests**

`struts-chain-target-names.xml`, package `items`, namespace `/items`, extends `struts-default`. It holds the ticket's example verbatim plus what the other cases need:

```xml
<action name="source" class="...ActionChainResultTargetNameTest$KindAction">
    <interceptor-ref name="basicStack"/>
    <result type="chain">
        <param name="actionName">item-${kind}</param>
    </result>
</action>
<action name="item-*" class="...ActionChainResultTargetNameTest$KindAction">
    <interceptor-ref name="basicStack"/>
    <result type="location">/pages/item-{1}.jsp</result>
</action>
```

plus `sourceWithNamespace` (chain params `namespace` = `${kind}`, `actionName` = `item-books`), `sourceWithSpace` (chain `actionName` = `item books`, no expression) and `sourceWithMethod` (chain `actionName` = `item-books!input`). `location` is a result type declared in the package for the nested test class `LocationResult extends StrutsResultSupport`, which records the final location it is given and renders nothing. `KindAction extends ActionSupport` has a `kind` property whose setter carries `@StrutsParameter`; the test supplies `kind` as a request parameter of the mock request.

Each test loads the configuration, executes `source…` through `ActionProxyFactory.createActionProxy("/items", name, null, context, true, false)` and asserts:

```java
@Test public void chainsToTheWildcardActionForANameOfTheAllowedPattern()
    // kind = "books" -> LocationResult saw "/pages/item-books.jsp"
@Test public void refusesAComputedNameOutsideTheAllowedPattern()
    // kind = "%{1 + 1}" -> StrutsException whose message contains "struts.allowed.action.names";
    //                     LocationResult saw nothing
@Test public void refusesAStaticNameOutsideTheAllowedPattern()
    // sourceWithSpace -> StrutsException, message contains "struts.allowed.action.names"
@Test public void refusesAComputedNamespaceOutsideTheAllowedPattern()
    // sourceWithNamespace, kind = "%{1 + 1}" -> StrutsException, message contains "struts.allowed.namespace.names"
@Test public void chainsWhenTheComputedNamespaceIsOfTheAllowedPattern()
    // sourceWithNamespace, kind = "/items" -> LocationResult saw "/pages/item-books.jsp"
@Test public void passesANameWithAMethodSeparatorOn()
    // sourceWithMethod -> no StrutsException about the allowed names (the proxy's own outcome, whatever it is today, is unchanged:
    //                    record it before Step 3 and assert the same after)
```

In `ChainResultTest`, one added JUnit 3 test: a hand-built result with a checker set, an invocation whose proxy returns a `null` namespace and no `namespace` param → the proxy factory is called with the `null` namespace (not refused).

- [ ] **Step 2: Run them to verify they fail**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='ActionChainResultTargetNameTest,ChainResultTest' > <log> 2>&1; echo "exit=$?"`
Expected: exit 1. `refusesAComputedNameOutsideTheAllowedPattern` fails because `LocationResult` saw `/pages/item-2.jsp` and nothing was thrown; the other three `refuses…` tests fail for the missing exception; the two `chains…` tests and `passesANameWithAMethodSeparatorOn` pass.

- [ ] **Step 3: Implement the check in `ActionChainResult.execute`**

Directly after `finalNamespace`, `finalActionName` and `finalMethodName` are computed and before the chain history is read: a non-null namespace the checker refuses, or a name it refuses, throws `StrutsException`. The message names the setting (`struts.allowed.namespace.names` / `struts.allowed.action.names`) and the refused text with its whitespace normalised (`StringUtils.normalizeSpace`).

- [ ] **Step 4: Run the tests, then every test that touches the chain result**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='ActionChainResultTargetNameTest,ChainResultTest,ActionChainResultTest,ChainingInterceptor*Test,DefaultActionInvocationTest' > <log> 2>&1; echo "exit=$?"`
Expected: exit 0. A hand-built `ActionChainResult` that fails with a `NullPointerException` on the checker gets `setActionNameChecker(container.getInstance(ActionNameChecker.class))` in its test.

- [ ] **Step 5: Commit**

`WW-6011 fix(core): check the action name and namespace a chain result computes against the allowed patterns`

---

### Task 3: The action tag checks its target

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/components/ActionComponent.java` (`executeAction`, a new setter)
- Test: `core/src/test/java/org/apache/struts2/views/jsp/ActionTagTest.java` (JUnit 3, existing)
- Modify: existing tests that execute a hand-built `ActionComponent` (`ActionComponentTest`, `AnotherActionComponentTest`, `ComponentTest`, as Step 4 shows)

**Interfaces:**
- Consumes: `ActionNameChecker` (Task 1); `struts-chain-target-names.xml` and `LocationResult` (Task 2).
- Produces: `@Inject public void setActionNameChecker(ActionNameChecker actionNameChecker)` on `ActionComponent`.

- [ ] **Step 1: Write the failing tests**

In `ActionTagTest`, with the dispatcher initialised on `struts-default.xml,struts-chain-target-names.xml`, `namespace="/items"`, `executeResult="true"`, and the shared `TestAction`'s existing `foo` property holding the text:

```java
public void testRunsAWildcardActionForAComputedNameOfTheAllowedPattern()
    // name="item-%{foo}", foo = "books" -> LocationResult saw "/pages/item-books.jsp"
public void testRefusesAComputedNameOutsideTheAllowedPattern()
    // name="item-%{foo}", foo = "%{1 + 1}" -> LocationResult saw nothing, tag.getProxy()... the component's proxy is null
public void testRethrowsARefusedNameWhenAskedTo()
    // same, rethrowException="true" -> StrutsException whose cause's message contains "struts.allowed.action.names"
public void testRefusesAComputedNamespaceOutsideTheAllowedPattern()
    // namespace="%{foo}", foo = "%{1 + 1}", name="item-books" -> LocationResult saw nothing
public void testPassesAMissingNamespaceOn()
    // namespace="%{missing}", name="item-books" -> not refused for the namespace (outcome as before Step 3: record, then assert the same)
```

- [ ] **Step 2: Run them to verify they fail**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='ActionTagTest' > <log> 2>&1; echo "exit=$?"`
Expected: exit 1. The three `Refuses…` / `Rethrows…` tests fail: for the name, `LocationResult` saw `/pages/item-2.jsp`. This is the first run of this route; if `testRefusesAComputedNameOutsideTheAllowedPattern` passes before Step 3, stop and re-read `ActionComponent.executeAction` — the route differs from the spec's reading and the spec needs correcting before any code.

- [ ] **Step 3: Implement the check in `ActionComponent.executeAction`**

Inside the existing `try`, before `createActionProxy`: the action name from the mapping, and the namespace when it is not `null`, are checked; a refusal throws `StrutsException` with the same message shape as Task 2. The existing `catch` then logs it and rethrows only under `rethrowException`.

- [ ] **Step 4: Run the tests, then every test that touches the component**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='ActionTagTest,ActionComponentTest,AnotherActionComponentTest,ComponentTest' > <log> 2>&1; echo "exit=$?"`
Expected: exit 0, with the setter added where a hand-built component now needs it.

- [ ] **Step 5: Commit**

`WW-6011 fix(core): check the action name and namespace the action tag computes against the allowed patterns`

---

### Task 4: `convertParam` inserts the matched text as it is

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/config/impl/AbstractMatcher.java:216`
- Test: `core/src/test/java/org/apache/struts2/config/impl/ActionConfigMatcherTest.java` (JUnit 3, existing)

- [ ] **Step 1: Write the failing test**

```java
public void testMatchedTextWithReplacementCharactersIsInsertedAsItIs() {
    // matcher with the pattern "item-*" and a result param "/pages/item-{1}.jsp"
    ActionConfig matched = matcher.match("item-a$1\\b");
    assertEquals("/pages/item-a$1\\b.jsp", matched.getResults().get("success").getParams().get("location"));
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='ActionConfigMatcherTest' > <log> 2>&1; echo "exit=$?"`
Expected: exit 1 — `IllegalArgumentException` or `IndexOutOfBoundsException` from `Matcher.appendReplacement`.

- [ ] **Step 3: Quote the replacement** with `Matcher.quoteReplacement` in `convertParam`.

- [ ] **Step 4: Run the matcher tests**

Run: `./mvnw test -DskipAssembly -pl core -Dtest='*MatcherTest' > <log> 2>&1; echo "exit=$?"`
Expected: exit 0.

- [ ] **Step 5: Commit**

`WW-6011 fix(core): insert wildcard-matched text with a dollar sign or a backslash as it is`

---

### Task 5: Whole-build check

- [ ] **Step 1: Search the repository's own configurations for targets the new check would refuse**

Search `apps/`, `plugins/*/src` and `core/src/test/resources` for chain results and `<s:action` / `<@s.action` names, and list any static name or namespace with a character outside the default patterns. Expected: none. Any hit is reported, not changed silently.

- [ ] **Step 2: Run the core suite**

Run: `./mvnw test -DskipAssembly -pl core > core/target/ww6011-core.log 2>&1; echo "exit=$?"`
Expected: exit 0.

- [ ] **Step 3: Run the rest of the reactor**

Run in the background: `./mvnw test -DskipAssembly > <scratchpad>/ww6011-reactor.log 2>&1; echo "exit=$?"`
Expected: exit 0. A Tiles failure in the reactor build phase alone is the known phase problem, not this change; a failure in a test that builds `ActionChainResult` or `ActionComponent` by hand is this change and gets the setter.

- [ ] **Step 4: Confirm the diff**

Run: `git diff --stat origin/main...HEAD`
Expected: the files named in Tasks 1–4, the spec and this plan.

The branch is not pushed by this plan. Before a push: the `reviewing-code-quality` skill on the final branch, an independent code review, then the `reviewing-security-before-pr` skill. The PR description carries the spec's two behaviour differences for the 7.6.0 Version Notes and its two follow-ups.
