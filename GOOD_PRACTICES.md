<!--
  Licensed to the Apache Software Foundation (ASF) under one or more
  contributor license agreements.  See the NOTICE file distributed with
  this work for additional information regarding copyright ownership.
  The ASF licenses this file to You under the Apache License, Version 2.0
  (the "License"); you may not use this file except in compliance with
  the License.  You may obtain a copy of the License at

      http://www.apache.org/licenses/LICENSE-2.0

  Unless required by applicable law or agreed to in writing, software
  distributed under the License is distributed on an "AS IS" BASIS,
  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  See the License for the specific language governing permissions and
  limitations under the License.
-->
# Good Practices

The code conventions maintainers check in review, written down for contributors and the agents
that help them. Read this before writing code; [`CLAUDE.md`](CLAUDE.md) holds the build commands
and test setup, [`AGENTS.md`](AGENTS.md) the rules for AI agents.

Every change should fix its problem **and** leave the code it touches a little better. Each rule
says what belongs in your pull request and what is better proposed as a follow-up, so that
improving the code never turns a small fix into a sprawling one.

Security concerns are not code-quality findings: follow [`SECURITY.md`](SECURITY.md) instead.

## Rules

### Match the test class's style; new test classes are JUnit 4
**Rule:** A test added to an existing class uses that class's style; a new test class uses JUnit 4, and JUnit 3 classes move to JUnit 4 through follow-up tickets. Never add JUnit 5 (Jupiter).
**Why:** Classes extending `XWorkTestCase` are JUnit 3: they run only `public void testXxx()` methods, and an `@Test`-annotated method in one of them silently never runs while the suite stays green. See the Testing section of [`CLAUDE.md`](CLAUDE.md).
**In this PR:** In a JUnit 3 class, name the method `testXxx()` with no annotations; in a JUnit 4 class, use `@Test`. A brand-new test class is JUnit 4.
**Follow-up:** Migrate a touched JUnit 3 class to JUnit 4 by switching it to the JUnit 4 base class: `XWorkJUnit4TestCase` for an `XWorkTestCase` subclass, `StrutsJUnit4InternalTestCase` for a `StrutsInternalTestCase` subclass. Where the class inherits a JUnit 3 test harness with no JUnit 4 counterpart (for example `AbstractUITagTest`), the follow-up is migrating that harness, as a ticket of its own. Either way it gets its own ticket rather than riding along in an unrelated PR.
**Example:**
```java
// In a class that extends XWorkTestCase
public void testRejectsBlankName() { ... }   // runs
@Test public void rejectsBlankName() { ... } // silently never runs
```

### Expected value first in assertions
**Rule:** Pass the expected value first and the actual value second to `assertEquals`, `assertSame` and `assertArrayEquals`; `assertNotEquals` and `assertNotSame` take the unexpected value first, in the same position.
**Why:** JUnit prints the first argument of `assertEquals`, `assertSame` and `assertArrayEquals` as "expected", so a swapped call fails with a message that reads backwards. SonarCloud reports the swap as `java:S3415`; on `main` it flags `org.junit.Assert` calls and not the same swap in a JUnit 3 class calling the methods inherited from `TestCase`, so migrating a class to JUnit 4 makes Sonar report swaps on lines the diff never changed.
**In this PR:** Put the expected value first in every assertion you add or change. When the PR migrates a test class to JUnit 4, check every assertion in that class, because the migration is what makes Sonar report the unchanged ones.
**Follow-up:** Swapped assertions on lines the PR doesn't change, in a class it touches without migrating or in a class it doesn't touch.
**Example:**
```java
// Before: on failure the real name is printed as "expected"
assertEquals(bean.getName(), "Jan");
// After
assertEquals("Jan", bean.getName());
// Or with AssertJ, which takes the actual value in assertThat
assertThat(bean.getName()).isEqualTo("Jan");
```

