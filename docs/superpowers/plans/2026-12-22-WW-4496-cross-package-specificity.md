# WW-4496 Cross-Package Specificity Ordering Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Convention actions sharing a namespace are matched most-specific-first even when split across Java packages.

**Architecture:** `PackageConfig` remembers the comparator given to `reorderActionConfigs`. A new package-private class in core collects one namespace's actions and returns them in match order; `DefaultConfiguration.buildRuntimeConfiguration` uses it. No Convention production code changes.

**Tech Stack:** Java 17, JUnit 4, Maven (`./mvnw`)

**Spec:** `docs/superpowers/specs/2026-12-22-WW-4496-cross-package-specificity-design.md`

## Global Constraints

- XML-defined and inherited actions keep today's order and come before the sorted Convention actions.
- No new constant. The last package merged still wins a duplicate action name.
- New test classes are JUnit 4; `PackageConfigBuilderReorderTest` is JUnit 3 (`testXxx`), match it.
- ASF license header on every new file. No `@since` on members; `@since 7.6.0` on new types. Default to no comments.
- Commits: `WW-4496 type(scope): description` with the `Co-Authored-By` trailer. Stage explicit paths.

## Review Focus

- XML general pattern and Convention specific pattern in one namespace: XML still wins (Task 2).
- Convention action overriding an XML action name: keeps the XML position, uses the Convention config (Task 1).
- Convention packages inheriting wildcard actions from a parent: inherited ones stay first (Task 1).
- The same action name in two Convention packages: one entry, last merged wins (Task 1).
- An application with no Convention packages: order identical to today (Task 1).

---

### Task 1: Ordered merge in core

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/config/entities/PackageConfig.java` (field, copy constructor, getter, `reorderActionConfigs`)
- Create: `core/src/main/java/org/apache/struts2/config/impl/NamespaceActionConfigs.java`
- Modify: `core/src/main/java/org/apache/struts2/config/impl/DefaultConfiguration.java` (`buildRuntimeConfiguration`)
- Test: `core/src/test/java/org/apache/struts2/config/entities/PackageConfigBuilderReorderTest.java`
- Test (create): `core/src/test/java/org/apache/struts2/config/impl/NamespaceActionConfigsTest.java`

**Interfaces:**
- Produces: `public Optional<Comparator<String>> PackageConfig.getActionNameComparator()`; empty unless `reorderActionConfigs` was called on the builder.
- Produces: `final class NamespaceActionConfigs` (package-private) with `void add(PackageConfig packageConfig, UnaryOperator<ActionConfig> toFullConfig)` and `Map<String, ActionConfig> inMatchOrder()`.

- [ ] **Step 1: Write the failing `PackageConfig` tests**

```java
public void testReorderActionConfigsRecordsComparator() {
    Comparator<String> comparator = Comparator.reverseOrder();
    PackageConfig config = new PackageConfig.Builder("test").reorderActionConfigs(comparator).build();

    assertSame(comparator, config.getActionNameComparator().orElseThrow());
    assertSame(comparator, new PackageConfig.Builder(config).build().getActionNameComparator().orElseThrow());
}

