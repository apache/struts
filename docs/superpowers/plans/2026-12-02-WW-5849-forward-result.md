# WW-5849 Forward Result Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a `forward` result that transfers a request server-side to an opted-in action, with a fresh value stack, re-bound request parameters and an explicit two-sided hand-off. `chain` stays untouched.

**Architecture:** `ActionForwardResult` creates a nested `ActionProxy` for a static target with a fresh `ValueStack`, the way `ActionComponent` runs `<s:action>`. Opt-in is a flag on `ActionConfig`, set by the XML `forward-target` attribute or by Convention from `@ForwardTarget`, with a run-time fallback to the annotation on the target class. Hand-off values travel in the target's `ActionContext` and are applied by a new `forwardParams` interceptor placed after `params`. A startup validator in `DefaultConfiguration` rejects dynamic targets and reports missing or un-opted targets, missing interceptors and cycles.

**Tech Stack:** Java 17, Struts core + Convention plugin, JUnit 3 (`XWorkTestCase`/`StrutsInternalTestCase`) and JUnit 4, AssertJ, Mockito, Maven (`./mvnw`).

**Spec:** `docs/superpowers/specs/2026-11-08-WW-5849-action-forward-design.md` (rollout step 1 only; deprecation is 7.7.0 and removal is 8.0.0, both separate tickets).

## Global Constraints

- Fix version 7.6.0; every new public type and method carries `@since 7.6.0` in its Javadoc.
- `chain`, `ChainingInterceptor`, `Unchainable` and `struts.chaining.*` do not change behaviour.
- No `${...}` evaluation of `actionName`, `namespace` or `method`, and no wildcard `{n}` substitution into them.
- `@ForwardTarget` is not `@Inherited`. No marker interface, no negative marker.
- `@ForwardParameter` is separate from `@StrutsParameter`; it covers top-level setters on the action only: no nested paths, no ModelDriven model.
- Hand-off is applied after `params`; when both set a property, the hand-off wins.
- Action errors, field errors and messages are not carried over.
- Depth limit default `5`, constant `struts.forward.maxDepth`; exceeding it throws `StrutsException`.
- Startup problems (missing or un-opted target, missing `forwardParams` interceptor, cycle) log WARN and fail startup in devMode. A dynamic target always fails startup.
- Naming: no `XWork*`; no boolean flag arguments (use a no-arg marking method such as `Builder.forwardTarget()`).
- Tests: match the style of the file you extend; JUnit 3 classes name methods `testXxx()`; never JUnit 5.
- Public framing stays functional: a cleaner way to transfer between actions. Commits are `WW-5849 <type>(<scope>): ...`.
- Build with `./mvnw ... > /tmp-file 2>&1; echo $?` and judge by the exit code, not a grep.

## Plan decisions beyond the spec

These were settled while planning. Each is flagged for review in the PR.

1. **Convention fallback in 7.x.** The spec says Convention does not forward to an un-opted `foo-bar`. In 7.6.0, an un-opted `foo-bar` keeps today's implicit **chain**, otherwise Convention apps would break before `chain` is even deprecated. "Opted-in → forward, otherwise nothing" becomes true with the 8.0.0 removal. Task 6 updates the spec.
2. **The cycle check covers explicit `forward` results only.** Implicit Convention forwards always go from `foo` to the longer name `foo-bar`, so a cycle made only of implicit forwards is impossible. A mixed cycle needs an explicit back-edge, which the check sees or the depth limit stops.
3. **`basicStack` also gets `forwardParams`.** Every shipped stack that contains `params` gets it, not only the ones the spec lists: `basicStack`, `paramsPrepareParamsStack` (after the second `params`), `defaultStack`, `restDefaultStack`, `beanValidationDefaultStack`.
4. **The startup validator also checks target existence and opt-in.** This answers the spec's "left to the builder" question about catching it at configuration time. The run-time checks stay as a backstop.
5. **Names:** result class `ActionForwardResult`, result type `forward`, XML attribute `forward-target="true"`, annotations `@ForwardTarget` (class) and `@ForwardParameter` (setter), result param `pass`, interceptor `forwardParams` (`ForwardParametersInterceptor`).

## Review Focus