### No boolean flag arguments
**Rule:** Don't add a `boolean` parameter that switches a method between two behaviours.
**Why:** A flag makes a method do two things and makes every caller carry a decision it didn't make; on a protected hook it also changes every subclass's signature.
**In this PR:** Name the two behaviours as two methods, or lift the decision into a named step before or after the loop that needs it, leaving existing signatures untouched.
**Follow-up:** Existing flag arguments on public or protected API you didn't touch.
**Example:**
```java
// Before
addPattern(attributes, validator, rejectsBlank);
// After
addPattern(attributes, validator);
if (rejectsBlank(validators)) { admitBlankInPattern(attributes); }
```

### Don't reassign method parameters
**Rule:** Never assign a new value to a method parameter.
**Why:** The reader can no longer trust that a parameter holds what the caller passed.
**In this PR:** Put the derived value in a new local and use it from there on. When renaming uses, keep the rename out of comments and string literals.
**Follow-up:** None.
**Example:**
```java
// Before
value = value.trim();
// After
String trimmed = value.trim();
```

### No null guards on required beans
**Rule:** Don't guard a required, container-injected bean with `!= null`.
**Why:** In production the bean is always injected; the guard exists only for hand-built test objects and hides real wiring bugs.
**In this PR:** Inject the bean in the test (`container.inject(...)`) or set a stub through its setter. If that leaves an old field or setter unused, deprecate it (next rule).
**Follow-up:** None.
**Example:**
```java
// Before
if (escaper != null) { escaped = escaper.escape(config, value); }
// After — the test injects it
container.inject(tag);
```

### Deprecations carry the annotation and a removal ticket
**Rule:** Every deprecation is the Javadoc `@deprecated` tag, the `@Deprecated(since = "X", forRemoval = true)` annotation, and a ticket to remove it in the next major version.
**Why:** Without `forRemoval` the compiler warning is the weak one, and without a ticket nothing tracks the cleanup.
**In this PR:** Javadoc `@deprecated since X, use {@link Y}` plus the annotation; `since` is the root `pom.xml` version without `-SNAPSHOT`. Don't name the removal version or ticket in the Javadoc.
**Follow-up:** The removal ticket, targeting the next major version, naming the deprecating ticket.
**Example:**
```java
/** @deprecated since 7.6.0, use {@link #get(Object)} */
@Deprecated(since = "7.6.0", forRemoval = true)
public Object get(String key) { ... }
```

### `@since` on new types, not on their members
**Rule:** A new class carries `@since` once, on the class. Member-level `@since` is only for members added to a class that already existed.
**Why:** Member tags in a new class repeat the class tag; several Javadoc blocks end up containing nothing else.
**In this PR:** One `@since` on each new type; one on each member you add to an existing type (a new method, a new constant).
**Follow-up:** None.
**Example:**
```java
/** @since 7.6.0 */
public class StrutsTagEscaper implements TagEscaper {
    public String escape(EscapeConfig config, String value) { ... }   // no @since here
}
```

### No TODOs that point at unfiled tickets
**Rule:** Don't write `// TODO(WW-XXXX)` unless the ticket exists, and prefer no TODO at all.
**Why:** A TODO pointing at nothing tells future readers a task is tracked when it isn't, and rots in place.
**In this PR:** Leave it out of the code. Put the concern in the PR description.
**Follow-up:** If the concern is real, it becomes a ticket; reference the real id only once it exists.
**Example:**
```java
// Before
// TODO(WW-XXXX): walk the root only once
// After: no comment; "Suggested follow-ups" in the PR description says it
```

### Default implementations are named `Struts*`
**Rule:** The framework's default implementation of an interface is `Struts<Interface>`, not `Default<Interface>`.
**Why:** The `Struts*` prefix marks the framework-provided implementation consistently across the codebase.
**In this PR:** Name new default implementations `Struts*`, and register them under that class in `struts-beans.xml`.
**Follow-up:** Renaming existing public `Default*` classes needs a deprecation path and its own ticket.
**Example:** `StrutsWebJarUrlProvider implements WebJarUrlProvider`, not `DefaultWebJarUrlProvider`.

