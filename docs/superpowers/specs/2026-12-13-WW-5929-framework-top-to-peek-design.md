# Framework code stops evaluating `top` — Design

Date: 2026-12-13 · Status: draft for approval · Ticket: WW-5929 (to be filed) · Fix version: 7.7.0

## Intent

Struts' own tags, templates and interceptors read the object on top of the value stack by evaluating the
OGNL expression `"top"` (`stack.findValue("top")`, `stack.findString("top")`, or by defaulting an attribute to the
string `"top"` and evaluating it later). The value is already available as a plain Java call, `ValueStack.peek()`.
Going through OGNL means building and evaluating an expression the framework doesn't need, and it keeps the
framework depending on the `top` keyword, which is an odd feature: it shadows a real `getTop()` on an action.

The goal is for the framework's own code to read the top of the stack without evaluating any OGNL. Applications
see no change.

## Goals

- No framework call site evaluates `"top"` through OGNL. The exception is `ListUIBean` still *passing* `"top"` as a
  template parameter, for custom themes (see below).
- Rendered output is unchanged, including locale-aware String conversion of dates and numbers.

## Non-goals

- Removing or deprecating the `top` keyword for applications. `CompoundRootAccessor:158` and
  `OgnlUtil.getRealTarget:343` stay as they are, and so do `value="top"` in application JSPs and FTL, and the
  `[0]`/`[n]` stack cuts.
- Changing the Javadoc examples that teach application authors `value="top"`.

## Anti-goals

- Any change in rendered HTML, including how dates and numbers are formatted in option labels.
- Breaking custom themes that read `attributes.listKey` / `attributes.listValue` without a default branch.

## Approaches considered

- **A. Explicit API on `ValueStack` (chosen).** Callers use `peek()` for values and a new `peekString()` for
  strings. The framework stops building the expression at all.
- **B. Shortcut inside `findValue`** for the exact expression `"top"`. One change, no template changes, but it is a
  string compare where the expression gets evaluated, the string API stays, and it changes behaviour for
  applications (expression overrides, `throwExceptionOnFailure` handling). Rejected.

## Design

### New API

`ValueStack`:

```java
default String peekString() {
    return findString("top");
}
```

The `default` keeps third-party `ValueStack` implementations compiling and behaving as before.
`OgnlValueStack` overrides it: it takes `peek()`, returns `null` for `null`, and returns a `String` as is.
Anything else it converts to `String` with the stack's own `TypeConverter`, the same converter (and context, so the
same locale) that `findString("top")` ends up in today. No OGNL expression is parsed or evaluated.

`peekString()` must return the same value as `findString("top")` for every value type: `String`, numbers, `Date`
and its `java.sql` subtypes, arrays, collections, an object with an app-registered class converter, `null`, and a
value whose conversion fails. A parity test pins this. Where conversion fails, `peekString()` does whatever
`findString("top")` does today, as observed by that test.

### Call sites

| Where | Today | After |
|---|---|---|
| `Set:95` | `findValue("top")` | `getStack().peek()` |
| `IteratorComponent:272` | `value = "top"` then `findValue(value)` | `peek()` when no value/begin/end |
| `Property:145` | `value = "top"`, evaluated as String | `peekString()` when `value == null` |
| `SortIteratorTag:126` | `findValue(requireNonNullElse(sourceAttr, "top"))` | `peek()` when `sourceAttr == null` |
| `SubsetIteratorTag:210` | `findValue("top")` | `peek()` |
| `StrutsConversionErrorInterceptor:81` | push, `findString("top")`, pop | push, `peekString()`, pop |
| 10 core `.ftl` list-tag templates (`simple`, `html5`) + config-browser `tigris-macros.ftl` | `stack.findValue('top')` / `stack.findString('top')` | `stack.peek()` / `stack.peekString()` |
| javatemplates `CheckboxListHandler`, `RadioHandler`, `SelectHandler` | `findValue(listKey != null ? listKey : "top")` | `peek()` / `peekString()` when the key is unset or `"top"` |
| showcase `UITagExample:138` | `findValue("top")` | `peek()` |

### `ListUIBean`'s `"top"` default

`ListUIBean:113/127` keeps passing `listKey="top"` / `listValue="top"` in 7.x, so custom themes that evaluate
`attributes.listKey` unconditionally keep working. Core templates and javatemplates treat the value `'top'` as
"not set" and take the `peek` branch (`<#if attributes.listKey?? && attributes.listKey != 'top'>`). An
application that writes `listKey="top"` explicitly gets the same object either way.

Dropping the default parameter is a template-contract change for 8.0.0 and gets its own removal ticket.

### Empty stack

`peek()` throws on an empty `CompoundRoot`, while `findValue("top")` returns `null`. All the call sites above run
during a request or inside an iteration, where the stack is never empty. That is the builder's to confirm per
site. If any site can run with an empty stack, it guards with `isEmpty()`, and that site's tests cover it.

## Testing

- **Parity:** `peekString()` vs `findString("top")` across the value types listed above, in a non-default locale.
- **Regression:** the existing rendering tests for `select`, `checkboxlist`, `radio`, `combobox`, `doubleselect`,
  `optiontransferselect`, `iterator`, `property`, `set`, `sort`, `subset` stay green with unchanged expected
  output.
- **Proof that `top` is no longer evaluated:** with `setExprOverrides(Map.of("top", <other expr>))` on the stack,
  `findValue("top")` would answer differently from `peek()`. Rendering a list tag under that override must still use
  the iterated element. (Builder's call on which tags get this test; at least `select` in both themes and one
  javatemplates handler.)
- New test classes are JUnit 4; additions to existing classes match their style.

## Left to the builder

- Exact Javadoc for `peekString()` (no member `@since`).
- Whether `OgnlValueStack.peekString()` reaches the converter through the context or through an injected
  `TypeConverter`, as long as the parity test holds.
- Version notes: no Breaking changes line is expected. Add a New features line for `ValueStack.peekString()` on the
  7.7.0 page if it is judged user-facing.