1. **A wildcard action with `{1}` in a forward target** (`<action name="go-*"><result type="forward">{1}</result>`). Expected: configuration fails, because the target would be picked by the URL. Pinned in Task 5.
2. **`tokenSession` re-submitting a request whose result was a forward.** Expected: the saved invocation's `getResult()` returns the target's final result, so the target action does not run twice. Pinned in Task 3.
3. **A JSP or tag in the target's result reading the request-scoped value stack.** Expected: it sees the target's stack, and the source's stack is back on the request after the forward. Pinned in Task 3.
4. **A proxied target action (Spring AOP).** Expected: `@ForwardTarget` and `@ForwardParameter` are read from the ultimate target class. Pinned in Tasks 3 and 4.
5. **A hand-off value of `null` into a primitive setter, or a type that cannot convert.** Expected: dropped and logged at WARN; the request continues. Pinned in Task 4.

---

### Task 1: Opt-in flag on `ActionConfig`, XML attribute, `struts-7.6.dtd`

**Files:**
- Modify: `core/src/main/java/org/apache/struts2/config/entities/ActionConfig.java` (field next to `extensions` at :72, copy constructor :95-102, `equals`/`hashCode`/`toString`, Builder next to `extensions(...)` at :392)
- Modify: `core/src/main/java/org/apache/struts2/config/providers/XmlDocConfigurationProvider.java:493-519` (`buildActionConfig`)
- Modify: `core/src/main/java/org/apache/struts2/config/impl/ActionConfigMatcher.java:142-153`
- Create: `core/src/main/resources/struts-7.6.dtd` (copy of `struts-7.5.dtd` plus the attribute)
- Modify: `core/src/main/java/org/apache/struts2/config/StrutsXmlConfigurationProvider.java:47-55` (`STRUTS_DTD_MAPPINGS`)
- Test: `core/src/test/java/org/apache/struts2/config/providers/XmlConfigurationProviderForwardTargetTest.java`, fixture `core/src/test/resources/org/apache/struts2/config/providers/struts-forward-target.xml` (DOCTYPE `-//Apache Software Foundation//DTD Struts Configuration 7.6//EN`, system id `https://struts.apache.org/dtds/struts-7.6.dtd`)

**Interfaces:**
- Produces: `boolean ActionConfig.isForwardTarget()`; `ActionConfig.Builder ActionConfig.Builder.forwardTarget()` (marks; no argument). DTD: `<!ATTLIST action ... forward-target (true|false) "false">`.

- [ ] **Step 1: Write the failing tests** (style: `XmlConfigurationProviderHttpMethodTest`, extends `StrutsInternalTestCase`)

```java
public void testForwardTargetAttributeMarksAction() {
    loadConfigurationProviders(new StrutsXmlConfigurationProvider(CONFIG));
    assertThat(actionConfig("", "Target").isForwardTarget()).isTrue();
}
public void testNoAttributeMeansNotForwardTarget() {
    loadConfigurationProviders(new StrutsXmlConfigurationProvider(CONFIG));
    assertThat(actionConfig("", "Plain").isForwardTarget()).isFalse();
}
public void testWildcardActionKeepsForwardTarget() {
    loadConfigurationProviders(new StrutsXmlConfigurationProvider(CONFIG));
    assertThat(actionConfig("", "TargetWild-execute").isForwardTarget()).isTrue();
}
public void testInvalidForwardTargetValueFailsValidation() // forward-target="yes" in a second fixture → ConfigurationException
```

- [ ] **Step 2: Run them and confirm they fail**

Run: `./mvnw test -DskipAssembly -pl core -Dtest=XmlConfigurationProviderForwardTargetTest > target-ft.log 2>&1; echo $?`
Expected: non-zero; compile error on `isForwardTarget`.

- [ ] **Step 3: Implement.** Add the field (default `false`) and copy it in the copy constructor; include it in `equals`, `hashCode` and `toString` (` - forward target`). `buildActionConfig` calls `.forwardTarget()` when `"true".equals(actionElement.getAttribute("forward-target"))`. `ActionConfigMatcher` calls `.forwardTarget()` when `orig.isForwardTarget()`. Add the DTD and its public-id mapping.

- [ ] **Step 4: Run the tests and confirm they pass**, then run `-Dtest='XmlConfigurationProvider*Test,ActionConfigMatcherTest'` to confirm nothing else moved. Expected: exit 0.

- [ ] **Step 5: Commit** — `WW-5849 feat(core): add forward-target attribute and struts-7.6.dtd`

---