public void testActionNameComparatorIsEmptyByDefault() {
    assertTrue(new PackageConfig.Builder("test").build().getActionNameComparator().isEmpty());
}
```

- [ ] **Step 2: Implement in `PackageConfig`**

A `private transient Comparator<String> actionNameComparator` field, copied in the copy constructor, set by `reorderActionConfigs`, wrapped by the getter. Leave `equals` and `hashCode` alone. Extend the `reorderActionConfigs` javadoc: packages given the same comparator are also ordered together when they share a namespace.

- [ ] **Step 3: Run**

Run: `./mvnw test -DskipAssembly -pl core -Dtest=PackageConfigBuilderReorderTest`
Expected: PASS, 3 tests

- [ ] **Step 4: Write the failing `NamespaceActionConfigsTest`**

Helper `pkg(String name, Comparator<String> comparator, PackageConfig parent, String... actionNames)` builds a package; a null comparator skips `reorderActionConfigs`, a null parent skips `addParent`. Each action's class name is the package name, so the winner is visible. `SORT` is one shared `Comparator.reverseOrder()`. Pass `UnaryOperator.identity()`. Each test asserts `List.copyOf(inMatchOrder().keySet())`:

| Test | Packages added, in order | Expected |
|---|---|---|
| `packagesWithoutComparatorKeepDeclarationOrder` | x(none: b, a), y(none: d, c) | b, a, d, c |
| `packagesSharingAComparatorAreSortedTogether` | x(SORT: d, a), y(SORT: c, b) | d, c, b, a |
| `actionsWithoutComparatorComeFirst` | x(none: a), y(SORT: b, c) | a, c, b |
| `inheritedActionsComeBeforeSortedOnes` | x(SORT, parent p(none: a): c), y(SORT, parent p: d) | a, d, c |
| `overriddenActionKeepsItsPlace` | x(none: a, b), y(SORT: a, c) | a, b, c; `a` has class name `y` |
| `lastPackageWinsADuplicateName` | x(SORT: a), y(SORT: a) | a; class name `y` |

- [ ] **Step 5: Run to verify it fails**

Run: `./mvnw test -DskipAssembly -pl core -Dtest=NamespaceActionConfigsTest`
Expected: compilation failure, `NamespaceActionConfigs` not found

- [ ] **Step 6: Implement `NamespaceActionConfigs` and use it**

State: `Map<String, ActionConfig> configs` (`LinkedHashMap`) and `Map<Comparator<String>, Set<String>> sortedNames` (`LinkedHashMap`).

- `add`: for each entry of `getAllActionConfigs()`, a name not yet in `configs` goes to `sortedNames` under the package's comparator only if the package has one and none of its parents' `getAllActionConfigs()` contains the name. Then always `configs.put(name, toFullConfig.apply(value))`.
- `inMatchOrder`: a new `LinkedHashMap` with the names in no sorted set, in `configs` order, then each sorted set ordered by its comparator.

In `buildRuntimeConfiguration`, keep a `Map<String, NamespaceActionConfigs>` per namespace, call `add(packageConfig, config -> buildFullActionConfig(packageConfig, config))`, and convert to `Map<String, Map<String, ActionConfig>>`, preserving namespace order, before building `RuntimeConfigurationImpl`. The `namespaceConfigs` (default action) handling does not change.

- [ ] **Step 7: Run the core suite**

Run: `./mvnw test -DskipAssembly -pl core`
Expected: BUILD SUCCESS (check Maven's exit code)

- [ ] **Step 8: Commit**

`WW-4496 fix(core): order actions of packages sharing a namespace together`

### Task 2: Prove it end to end through Convention

**Files:**
- Delete the untracked probe: `plugins/convention/src/test/java/ww4496/`, `plugins/convention/src/test/java/org/apache/struts2/convention/WW4496*.java`, `plugins/convention/src/test/resources/ww4496-*.xml`
- Create fixtures: `plugins/convention/src/test/java/specificity/alpha/`, `plugins/convention/src/test/java/specificity/beta/`
- Create: `plugins/convention/src/test/resources/struts-convention-cross-package-specificity.xml`
- Create: `plugins/convention/src/test/java/org/apache/struts2/convention/CrossPackageSpecificityTest.java`

**Interfaces:**
- Consumes: the runtime order from Task 1, through `configuration.getRuntimeConfiguration()`.

- [ ] **Step 1: Create the fixtures**

Each class has one method, `@Action(...) public String execute()` returning `"success"`. Each Java package holds one specific and one general pattern, so no order of whole packages passes:

| Class | `@Namespace` | `@Action` |
|---|---|---|
| `alpha.ByIdAction` | `/dataset/` | `{id}` |
| `alpha.EditAction` | `/dataset` | `{id}/edit` |
| `alpha.NestedSlugAction` | `/dataset` | `{id}/{section}/{slug}` |
| `beta.ColumnsAction` | `/dataset` | `columns/{id}` |
| `beta.SlugAction` | `/dataset` | `{id}/{slug}` |
| `beta.NestedEditAction` | `/dataset` | `{id}/{section}/edit` |
| `beta.XmlRivalAction` | `/xml` | `{id}/edit` |

The XML file sets `struts.enable.SlashesInActionNames=true`, `struts.mapper.alwaysSelectFullNamespace=false`, `struts.patternMatcher=namedVariable`, `struts.convention.package.locators.disable=true`, `struts.convention.action.packages=specificity`. It also declares package `xml-first` (namespace `/xml`, extends `convention-default`) with action `{id}/{slug}`, class `org.apache.struts2.ActionSupport`.

- [ ] **Step 2: Write the test**

`CrossPackageSpecificityTest extends StrutsJUnit4TestCase<Object>`, `getConfigPath()` returns `"struts-plugin.xml,struts-convention-cross-package-specificity.xml"`. Helper `String route(String uri)` resolves `getActionMapping(uri)` and returns the class name of `getActionConfig(mapping.getNamespace(), mapping.getName())`.

```java
assertEquals(EditAction.class.getName(), route("/dataset/5/edit.action"));          // literalSegmentBeatsVariable
assertEquals(SlugAction.class.getName(), route("/dataset/5/foo.action"));           // generalPatternStillReachable
assertEquals(ColumnsAction.class.getName(), route("/dataset/columns/5.action"));    // ticketExampleReachesColumns
assertEquals(NestedEditAction.class.getName(), route("/dataset/5/a/edit.action"));  // nestedLiteralSegmentBeatsVariable
assertEquals(ActionSupport.class.getName(), route("/xml/5/edit.action"));           // xmlPatternIsMatchedFirst
```

One test method per line, named as in the comments; do not copy the comments.

- [ ] **Step 3: Watch it fail without the fix**

Temporarily make `NamespaceActionConfigs.inMatchOrder()` return `configs`, then run:
`./mvnw test -DskipAssembly -pl plugins/convention -am -Dtest=CrossPackageSpecificityTest -Dsurefire.failIfNoSpecifiedTests=false`
Expected: exactly one of `literalSegmentBeatsVariable` and `nestedLiteralSegmentBeatsVariable` fails, whichever way the hash falls; `ticketExampleReachesColumns` may fail with it. Undo the edit and confirm with `git diff --stat`.

- [ ] **Step 4: Run with the fix, then the whole Convention suite**

Run the Step 3 command. Expected: PASS, 5 tests.
Run: `./mvnw package -DskipAssembly -pl plugins/convention -am`
Expected: BUILD SUCCESS, so the new fixtures do not leak into other scans

- [ ] **Step 5: Commit**

`WW-4496 test(convention): cover specificity order across Java packages`

### After the tasks

Run `reviewing-code-quality`, a code review, then `reviewing-security-before-pr` on the final diff before pushing. The Breaking changes line goes on the 7.6.0 Version Notes page when the PR merges.
