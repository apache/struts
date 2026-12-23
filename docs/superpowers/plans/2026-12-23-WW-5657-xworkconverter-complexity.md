# WW-5657 XWorkConverter Complexity Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Split `XWorkConverter.convertValue` into private helpers without changing what it does.

**Architecture:** Tests that pin the current lookup order and error handling come first and pass on the old code. Then `convertValue` is split inside the same class, and the class-level annotation loop body moves into a helper.

**Tech Stack:** Java 17, JUnit 3 (`XWorkTestCase`), Maven wrapper.

**Spec:** `docs/superpowers/specs/2026-12-23-WW-5657-xworkconverter-complexity-design.md`

## Global Constraints

- No public or protected signature changes. `handleConversionException` keeps its unused `object` parameter and `buildConverterMapping` keeps `throws Exception`.
- `catch (Throwable)` in `getConverter` stays.
- No existing test is modified.
- `XWorkConverterTest` is JUnit 3: `public void testXxx()`, no `@Test`.
- The class is not renamed (WW-5995, 8.0.0).
- No method parameter is reassigned, and comments are kept to what a name cannot say (`GOOD_PRACTICES.md`).
- Work in `/Users/lukaszlenart/Projects/Apache/struts/.worktrees/WW-5657`, branch `WW-5657-xworkconverter-complexity`. Stage explicit paths only. Commits end with `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`.

Paths below are shortened: `XWorkConverter.java` is in `core/src/main/java/org/apache/struts2/conversion/impl/`, `XWorkConverterTest.java` in `core/src/test/java/org/apache/struts2/conversion/impl/`.

## Review Focus

Each has a test in Task 1.

1. The context holds a last bean class but no last property: a `CompoundRoot` target falls back to the arguments.
2. Conversion to `String`: the converter is looked up by the value's class, except for a `String[]` value.
3. No default converter is set: a failed conversion is still reported, not thrown.
4. A target with a null property name: no exception, and the class-level converter is used.
5. A converter fails for a `CompoundRoot` target: the error is stored under the property name from the context.

---

### Task 1: Pin the current behaviour of `convertValue`

**Files:**
- Test: `XWorkConverterTest.java` (add at the end of the class)

**Interfaces:**
- Produces: the tests below, which Task 2 must keep green.

- [ ] **Step 1: Add the two fixtures**

`LookupRecordingConverter` replaces the property-level lookup, so a test controls and sees each call:

```java
public static class LookupRecordingConverter extends XWorkConverter {
    final Map<String, TypeConverter> converters = new HashMap<>();
    final List<String> lookups = new ArrayList<>();

    public LookupRecordingConverter() {
        super();
    }

    @Override
    protected Object getConverter(Class clazz, String property) {
        String lookup = clazz.getSimpleName() + "#" + property;
        lookups.add(lookup);
        return converters.get(lookup);
    }
}

private LookupRecordingConverter lookupRecordingConverter() {
    LookupRecordingConverter recording = container.inject(LookupRecordingConverter.class);
    recording.setTypeConverterHolder(new StrutsTypeConverterHolder());
    return recording;
}
```

`TypeConverter` has one abstract method, so converters in the tests are lambdas:
`(ctx, target, member, property, value, toClass) -> ...`.

- [ ] **Step 2: Add the tests**

`context` is the existing field. `Cat`, `User`, `Foo` and `CompoundRoot` are in `org.apache.struts2.util` or `org.apache.struts2.test`; add the missing `CompoundRoot` import.