### Task 2: `@ForwardTarget`, `@ForwardParameter`, opt-in helper, Convention flag

**Files:**
- Create: `core/src/main/java/org/apache/struts2/forward/ForwardTarget.java` (`@Target(TYPE) @Retention(RUNTIME) @Documented`, not `@Inherited`)
- Create: `core/src/main/java/org/apache/struts2/forward/ForwardParameter.java` (`@Target(METHOD) @Retention(RUNTIME) @Documented`)
- Create: `core/src/main/java/org/apache/struts2/forward/ForwardTargets.java`
- Modify: `plugins/convention/src/main/java/org/apache/struts2/convention/PackageBasedActionConfigBuilder.java:1030-1041` (`createActionConfig`)
- Test: `core/src/test/java/org/apache/struts2/forward/ForwardTargetsTest.java` (JUnit 4), and a test in `plugins/convention/src/test/java/org/apache/struts2/convention/PackageBasedActionConfigBuilderTest.java` matching its existing style

**Interfaces:**
- Produces:
  - `static boolean ForwardTargets.isForwardTarget(ActionConfig config, Class<?> actionClass)`: true if `config.isForwardTarget()` or `actionClass` is directly annotated with `@ForwardTarget`. Callers pass the ultimate target class (via `ProxyService.ultimateTargetClass`) for proxies; `actionClass` may be `null`.
  - `static void ForwardTargets.requireStatic(String paramName, String value)`: throws `ConfigurationException` when `value` contains `${` or a wildcard placeholder `{` followed by a digit. The message names the param and value.
  - `static boolean ForwardTargets.isStatic(String value)`: the predicate behind `requireStatic`.

- [ ] **Step 1: Write the failing tests**

```java
@Test public void annotatedClassIsForwardTarget()      // config flag false, class @ForwardTarget → true
@Test public void subclassOfAnnotatedClassIsNot()       // class extends an annotated class → false
@Test public void configFlagAloneIsEnough()             // flag true, class null → true
@Test public void dollarExpressionIsNotStatic()         // isStatic("${next}") == false
@Test public void wildcardPlaceholderIsNotStatic()      // isStatic("{1}") == false; isStatic("step{2}") == false
@Test public void literalNameIsStatic()                 // isStatic("show") == true; isStatic("a-b_c") == true
```
Convention: an action class annotated `@ForwardTarget` yields an `ActionConfig` with `isForwardTarget() == true`; an un-annotated one yields `false`.

- [ ] **Step 2: Run them and confirm they fail**

Run: `./mvnw test -DskipAssembly -pl core -Dtest=ForwardTargetsTest > target-fts.log 2>&1; echo $?` — expected non-zero (missing types).

- [ ] **Step 3: Implement** the two annotations, `ForwardTargets`, and in `createActionConfig` call `actionConfig.forwardTarget()` when `actionClass.isAnnotationPresent(ForwardTarget.class)`.

- [ ] **Step 4: Run the core test, install core, then run the Convention test.** `./mvnw install -DskipAssembly -DskipTests -pl core > target-inst.log 2>&1; echo $?`, then `./mvnw test -DskipAssembly -pl plugins/convention -Dtest=PackageBasedActionConfigBuilderTest > target-pbacb.log 2>&1; echo $?`. Expected: exit 0 for each.

- [ ] **Step 5: Commit** — `WW-5849 feat(core): add ForwardTarget and ForwardParameter annotations`

---

### Task 3: `ActionForwardResult`: static, opted-in, isolated, depth-limited

**Files:**
- Create: `core/src/main/java/org/apache/struts2/result/NestedActionResult.java`
- Create: `core/src/main/java/org/apache/struts2/result/ActionForwardResult.java`
- Create: `core/src/main/java/org/apache/struts2/forward/ForwardContext.java`
- Modify: `core/src/main/java/org/apache/struts2/result/ActionChainResult.java` (implements `NestedActionResult`; no behaviour change)
- Modify: `core/src/main/java/org/apache/struts2/DefaultActionInvocation.java:146-175` (`getResult()` loop on `NestedActionResult`) and the `getResult()` Javadoc in `ActionInvocation.java`
- Modify: `core/src/main/java/org/apache/struts2/StrutsConstants.java` (next to the chaining constants at :840-843), `core/src/main/resources/org/apache/struts2/default.properties` (`struts.forward.maxDepth=5`), `core/src/main/resources/struts-default.xml` (result type `forward` next to `chain` at :34)
- Test: `core/src/test/java/org/apache/struts2/result/ActionForwardResultTest.java` (extends `StrutsInternalTestCase`), fixture `core/src/test/resources/org/apache/struts2/result/struts-forward.xml` (7.6 DOCTYPE), test actions in `core/src/test/java/org/apache/struts2/result/forward/` (`ForwardSourceAction`, `ForwardTargetAction` annotated `@ForwardTarget`, `NotForwardableAction`, `LoopAAction`/`LoopBAction` for depth)

