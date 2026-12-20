# Value stack entry kinds and model-only parameter binding

- **Date:** 2026-12-20
- **Tickets:** [WW-5974](https://issues.apache.org/jira/browse/WW-5974) and [WW-5975](https://issues.apache.org/jira/browse/WW-5975) (7.7.0), [WW-5976](https://issues.apache.org/jira/browse/WW-5976) and [WW-5977](https://issues.apache.org/jira/browse/WW-5977) (8.0.0)
- **OGNL:** [#780](https://github.com/orphan-oss/ognl/issues/780) path builder, [#781](https://github.com/orphan-oss/ognl/issues/781) per-node accessor, both for 3.6.0 and 4.0
- **Status:** design, not yet approved

Items marked **(proposal)** were put forward during the design discussion and not explicitly confirmed. Everything else was decided.

## 1. Intent

An action carries more than request input: services, configuration, state, and data prepared for the view. Today a request parameter is resolved against the whole value stack, so the action and its model are both binding targets, and `@StrutsParameter` only narrows which members qualify. Members with different origins still sit side by side on the same object.

This design gives request input exactly one place to land. The model of a `ModelDriven` action is the only object a request can write to. The action, and everything else on the value stack, is read-only for expressions and serves the view. The action's own code reads the model and decides what to do with it.

To make that a property of the stack and not of position, each stack entry records what it is (its role) and what expressions may do with it (its kind).

## 2. Goals, non-goals, anti-goals

**Goals**

- Request-origin data is written only to the model of a `ModelDriven` action.
- A stack entry's role and kind are recorded, so no code has to guess by position.
- A parameter name is turned into a restricted property path by Struts and never parsed as an OGNL expression on this route.
- 7.7.0 adds all of this without changing default behaviour. 8.0.0 makes it the default.
- An application can find out, before switching, which of its parameters would stop binding.

**Non-goals**

- A separate output object for JSON and REST results. They keep serialising the model of a `ModelDriven` action. This is a possible follow-up.
- Limiting how deep below the model a parameter can reach. The model is bindable at any depth; documentation recommends a dedicated form class.
- A per-instance OGNL runtime for parameters ([#779](https://github.com/orphan-oss/ognl/issues/779)). It is OGNL 4 work and can tighten the 8.0.0 side later.
- A third kind for writes by the framework only. It was considered and dropped for now.
- Making an action partially writable through `@StrutsParameter` under the new mode. It was considered and dropped: it puts request input and trusted members back on one object.
- Carrying the kind below the first step of a path.

**Anti-goals**

- Any change in 7.x behaviour with the new setting at its default.
- A method-call node in a path built from a parameter name.
- Protection that depends only on an accessor refusing a write. See section 6.3.

## 3. Terms

| Term | Meaning |
|---|---|
| Entry | One element of the value stack root, with its object, role and kind |
| Role | What the entry is: action, model, text provider, pushed by a tag, pushed by a validator, unspecified |
| Kind | `writable` or `viewable` |
| Writable | Expressions may read it and write it |
| Viewable | Expressions may read it, never write it |
| Request-origin route | Request parameters, cookies, action-mapping parameters, aliases, JSON and REST request bodies |
| Config-origin route | Static parameters, the scope interceptor, action chaining |
| Read stack | The value stack that templates, tags and validators evaluate against |
| Binding stack | The separate stack `ParametersInterceptor.toNewStack` builds to apply parameters |

**Kinds by role**

| Role | Kind |
|---|---|
| Model of a `ModelDriven` action | writable |
| Action | viewable |
| Text provider at the bottom of the stack | viewable |
| Objects pushed by tags and validators | viewable |
| Anything pushed without a role | viewable |

## 4. Current behaviour this design changes

- `CompoundRoot` is a `CopyOnWriteArrayList<Object>`. `CompoundRootAccessor` walks it top to bottom and uses the first object that has the property, for reads and for writes.
- `ModelDrivenInterceptor` pushes the model on top of the action. `StrutsParameterAuthorizer.resolveTarget`, `JSONResult.findRootObject` and `JSONInterceptor` (its "model overrides action" `peek()`) take the top entry to be the model. `RefreshModelBeforeResult` finds the old model by identity but puts the new one back on top.
- The REST `ContentTypeInterceptor` does not use the stack for this; it calls `getModel()` on the action.
- `ParametersInterceptor.toNewStack` already builds a separate stack for binding with the context values cleared. Its root is a new list holding the same objects.
- For a `ModelDriven` action, `StrutsParameterAuthorizer.isAuthorizedOnModelDrivenAction` walks the root in the order the accessor does and judges the object that takes the name:
  - `class` is refused first.
  - The model takes it: it binds without an annotation.
  - The action takes it: the annotation is required.
  - An object below the action takes it: the annotation is required on that object.
  - No object in the root takes it: it is passed on, on the assumption that a custom property accessor on the model handles it.
- `StaticParametersInterceptor` and `AliasInterceptor` write with `setValue(name, value)` on a copy of the stack, and `ScopeInterceptor` on the stack itself; all three let the scan find the target.
- `StaticParametersInterceptor` also adds the static parameters to the request parameters by default (`merge`), so they reach `ParametersInterceptor` a second time as request input.
- A parameter name is parsed by the full OGNL grammar, and node types that are not wanted are refused afterwards by `ParameterNodeGuard`, which `OgnlUtil.setParameter` applies to the parsed tree.
- With `struts.parameters.requireAnnotations` and `struts.parameters.requireAnnotations.enforceOnResolvedMember` both on, `ParametersInterceptor.applyParametersOnStack` also installs a `ParameterMemberGuard` for each parameter, which checks `@StrutsParameter` on each member OGNL resolves; the model is exempt by identity.

## 5. Stage one, 7.7.0

### 5.1 WW-5974: entries with role and kind

No behaviour change.

- Add the entry type, the role and the kind. **(proposal)** Names: `StackEntry`, `StackEntryRole`, `StackEntryKind`, in `org.apache.struts2.util`.
- `CompoundRoot` keeps the entry beside each object. `push(Object)`, `peek()`, `pop()`, `cutStack(int)` and the `List` methods keep returning and accepting the raw objects.
- Add `push(Object, StackEntryRole)` and a way to look an entry up by role and by object identity.
- `push(Object)` records the role as unspecified, which is viewable.
- Entries stay consistent through every way the list can change: `add`, `remove`, `pop`, `cutStack`, copying a root into a new stack (`ValueStackFactory.createValueStack(ValueStack)`), and serialisation.
- The framework's own pushes state their role: `ModelDrivenInterceptor` (model), `DefaultActionInvocation` (action), the text provider at the bottom, tags (`s:push`, `s:iterator`, `s:bean`, `s:i18n` and the others that push), validators.
- These stop relying on position and ask for the model entry:
  - `StrutsParameterAuthorizer.resolveTarget`
  - `JSONResult.findRootObject`
  - `JSONInterceptor`, where it falls back to `peek()`
  - `ModelDrivenInterceptor.RefreshModelBeforeResult`, which keeps what it does today (remove the old model, push the new one on top) and pushes the new one with the model role

### 5.2 WW-5975: model-only binding, opt-in

**The setting. (proposal)** One setting with three values, so 8.0.0 changes a default and not a mechanism:

| `struts.parameters.bindingTarget` | `ModelDriven` action | Other action | Default in |
|---|---|---|---|
| `annotated` | today's rules | today's rules | 7.7.0 |
| `model` | model only | today's `@StrutsParameter` rules | |
| `modelOnly` | model only | nothing binds | 8.0.0 |

Offering `modelOnly` already in 7.7.0 lets an application try the 8.0.0 behaviour early. The decided part is: opt-in in 7.x, and in 8.0.0 an action without a model binds nothing.

**What 7.7.0 enforces, and what it does not (proposal)**

- Under `model` and `modelOnly`, the kinds are applied on the request-origin routes and on the config-origin writers listed below. Nothing else changes.
- A general expression write, such as `stack.setValue(name, value)` from application code or an assignment in a template, still reaches the action in 7.7.0. "Read-only for expressions" in section 1 is the 8.0.0 state, reached through WW-5976 and the `hardened` guard level. The 7.7.0 documentation must describe the mode as "request input is written only to the model", not as a read-only action.

**Where the mode is applied (proposal)**

- The request-origin routes apply it through one shared component, before they ask the `ParameterAuthorizer`. The authorizer is still asked afterwards, so a custom one can refuse more but cannot widen the target.
- The mode is not applied inside `ParameterAuthorizer.isAuthorized` for every caller. `ChainingInterceptor` calls it with the action as the target and must keep working under `modelOnly`.

**Interaction with the existing settings (proposal)**

- For a `ModelDriven` action under `model` and `modelOnly`, `struts.parameters.requireAnnotations` and its transition mode do not change what binds on request-origin routes: the model is the only target either way.
- For another action under `model`, today's rules apply unchanged, including `requireAnnotations` off and the transition-mode exemption.
- For another action under `modelOnly`, nothing binds, so those settings do not change what binds there either.

**Request-origin routes under `model` and `modelOnly`, for a `ModelDriven` action**

- The target is the object of the model entry. A name the model does not declare is not bound and is not resolved against the action.
- `@StrutsParameter` on the action's own members has no effect on these routes.
- The rule from section 4 becomes: the model takes the name, it binds; otherwise it does not. A model that relies on a custom property accessor for names introspection cannot see is the case to test.
- If there is no model entry, because `getModel()` returned `null` or the `modelDriven` interceptor has not run, nothing binds, and devMode logs why. **(proposal)**
- Routes covered: `ParametersInterceptor` and its subclass `ActionMappingParametersInterceptor`, `CookieInterceptor`, `AliasInterceptor`, `JSONInterceptor`, the REST `ContentTypeInterceptor`. The last two bind by reflection and by Jackson, not through OGNL. Under the mode both take the object of the model entry as their target, in place of `peek()` in `JSONInterceptor` and the direct `getModel()` call in `ContentTypeInterceptor`.
- JSON and REST request bodies behave the same way as form parameters. Under `modelOnly`, a body sent to an action that is not `ModelDriven` binds nothing.
- The `root` parameter of `JSONInterceptor` is evaluated against the model only under `model` and `modelOnly`, so it can name the model or an object below it and nothing else.
- JSON-RPC/SMD is out of scope and stays available. It invokes annotated methods, is off by default, and is not binding.

**The write route for OGNL-based binding**

1. The existing checks on the name stay and run first: accepted and excluded patterns, `ParameterNameAware`, the name length limit.
2. Struts parses the name with its own grammar for property paths. A name outside the grammar is not bound.
3. Struts selects the model entry and takes its object as the root.
4. Struts builds the path with the OGNL builder (#780) and evaluates it with `Ognl.setValue(tree, context, root, value)`.
5. The context flags are set as today: creating missing nested objects on, method execution denied, conversion errors reported under the original parameter name. Conversion errors are copied back to the action context as today.

Grammar of a parameter name:

| Segment | Example | Built as |
|---|---|---|
| Property | `address`, `.street` | property |
| Position | `[0]` | index |
| Map key | `['home']`, `["home"]` | key |
| Key-property lookup | `(22)` after a collection property | property with a per-node accessor (#781) |

- The grammar is fixed by the framework. An application that widened the accepted-name patterns does not widen the grammar.
- The built tree is evaluated through `OgnlUtil`, with a new entry point that takes a tree, so the route does not call `Ognl.setValue` directly. **(proposal)**
- `ParameterNodeGuard` is applied to the built tree at that entry point, as it is to a parsed one today. The node type from #781 has to be one it accepts.
- The `ParameterMemberGuard` is installed under the same conditions as today. With the model as the only root and exempt by identity, it has nothing to refuse on this route, and it stays as a second check. **(proposal)**
- `SecurityMemberAccess`, the allowlist and the existing allowlist priming for the model's class hierarchy keep applying.

**Config-origin routes under `model` and `modelOnly` (proposal)**

- Static parameter: set on the action when the action declares the first property of the name, otherwise on the model. The `ModelDrivenInterceptor` Javadoc tells users today that static parameters can reach the model, so that stays possible.
- Scope interceptor: writes to the action.
- Action chaining: unchanged.
- These writers address their target object directly and no longer rely on the stack scan. They do not write through the stack at all, so the rule in section 6.3 does not apply to them.
- The copy of each static parameter that `merge` adds to the request parameters follows the request-origin rules like any other parameter. A static parameter meant for the action is therefore set once, by `StaticParametersInterceptor`, and its merged copy is not bound. Report mode would list such a copy unless the builder marks it.

**Read side under `model` and `modelOnly`**

- When the action and the model declare a property of the same name, expressions resolve the action's. This holds for templates, tags and validators.
- The model stays on the read stack, so a form redisplays what was submitted.
- **(proposal)** This is a rule in the lookup, not a reordering of the stack: when `CompoundRootAccessor` resolves a name for a read, it asks the action entry before the model entry, and every other entry in stack order. The model stays physically on top, so `peek()`, `top` and indexed stack access mean what they mean today.
- **(proposal)** In devMode a warning names each property declared by both, once per action class.

**Report mode (proposal)**

- A second setting names a target value to report against, for example `struts.parameters.bindingTarget.report=modelOnly`.
- With it set, binding behaves according to `bindingTarget`, and each parameter that the reported value would not bind is logged with the action class and the parameter name.
- A parameter that no value would bind is not reported.
- The report compares decisions, not outcomes: would the reported value select a target for this name and would the grammar accept it. Nothing is evaluated a second time, so the report has no side effects and does not cover conversion failures or missing setters.

**Session-kept models**

`ScopedModelDrivenInterceptor` keeps the model in the session when configured to. The model is then an input object that outlives the request. Nothing changes in the mechanism; the documentation states that an action must not store trusted results in such a model.

## 6. Stage two, 8.0.0

### 6.1 WW-5976: entries as wrappers

- The root holds the entries themselves. The methods returning raw objects are removed; a caller unwraps an entry and states the role it expects.
- The entry class is final and has no public accessors of its own.
- It gets a property accessor, a method accessor and a null handler, each delegating to the one registered for the wrapped object's class.
- `CompoundRootAccessor` unwraps an entry to find out whether it has a property, and applies the kind itself. See section 7 for why.
- Inside an expression, `top` and indexed stack access return entries. The value stack unwraps a result before returning it to Java code or to a template.
- Identity of an entry is the identity of the wrapped object, for `contains`, `remove` and the lookups in section 5.1. **(proposal)**
- Every framework write that goes through the stack uses a built path on a writable entry. Static parameters and the scope interceptor do not go through the stack; they set the property on the action object they already hold (section 5.2).

### 6.2 WW-5977: the default

- `bindingTarget` defaults to `modelOnly`.
- Open point, recorded on the ticket: whether `annotated` and `model` stay selectable in 8.0.0 as deprecated values, so an application can upgrade first and migrate its actions afterwards.
- WW-5972 makes `hardened` the default guard level in the same release, which refuses assignment nodes in parsed expressions.

### 6.3 The rule that carries the design

**A write made through the stack only ever starts at a writable entry, on a built path.**

In the proposed wrapper, a check inside the entry's accessor is not enough on its own. For `address.street`, the first step is a read of `address`, which a viewable entry allows, and the write then lands on the object below. So a viewable entry that is offered as the root of a write is written through. The design avoids that case by construction: a viewable entry is never the root of a write. The accessor's own refusal of a direct write stays as a second check.

[#782](https://github.com/orphan-oss/ognl/issues/782) would let an accessor recognise that case itself. It is optional and undecided.

## 7. Probe results

Run on OGNL 3.4.18 in a throwaway test, with the allowlist off and on.

| Check | Result |
|---|---|
| Wrapper with delegating accessors: write through a writable entry | binds |
| Direct write through a viewable entry | refused by the entry's accessor |
| Read through a viewable entry, method call on an entry | works |
| Missing nested object on a nested write | created, through the delegating null handler |
| String to `int` conversion, class used for conversion lookup | same as with the raw object |
| Wrapper's own fields by name | not reachable |
| Nested write through a viewable entry offered as root | **succeeds**, see section 6.3 |
| Stack scan with wrappers in the root | finds nothing: `CompoundRootAccessor` checks by reflection on the entry's class |
| `top` with wrappers in the root | returns the wrapper |
| Hand-built path on the model, nested, with creation | binds the model, leaves the action untouched |
| Hand-built path, name the model does not declare | `NoSuchPropertyException`, to be handled as "not bound" |
| Hand-built path, name with quote, bracket and brace characters | stays a plain property name, `NoSuchPropertyException` |
| Parsed `addressesById[22].street` on a `Map<Long, Address>` | creates the element, key converted to `Long` |

Also checked: no assignment expressions in the shipped templates, the showcase apps, or `findValue` calls in the test sources.

## 8. Approaches considered

**How an action declares its input object**

| Approach | Outcome |
|---|---|
| Reuse `ModelDriven` and restrict the binding root | **chosen**: parameter names, forms, URLs and validators stay as they are |
| Exactly one `@StrutsParameter` property, names prefixed | dropped: every public parameter name changes |
| New interface with a write-only target | dropped: tags and validators read from the stack, so names no longer round-trip |
| Action partially writable through `@StrutsParameter` | dropped: mixes origins on the action again |

**How role and kind are carried**

| Approach | Outcome |
|---|---|
| Label beside the object in `CompoundRoot` | **7.x**, non-breaking, but lost once the object leaves the stack |
| Wrapper entry with its own accessors | **8.0.0**, carries the information wherever the entry goes |

**How a write is kept off viewable entries**

| Approach | Outcome |
|---|---|
| The entry's accessor refuses the write | not sufficient alone, section 6.3 |
| Writes start only at a writable entry, on a built path | **chosen** |

**The key-property segment in a built path**

| Approach | Outcome |
|---|---|
| `call(name, constant)`, a method node | dropped: a method call in a restricted path |
| Per-node accessor, `.via(accessor, key)` | **chosen**, filed as #781 |

## 9. Constraints

- Tests are JUnit 4 for new classes; a test added to an existing class matches its style.
- Tests for the binding routes run with `requireAnnotations` on and with the action pushed, or they pass vacuously.
- `ValueStack`, `CompoundRoot` and the interceptors are public API. In 7.7.0 every signature that exists stays.
- Removing the raw-returning stack methods and changing a default are 8.0.0 changes and need migration notes.
- 7.x takes OGNL 3.6.0, which is API-compatible with 3.4.x. Struts 8 is planned on OGNL 4, so #780 and #781 must exist on both lines.
- Documentation changes go to the struts-site repository.

## 10. Left to the builder

- Class, method and setting names, where marked as proposals.
- How `CompoundRoot` keeps entries beside objects.
- The parser for parameter names.
- The accessor that implements key-property lookup on #781, including creation of a missing element.
- Wording of log messages.
- How the work is split into pull requests within each ticket.

## 11. Open points for the maintainer

1. The setting's name and values (section 5.2).
2. Whether `annotated` and `model` stay selectable in 8.0.0 (section 6.2).
3. When the `(22)` key-property form is deprecated. A `Map` keyed by id covers the same case today (section 7); a `Set`-typed property would have to change type.
4. Whether the OGNL upgrade to 3.6.0 gets its own dependency ticket.
5. Whether #782 is needed.