```java
public void testCompoundRootTargetUsesTheLastAccessedBeanAndProperty() {
    LookupRecordingConverter recording = lookupRecordingConverter();
    recording.converters.put("User#name", (ctx, target, member, property, value, toClass) -> "converted " + property);
    context.put(XWorkConverter.LAST_BEAN_CLASS_ACCESSED, User.class);
    context.put(XWorkConverter.LAST_BEAN_PROPERTY_ACCESSED, "name");

    Object result = recording.convertValue(context, new CompoundRoot(), null, "argument", 1, String.class);

    assertEquals("converted name", result);
    assertEquals(List.of("User#name"), recording.lookups);
}

public void testCompoundRootTargetReportsTheErrorUnderTheLastAccessedProperty() {
    LookupRecordingConverter recording = lookupRecordingConverter();
    recording.converters.put("User#name", (ctx, target, member, property, value, toClass) -> {
        throw new IllegalArgumentException("expected");
    });
    context.put(XWorkConverter.LAST_BEAN_CLASS_ACCESSED, User.class);
    context.put(XWorkConverter.LAST_BEAN_PROPERTY_ACCESSED, "name");
    context.put(XWorkConverter.REPORT_CONVERSION_ERRORS, Boolean.TRUE);

    Object result = recording.convertValue(context, new CompoundRoot(), null, "argument", 1, String.class);

    assertEquals(TypeConverter.NO_CONVERSION_POSSIBLE, result);
    assertEquals(Set.of("name"), ActionContext.of(context).getConversionErrors().keySet());
}

public void testCompoundRootTargetWithoutALastPropertyUsesTheArguments() {
    LookupRecordingConverter recording = lookupRecordingConverter();
    context.put(XWorkConverter.LAST_BEAN_CLASS_ACCESSED, User.class);
    context.remove(XWorkConverter.LAST_BEAN_PROPERTY_ACCESSED);

    recording.convertValue(context, new CompoundRoot(), null, "argument", "1", Integer.class);

    assertEquals(List.of("CompoundRoot#argument"), recording.lookups);
}

public void testPropertyPathLookupFollowsThePropertyLookup() {
    LookupRecordingConverter recording = lookupRecordingConverter();
    recording.converters.put("User#cat.name", (ctx, target, member, property, value, toClass) -> "by path");
    context.put(XWorkConverter.LAST_BEAN_CLASS_ACCESSED, User.class);
    context.put(ReflectionContextState.CURRENT_PROPERTY_PATH, "cat");

    assertEquals("by path", recording.convertValue(context, new Cat(), null, "name", 1, String.class));
    assertEquals(List.of("Cat#name", "User#cat.name"), recording.lookups);
}

public void testPropertyLookupWinsOverThePropertyPathLookup() {
    LookupRecordingConverter recording = lookupRecordingConverter();
    recording.converters.put("Cat#name", (ctx, target, member, property, value, toClass) -> "by property");
    context.put(XWorkConverter.LAST_BEAN_CLASS_ACCESSED, User.class);
    context.put(ReflectionContextState.CURRENT_PROPERTY_PATH, "cat");

    assertEquals("by property", recording.convertValue(context, new Cat(), null, "name", 1, String.class));
    assertEquals(List.of("Cat#name"), recording.lookups);
}

public void testNullTargetSkipsThePropertyLookup() {
    LookupRecordingConverter recording = lookupRecordingConverter();
    context.put(XWorkConverter.LAST_BEAN_CLASS_ACCESSED, User.class);
    context.put(ReflectionContextState.CURRENT_PROPERTY_PATH, "cat");

    assertEquals(1, recording.convertValue(context, null, null, "name", "1", Integer.class));
    assertEquals(List.of("User#cat.name"), recording.lookups);
}

public void testNullContextSkipsThePropertyPathLookup() {
    LookupRecordingConverter recording = lookupRecordingConverter();
    recording.registerConverter(Foo.class.getName(), (ctx, target, member, property, value, toClass) -> "by class");

    assertEquals("by class", recording.convertValue(null, new Cat(), null, "name", "1", Foo.class));
    assertEquals(List.of("Cat#name"), recording.lookups);
}

public void testNullPropertyFallsBackToTheClassLevelConverter() {
    XWorkConverter freshConverter = container.inject(XWorkConverter.class);
    freshConverter.setTypeConverterHolder(new StrutsTypeConverterHolder());
    freshConverter.registerConverter(Foo.class.getName(), (ctx, target, member, property, value, toClass) -> "by class");

    assertEquals("by class", freshConverter.convertValue(context, new Cat(), null, null, "1", Foo.class));
}

public void testConversionToStringUsesTheConverterOfTheValueClass() {
    LookupRecordingConverter recording = lookupRecordingConverter();
    recording.registerConverter(Cat.class.getName(), (ctx, target, member, property, value, toClass) -> "by value class");
    recording.registerConverter(String.class.getName(), (ctx, target, member, property, value, toClass) -> "by target class");

    assertEquals("by value class", recording.convertValue(context, null, null, null, new Cat(), String.class));
    assertEquals("by target class", recording.convertValue(context, null, null, null, new String[]{"a"}, String.class));
}

public void testExceptionFromTheConverterLookupPropagates() {
    XWorkConverter failing = new XWorkConverter() {
        @Override
        protected Object getConverter(Class clazz, String property) {
            throw new IllegalStateException("lookup failed");
        }
    };

    try {
        failing.convertValue(context, new Cat(), null, "name", "1", Integer.class);
        fail("the lookup exception must not become a conversion error");
    } catch (IllegalStateException e) {
        assertEquals("lookup failed", e.getMessage());
    }
}

public void testConversionWithoutADefaultConverter() {
    LookupRecordingConverter recording = lookupRecordingConverter();
    recording.setDefaultTypeConverter(null);
    context.put(XWorkConverter.REPORT_CONVERSION_ERRORS, Boolean.TRUE);

    assertEquals(5, recording.convertValue(context, null, null, "age", "5", Integer.class));
    assertEquals(TypeConverter.NO_CONVERSION_POSSIBLE,
            recording.convertValue(context, null, null, "age", "abc", Integer.class));
    assertEquals(Set.of("age"), ActionContext.of(context).getConversionErrors().keySet());
}
```

- [ ] **Step 3: Run them against the unchanged class**

Run: `mkdir -p target && ./mvnw -q test -DskipAssembly -pl core -Dtest=XWorkConverterTest > target/ww5657.log 2>&1; echo $?; tail -30 target/ww5657.log`
Expected: `0`. A failing new test means its expectation of the old code is wrong: fix the test, never the class.