**Interfaces:**
- Consumes: `ActionConfig.isForwardTarget()` (Task 1); `ForwardTargets.isForwardTarget(...)`, `ForwardTargets.requireStatic(...)` (Task 2).
- Produces:
  - `interface NestedActionResult extends Result { ActionProxy getProxy(); }`
  - `class ActionForwardResult implements NestedActionResult` with `public static final String DEFAULT_PARAM = "actionName"`, setters `setActionName(String)`, `setNamespace(String)`, `setMethod(String)`, `setPass(String)` (Task 4 uses it; here it is only stored), `@Inject` setters for `ActionProxyFactory`, `ValueStackFactory`, `ProxyService`, and `@Inject(value = StrutsConstants.STRUTS_FORWARD_MAX_DEPTH) setMaxDepth(String)`.
  - `StrutsConstants.STRUTS_FORWARD_MAX_DEPTH = "struts.forward.maxDepth"`.
  - `ForwardContext.DEPTH = "struts.forward.depth"` (Integer), `ForwardContext.HANDOFF = "struts.forward.handoff"` (`Map<String, Object>`), `static int ForwardContext.currentDepth(ActionContext)` (0 when absent).

- [ ] **Step 1: Write the failing tests**

```java
public void testForwardRunsTargetAndRendersItsResult()        // proxy for "source" returns; executed result is the target's
public void testTargetDoesNotSeeSourceOnItsStack()             // target's stack root contains no ForwardSourceAction
public void testRequestParametersAreBoundOnTarget()            // request param "name" lands on target's @StrutsParameter setter
public void testSourceErrorsAndMessagesAreNotCarried()         // source addActionError/addFieldError/addActionMessage; target has none
public void testChainInterceptorOnTargetCopiesNothing()        // target stack includes "chain"; source property with same name not copied
public void testForwardToNonOptedTargetThrows()                // StrutsException, message names "NotForwardable"
public void testDepthLimitThrows()                             // LoopA → LoopB → LoopA..., maxDepth=5 → StrutsException "depth limit [5]"
public void testDynamicTargetIsRejectedAtRunTime()             // result built programmatically with actionName "${next}" → ConfigurationException
public void testRequestValueStackIsTargetsDuringAndSourcesAfter() // Review Focus 3: target action reads request attribute struts.valueStack == its own stack; after execute the attribute is the source stack again
public void testGetResultUnwindsToTargetsResult()              // Review Focus 2: source invocation.getResult() returns the target's final (dispatcher) result, not the ActionForwardResult
public void testProxiedTargetIsRecognisedAsForwardTarget()     // Review Focus 4: ProxyService stub reports the action as proxy of ForwardTargetAction; forward succeeds
```

- [ ] **Step 2: Run them and confirm they fail**

Run: `./mvnw test -DskipAssembly -pl core -Dtest=ActionForwardResultTest > target-afr.log 2>&1; echo $?` — expected non-zero.

- [ ] **Step 3: Implement `ActionForwardResult.execute(ActionInvocation)`** in this order:
  1. `requireStatic` on `actionName`, `namespace`, `method`; `namespace` defaults to the source proxy's namespace. Never call `TextParseUtil.translateVariables`.
  2. `depth = ForwardContext.currentDepth(source context) + 1`; if `depth > maxDepth`, throw `StrutsException("Forward depth limit [" + maxDepth + "] exceeded forwarding to " + ns + "/" + name)`.
  3. Build the target's extra context with `ActionContext.of()` and a **fresh** `valueStackFactory.createValueStack()`, carrying over from the source context only: parameters, session, application, locale, servlet request, servlet response, servlet context, container. Put `ForwardContext.DEPTH`. Do **not** carry conversion errors, the action invocation or the value stack.
  4. `proxy = actionProxyFactory.createActionProxy(ns, name, method, extraContext, true, true)`.
  5. Opt-in: resolve the target class from `proxy.getAction()` through `proxyService` (ultimate target class when proxied); if `!ForwardTargets.isForwardTarget(proxy.getConfig(), targetClass)`, throw `StrutsException` naming the namespace and action.
  6. As `ActionComponent.java:250-275` does: remember the request's `ServletActionContext.STRUTS_VALUESTACK_KEY`, set it to `proxy.getInvocation().getStack()`, `proxy.execute()`, restore in `finally`.

  `DefaultActionInvocation.getResult()` walks `NestedActionResult` instead of `ActionChainResult`. `equals`/`hashCode` on `actionName`, `namespace`, `method`, as `ActionChainResult` does.