### Never create XWork-named things; migrate what you touch
**Rule:** New files, classes and keys say `struts`, never `xwork`. When a change edits something XWork-named that is internal or test-only, rename it in the same PR.
**Why:** XWork was folded into Struts; the leftover names are the last visible seam, and every new one grows it. Neighbouring files often still say `xwork-*`, so copying a sibling is the usual trap.
**In this PR:** Name new test fixtures `struts-<topic>.xml`, starting from an existing `struts-*.xml`. `git mv` internal or test-only XWork names you touch and update their references, even where the references are in other files.
**Follow-up:** Renaming public API (`XWorkTestCase`, `XWorkConverter`, validator DTD public ids, bean names in `struts-beans.xml`) needs its own ticket: one class or method gets a deprecated alias for a minor line; a family of interfaces, generics or enums waits for the next major version instead of shims.
**Example:** `xwork-test-interceptor-params.xml` → `struts-interceptor-params.xml`.

### Don't add properties to the shared `TestAction`
**Rule:** Don't add properties to the shared `TestAction`; a test that needs a property `TestAction` lacks uses an action of its own.
**Why:** `DebuggingInterceptorTest` compares a dump of every `TestAction` property, so a new getter fails a test far from yours, and only in the full core suite.
**In this PR:** In an `AbstractUITagTest` subclass, override `getAction()` to push the dedicated action; elsewhere, push or set an instance of the dedicated action where the test now uses `new TestAction()`.
**Follow-up:** None.
**Example:** `ConstraintAction` already has a `birthday: Date` property; use it, or add a small action of your own.

### Default to no comment
**Rule:** Write a comment only for what can't live anywhere better.
**Why:** A comment is untested and unversioned on its own, and drifts out of date silently.
**In this PR:** Put what the code does into names; put an invariant into a test; put history and rejected alternatives into the commit message or PR description; put tickets and decisions in the issue. What survives is usually an off-screen constraint or a line that looks optional but is load-bearing, in the shortest form that carries it. Match the comment density of the file, and treat a comment longer than the code it describes as a smell.
**Follow-up:** None.
**Example:**
```java
// Before: fourteen lines of history above a one-line constant
// After: the constant, a test that pins its value, the history in the PR description
```

## General principles

What to look for in a diff, beyond the rules above:

- **One reason to change.** A method or class that gains a second, unrelated job in this PR should be split while it is still small.
- **Duplication the PR introduces.** Copying an existing block to change one line usually means a shared helper with a parameter that is a value, not a flag.
- **Small, named steps.** A long method is easier to review as a few private methods whose names say what each step does.
- **Depend on interfaces the container provides.** Inject collaborators instead of constructing or looking them up statically, so tests can substitute them.
- **Extend through existing extension points.** Prefer a new bean behind an existing interface over a new branch inside framework code.
- **Tests that can fail.** A test should fail if the behaviour it names breaks; assert on outcomes, not on mocks having been called.

Apply these to code the PR touches. A principle violated in code the PR doesn't touch is a follow-up.

## Follow-up tickets

Follow-ups are filed in Jira: <https://issues.apache.org/jira/projects/WW>. A draft carries:

- **Summary:** imperative, specific (`Migrate ActionSupportTest to JUnit 4`).
- **Type:** Improvement for a code change, Task for cleanup or a removal ticket.
- **Component:** one of the existing names, never a new one: `Core`, `Core Tags`, `Core Interceptors`, `XML Validators`, `Plugin - <Name>` (e.g. `Plugin - REST`, `Plugin - JSON`, `Plugin - Convention`, `Plugin - Tiles`), `Build Management`, `Maven Archetypes`, `Unit Tests`, `Documentation`. Test-only changes such as a JUnit migration use `Unit Tests`; conversion and other core work without its own name uses `Core`.
- **Fix version:** left blank; the maintainers set it.
- **Description:** what to change, which files, why it is worth doing, and the PR it came out of.

Pull requests for the follow-up are titled `WW-XXXX <Description>` once the ticket exists. Contributors
without a Jira account put the same text in a "Suggested follow-ups" section of their PR
description, and a maintainer files it.
