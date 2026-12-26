# WW-6011 Chain result and action tag check the action name they compute — design

Ticket: [WW-6011](https://issues.apache.org/jira/browse/WW-6011) · Fix version: 7.6.0

## Intent

A chain result and the action tag can take the name of their target from an expression. When the target is a
wildcard action, the text the wildcard matched is substituted into the target's configuration
(`ActionConfigMatcher.convert`: class name, method name, package name, result names, result parameters,
exception mappings), and the results parse their parameters for expressions. So text that came out of one
evaluation is read as an expression again.

A name taken from a URL does not have this problem: the action mapper checks it against
`struts.allowed.action.names` (default `[a-zA-Z0-9._!/\-]*`) before any wildcard is matched, and the
namespace against `struts.allowed.namespace.names`. The chain result and the action tag pass their name
straight to `ActionProxyFactory.createActionProxy`.

The fix gives a computed target name the same check a URL name gets.

## Goals

- A chain result refuses a target whose action name does not match `struts.allowed.action.names`, or whose
  namespace does not match `struts.allowed.namespace.names`. The target is not looked up and not run.
- The action tag does the same.
- An application that widens either setting widens it for these two as well.
- A wildcard-matched text containing `$` or `\` no longer fails in `AbstractMatcher.convertParam`.

## Non-goals

- The method name is not checked: it is not wildcard-matched text and the allowed-methods check applies.
- `DefaultActionMapper` and `RestfulActionMapper` keep their own patterns and their fallback to the default
  action; they are not moved onto the new bean here.
- The forward result is unchanged: it accepts only a static target and the matcher does not substitute into it.
- No change to how the matched text is substituted or parsed in the target.
- No change on 6.x.

## Anti-goals

- Falling back to the default action on a refused name. A URL can fall back; a chain that silently runs
  another action hides the configuration error.

## Constraints

- Every name is checked, also one written without an expression. A static chain or tag target with a
  character outside the pattern stops working until `struts.allowed.action.names` is widened.
- `ActionChainResult` and `ActionComponent` get a new required collaborator, injected by the container only:
  no default instance and no null guard. Tests that build either by hand set it through the setter.
- Public wording, in code, tests, commits and the PR, describes the change as the ticket does.

## Approaches

1. **Chosen — a shared checker bean.** One container bean holds the two patterns; the chain result and the
   action tag ask it before `createActionProxy`. Independent of the action mapper in use, so it behaves the
   same under the REST plugin. Cost: `DefaultActionMapper` keeps its own copy of the patterns for now.
2. A new method on `ActionMapper`. Reuses the mapper's patterns, but every custom mapper needs a default, and
   a default that allows everything leaves the chain unchecked under it.
3. The check inside the proxy factory. Covers every caller, but also changes the dispatcher path, the forward
   result and the test-support classes in one step.

Rejected earlier: keeping the matched text out of the later parsing instead of refusing the name. After the
substitution it is an ordinary string, and it would cover only parsed parameters, not the class and method
name the same text is substituted into.

## Design

- New interface `org.apache.struts2.dispatcher.mapper.ActionNameChecker` with
  `boolean isAllowedActionName(String name)` and `boolean isAllowedNamespace(String namespace)`.
- Default implementation `StrutsActionNameChecker`, a singleton, with both patterns injected from
  `struts.allowed.action.names` and `struts.allowed.namespace.names` (`required = false`, same defaults as
  `DefaultActionMapper`).
- Wiring as for `ContextPathProvider`: a `<bean>` in `struts-beans.xml` named `struts`, a
  `StrutsConstants` key `struts.actionNameChecker`, and an `alias` line in `StrutsBeanSelectionProvider`.
- `ActionChainResult.execute`: after the namespace and the action name are evaluated, and before the chain
  history is touched, a refused name or namespace throws a `StrutsException` that names the setting. The
  refused text is written to the message with its whitespace normalised.
- `ActionComponent.executeAction`: the same check on the name and namespace it is about to pass to
  `createActionProxy`, inside the existing `try`. A refused name is therefore handled as any failing action
  is: logged, and thrown only when the tag sets `rethrowException`. A tag with no namespace keeps passing the
  current one.
- `AbstractMatcher.convertParam`: the matched text goes through `Matcher.quoteReplacement`.

My calls, not discussed: the interface name and package; the constant name; the tag following its existing
error handling instead of always failing the request.

## Behaviour differences (for the 7.6.0 Version Notes)

- The chain result and the action tag refuse an action name or namespace that does not match
  `struts.allowed.action.names` / `struts.allowed.namespace.names`.
- `ActionChainResult` and the `ActionComponent` need an `ActionNameChecker` injected by the container.

## Tests

- The ticket's example, verbatim: `source` chains to `item-${kind}`, `item-*` has the result
  `/pages/item-{1}.jsp`. With `kind` holding `%{1 + 1}` the chain fails with a `StrutsException` and the
  target does not run. Control beside it: `kind` holding `books` runs the target with the location
  `/pages/item-books.jsp`.
- The same pair for the action tag (`name="item-%{kind}"`). This route was read, not run, before the design;
  the failing test is its first run.
- A chain whose namespace evaluates to text outside the namespace pattern is refused; a control namespace runs.
- A static chain target with a space in its name is refused.
- `StrutsActionNameChecker`: the defaults, and a widened pattern accepting a name the default refuses.
- `AbstractMatcher.convertParam` with a matched text holding `$1` and `\`: the text is inserted as it is.

New test classes are JUnit 4; a test added to an existing class follows that class. New test configuration
files are named `struts-<topic>.xml`.

## Follow-ups (not in this change)

- struts-site: `action-mapper.md` documents the two settings for the mapper only; the chain result and
  action tag pages should say they apply there too.
- Moving `DefaultActionMapper` and `RestfulActionMapper` onto `ActionNameChecker`.

## Left to the builder

- The exact exception messages.
- Which existing tests need the setter call after the new collaborator is added.