- [ ] **Step 4: Run the new test, then `-Dtest='ActionForwardResultTest,ActionChainResultTest,ChainResultTest,ChainingInterceptorTest,DefaultActionInvocationTest'`.** Expected: exit 0.

- [ ] **Step 5: Commit** — `WW-5849 feat(core): add forward result with isolated stack and depth limit`

---

### Task 4: Explicit hand-off: `pass` param and `forwardParams` interceptor

**Files:**
- Create: `core/src/main/java/org/apache/struts2/interceptor/ForwardParametersInterceptor.java`
- Modify: `core/src/main/java/org/apache/struts2/result/ActionForwardResult.java` (collect `pass` values; the interceptor guard)
- Modify: `core/src/main/resources/struts-default.xml` (declare `forwardParams`; add it directly after `params` in `basicStack`, after the **second** `params` in `paramsPrepareParamsStack`, and after `params` in `defaultStack`)
- Modify: `plugins/rest/src/main/resources/struts-plugin.xml` (`restDefaultStack`), `plugins/bean-validation/src/main/resources/struts-plugin.xml` (`beanValidationDefaultStack`): after `params`
- Test: `core/src/test/java/org/apache/struts2/interceptor/ForwardParametersInterceptorTest.java` (JUnit 4, Mockito for the invocation); extend `ActionForwardResultTest` and its fixture for the end-to-end cases

**Interfaces:**
- Consumes: `ForwardContext.HANDOFF` (Task 3), `@ForwardParameter` (Task 2).
- Produces: interceptor name `forwardParams`; `ActionForwardResult.setPass(String)` takes a comma-separated list of simple property names (each must match `[A-Za-z_$][A-Za-z0-9_$]*`; anything else throws `ConfigurationException` from the setter).

- [ ] **Step 1: Write the failing tests**

```java
// ForwardParametersInterceptorTest
@Test public void setsValueOnAnnotatedSetter()                 // HANDOFF {"userId": 42L} → target.getUserId() == 42L
@Test public void dropsValueWithoutAnnotationAndWarns()         // setter without @ForwardParameter: value not set; LogCapture has WARN naming "userId"
@Test public void ignoresNestedNamesAndModel()                  // ModelDriven target: value is not set on the model
@Test public void convertsWhenTypesDiffer()                     // "42" into a long setter → 42L
@Test public void dropsUnconvertibleOrNullPrimitiveAndWarns()   // Review Focus 5: "abc" into long, null into int → unchanged, WARN, invoke() still called
@Test public void readsAnnotationFromUltimateTargetClass()      // Review Focus 4: proxied target
@Test public void noHandoffIsANoOp()
// ActionForwardResultTest additions
public void testOnlyNamesOnBothSidesCross()                     // pass="userId,secret"; target accepts userId only → secret not set
public void testHandoffWinsOverRequestParameter()               // request userId=1, source passes 7 → target sees 7
public void testHandoffToStackWithoutForwardParamsThrows()      // target uses a stack lacking forwardParams, pass non-empty → StrutsException naming forwardParams
public void testPassWithInvalidNameFailsConfiguration()         // pass="user.id" → ConfigurationException
```

- [ ] **Step 2: Run them and confirm they fail** — `./mvnw test -DskipAssembly -pl core -Dtest='ForwardParametersInterceptorTest,ActionForwardResultTest' > target-fp.log 2>&1; echo $?`; expected non-zero.