- [ ] **Step 4: Commit** as `WW-5657 test(core): pin how XWorkConverter finds and invokes a converter`

---

### Task 2: Split `convertValue`

**Files:**
- Modify: `XWorkConverter.java:278-365` (`convertValue`) and `:494-498` (`getClassProperty`)

**Interfaces:**
- Consumes: Task 1's tests.
- Produces, all private:
  - `record BeanProperty(Class<?> beanClass, String name)`; `beanClass` is null when there is no target
  - `BeanProperty resolveBeanProperty(Map<String, Object> context, Object target, String property)`
  - `TypeConverter findConverter(Map<String, Object> context, BeanProperty beanProperty, Object value, Class toClass)`
  - `TypeConverter findPropertyPathConverter(Map<String, Object> context, String property)`
  - `TypeConverter findClassConverter(Object value, Class toClass)`
  - `Object invokeConverter(TypeConverter converter, Map<String, Object> context, Object target, Member member, String property, Object value, Class toClass)`

- [ ] **Step 1: Add the helpers**

  - `resolveBeanProperty` absorbs `getClassProperty`, which is deleted. It uses the context values only for a `CompoundRoot` target, a non-null context, and both values present. A null target keeps the `property` argument as the name.
  - `findConverter` tries the property on `beanClass`, then `findPropertyPathConverter`, then `findClassConverter`. The first two are skipped when `beanClass` or `context` is null.
  - `findClassConverter` calls `lookup(value.getClass())` when `toClass` is `String` and `value` is neither null nor a `String[]`; otherwise `lookup(toClass)`.
  - `invokeConverter` uses `converter`, else `defaultTypeConverter`, else `super.convertValue(value, toClass)`.
  - Keep the existing debug messages for the property-level and global-level lookups and both fallbacks. Keep the XW-297 comment on the path lookup.

- [ ] **Step 2: Reduce `convertValue` to the flow**

The order matters: both lookups stay outside the `try`, and everything after the resolution uses `beanProperty.name()`.

```java
if (value != null && toClass == value.getClass()) {
    return value;
}

BeanProperty beanProperty = resolveBeanProperty(context, target, property);
TypeConverter converter = findConverter(context, beanProperty, value, toClass);

try {
    return invokeConverter(converter, context, target, member, beanProperty.name(), value, toClass);
} catch (Exception e) {
    LOG.debug("Unable to convert value to [{}] for property [{}]", toClass, beanProperty.name(), e);
    handleConversionException(context, beanProperty.name(), value, target, toClass);
    return TypeConverter.NO_CONVERSION_POSSIBLE;
}
```

- [ ] **Step 3: Run the class's tests** with the Task 1 Step 3 command. Expected: `0`.

- [ ] **Step 4: Check that the tests notice a wrong property name**

With Edit, change `beanProperty.name()` to `property` in the `invokeConverter` and `handleConversionException` calls, confirm the change with `git diff`, and rerun.
Expected: `testCompoundRootTargetUsesTheLastAccessedBeanAndProperty` and `testCompoundRootTargetReportsTheErrorUnderTheLastAccessedProperty` fail. Undo with Edit and rerun. Expected: `0`.

- [ ] **Step 5: Commit** as `WW-5657 refactor(core): split XWorkConverter.convertValue into lookup and invocation`

---

### Task 3: Flatten the class-level annotation loop and verify the branch

**Files:**
- Modify: `XWorkConverter.java:567-588` (`processClassLevelAnnotations`)

**Interfaces:**
- Produces: `private void registerClassLevelConversion(Map<String, Object> mapping, TypeConversion tc, Class clazz)`

- [ ] **Step 1: Move the inner loop body into `registerClassLevelConversion`**

Both inner `continue` statements become early returns; the WARN and debug messages stay word for word. The outer loop uses `if (annotation instanceof Conversion conversion)` around the inner loop, so no `continue` remains. `testClassLevelEmptyKeyRegistersNoMapping` and `testClassLevelEntriesAfterAKeyCollisionAreStillRegistered` already cover both guards.

- [ ] **Step 2: Run the full core suite**

Run: `mkdir -p target && ./mvnw test -DskipAssembly -pl core > target/ww5657-core.log 2>&1; echo $?; grep "Tests run:" target/ww5657-core.log | tail -1`
Expected: `0`, with 0 failures and 0 errors.

- [ ] **Step 3: Check the constraints**

Run: `git diff origin/main -- core/src/main | grep -E '^[-+].*(public|protected) '`
Expected: no output.
Run: `git diff origin/main --numstat -- core/src/test`
Expected: one file, `XWorkConverterTest.java`, with 0 deleted lines.

- [ ] **Step 4: Commit** as `WW-5657 refactor(core): register class-level conversions in a helper`

- [ ] **Step 5: Review before pushing**

Run `/code-review`, then the `reviewing-code-quality` skill, then `reviewing-security-before-pr` on the final diff. Push and open the PR only after these pass and Łukasz agrees. SonarCloud runs on the PR: S3776 and S135 must be gone from `XWorkConverter.java`; S1172, S112 and S1181 stay.