- [ ] **Step 3: Implement.**
  - `ActionForwardResult`: for each `pass` name, read the value with `ReflectionProvider.getValue(name, sourceContextMap, sourceAction)` into a `LinkedHashMap`, and put it under `ForwardContext.HANDOFF` in the target's extra context (Task 3, step 3). If the map is non-empty and `proxy.getConfig().getInterceptors()` holds no `ForwardParametersInterceptor` instance, throw `StrutsException` before `proxy.execute()`.
  - `ForwardParametersInterceptor.intercept`: read `HANDOFF` from the invocation context; for each entry find the writable property on the ultimate target class via `OgnlUtil.getBeanInfo` whose **write method** carries `@ForwardParameter`. If none, WARN and drop. Invoke the setter directly when the value is assignable (non-null to a primitive counts as assignable via boxing). Otherwise convert with `TypeConverter.convertValue(context, action, writeMethod, name, value, paramType)`; a `null` result or `NO_CONVERSION_POSSIBLE` means WARN and drop. Then `return invocation.invoke()`.

- [ ] **Step 4: Run the tests,** then run the full core suite once: `./mvnw test -DskipAssembly -pl core > target-core.log 2>&1; echo $?`, plus `-pl plugins/rest,plugins/bean-validation` after installing core. Expected: exit 0.

- [ ] **Step 5: Commit** — `WW-5849 feat(core): hand off named values to forward targets`

---

### Task 5: Startup validation: dynamic targets, missing targets, interceptors, cycles

**Files:**
- Create: `core/src/main/java/org/apache/struts2/forward/ForwardConfigValidator.java`
- Modify: `core/src/main/java/org/apache/struts2/config/impl/DefaultConfiguration.java:463-502` (`buildRuntimeConfiguration`: build the `RuntimeConfigurationImpl`, run the validator on it, return it)
- Test: `core/src/test/java/org/apache/struts2/forward/ForwardConfigValidatorTest.java` (extends `StrutsInternalTestCase`, uses `LogCapture`), fixtures under `core/src/test/resources/org/apache/struts2/forward/` (`struts-forward-valid.xml`, `-dynamic.xml`, `-wildcard.xml`, `-missing-target.xml`, `-not-opted.xml`, `-no-interceptor.xml`, `-cycle.xml`)

**Interfaces:**
- Consumes: `ForwardTargets` (Task 2), `ActionForwardResult` class name and `DEFAULT_PARAM` (Task 3), `ForwardParametersInterceptor` (Task 4).
- Produces: `ForwardConfigValidator(ObjectFactory objectFactory, boolean devMode)` with `void validate(RuntimeConfiguration runtimeConfiguration) throws ConfigurationException`.

- [ ] **Step 1: Write the failing tests**

```java
public void testValidConfigurationLogsNothing()
public void testDollarExpressionTargetFailsEvenOutsideDevMode()     // ConfigurationException naming the action and "${"
public void testWildcardPlaceholderTargetFailsEvenOutsideDevMode()  // Review Focus 1: <action name="go-*"><result type="forward">{1}</result>
public void testMissingTargetWarns()                                // WARN names the target; devMode=true → ConfigurationException
public void testNotOptedTargetWarns()                               // same split
public void testPassToTargetWithoutForwardParamsWarns()             // same split
public void testCycleWarnsWithPath()                                // A→B→A: message contains "/A -> /B -> /A"; devMode → ConfigurationException
public void testEachCycleReportedOnce()
```

- [ ] **Step 2: Run them and confirm they fail** — `./mvnw test -DskipAssembly -pl core -Dtest=ForwardConfigValidatorTest > target-fcv.log 2>&1; echo $?`.

- [ ] **Step 3: Implement.** Iterate `getActionConfigs()`. For every `ResultConfig` whose class name is `ActionForwardResult`, read `actionName` (`DEFAULT_PARAM`), `namespace` (defaults to the action's namespace) and `method`; run `ForwardTargets.requireStatic` unconditionally. Resolve the target with `getActionConfig(ns, name)`. Missing, not opted in (load the class with `objectFactory.getClassInstance` and skip the class check when the class name contains `{` or fails to load), or `pass` present while the target has no `ForwardParametersInterceptor`: each one is `report(message)`. Then build the edge map `"ns/name" → targets` and run a DFS with an on-stack set; report each cycle once, rotated so it starts at its smallest node, as `a -> b -> a`. `report` throws `ConfigurationException` when `devMode`, else `LOG.warn`. `devMode` comes from `container.getInstance(String.class, StrutsConstants.STRUTS_DEVMODE)`.

- [ ] **Step 4: Run the test,** then `-Dtest='*Configuration*Test,XmlConfigurationProvider*Test'`. Expected: exit 0.

- [ ] **Step 5: Commit** — `WW-5849 feat(core): validate forward targets and cycles at startup`

---

### Task 6: Convention implicit forward and `@Result(type = "forward")`

**Files:**
- Modify: `plugins/convention/src/main/java/org/apache/struts2/convention/ConventionUnknownHandler.java:309-320`
- Modify: `docs/superpowers/specs/2026-11-08-WW-5849-action-forward-design.md` ("Convention plugin" section: un-opted `foo-bar` keeps the implicit chain until 8.0.0; cycle check covers explicit forwards only, with the reason)
- Test: `plugins/convention/src/test/java/org/apache/struts2/convention/ConventionUnknownHandlerTest.java` (extends `TestCase`, EasyMock/Mockito as already used there), plus an annotation-config test in the existing Convention integration tests using `@Result(name = "next", type = "forward", location = "target")`

**Interfaces:**
- Consumes: `ActionConfig.isForwardTarget()` (Task 1), result type `forward` (Task 3).

- [ ] **Step 1: Write the failing tests**

```java
public void testImplicitTransferToOptedInActionIsForward()   // pkg has "foo-bar" with forwardTarget(); result built from the "forward" ResultTypeConfig
public void testImplicitTransferToNotOptedActionIsChain()    // pkg has "foo-bar" without the flag; "chain" ResultTypeConfig as today
public void testAnnotatedForwardResultResolves()             // @Result(type = "forward") builds an ActionForwardResult with actionName "target"
```

- [ ] **Step 2: Run them and confirm they fail** (install core first, as in Task 2): `./mvnw test -DskipAssembly -pl plugins/convention -Dtest=ConventionUnknownHandlerTest > target-cuh.log 2>&1; echo $?`.

- [ ] **Step 3: Implement.** Pick `"forward"` when `chainedToConfig.isForwardTarget()`, else `"chain"`; the log line names which one.

- [ ] **Step 4: Run the full Convention module.** `./mvnw test -DskipAssembly -pl plugins/convention > target-conv.log 2>&1; echo $?`. Expected: exit 0.

- [ ] **Step 5: Commit** — `WW-5849 feat(convention): forward implicitly to opted-in actions`

---

### Task 7: Documentation (struts-site, separate repository and PR)

**Files (in `apache/struts-site`, its own worktree and branch `WW-5849-forward-result`):**
- Create: `source/core-developers/forward-result.md` (pages are named `<type>-result.md`, e.g. `chain-result.md`, `dispatcher-result.md`)
- Modify: `source/core-developers/result-types.md` (list `forward`), `chain-result.md`, `action-chaining.md` and `chaining-interceptor.md` (each points to `forward`), `struts-default-xml.md` (the new `forwardParams` interceptor in the stacks)

- [ ] **Step 1: Write the page.** It covers: what `forward` is and how it differs from `dispatcher` (which forwards to a resource) and `chain`; `@ForwardTarget` and `forward-target="true"`; `pass` and `@ForwardParameter`; precedence over request parameters; the depth limit and `struts.forward.maxDepth`; the startup checks; Convention's implicit forward; the `struts-7.6.dtd` DOCTYPE; a `chain` → `forward` migration section (opt in the target, list the values, change the type, drop the `chain` interceptor reference).
- [ ] **Step 2: Build the site locally** with the repo's documented command and check that the page renders and its links resolve.
- [ ] **Step 3: Commit and open a draft PR** — `WW-5849 docs: document the forward result`, body links WW-5849 and the core PR.

---

## Finish

- [ ] Run `/code-review` on the whole branch diff; fix real findings.
- [ ] Run `/security-review` (the diff touches code). Before reading its output, read `SECURITY.md` and `THREAT_MODEL.md`. A real finding means stop: no push, private disclosure.
- [ ] `git status` for stray `??` probe files; stage explicit paths only.
- [ ] Push to `feat/WW-5849-forward-result` (draft PR #2129). Update the PR title to `WW-5849 Add a forward result to replace action chaining` and the body with the plan decisions above.
- [ ] Add the 7.6.0 Version Notes line on the restricted draft page 467435895 when the PR merges, not before.
