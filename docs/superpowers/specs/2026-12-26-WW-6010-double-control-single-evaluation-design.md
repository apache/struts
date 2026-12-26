# WW-6010 Double-control tags evaluate each attribute once — design

Ticket: [WW-6010](https://issues.apache.org/jira/browse/WW-6010) · Fix version: 7.6.0

## Intent

The tags with two controls (`doubleselect`, `optiontransferselect`, `inputtransferselect`) evaluate some
attributes twice, where the same attribute on the first control is evaluated once. Each attribute should
behave as its sibling does.

Two places:

1. Dynamic attributes with a prefix (`second-`, `right-`, `input-`). WW-5117 moved the evaluation of
   dynamic attributes from the templates into `UIBean.setDynamicAttributes` and made
   `dynamic-attributes.ftl` evaluate only for the tags that ask for it (`radio`, `checkboxlist`). The
   `prefixedDynamicAttributes` macro, added by WW-5129 half a year earlier, was not changed and still
   evaluates what it is given.
2. `doubleListCssClass`, `doubleListCssStyle` and `doubleListTitle` on `doubleselect`.
   `DoubleListUIBean` evaluates them with `findString`, and `doubleselect.ftl` evaluates the result per
   item with `stack.findString`. `ListUIBean` passes `listCssClass`, `listCssStyle` and `listTitle` to
   the template as written.

## Current behaviour (run on `75eda5c8b`, simple theme, action property `foo` = `%{1 + 1}`)

| Route | `data-note="%{foo}"` | `second-data-note="%{foo}"` |
|---|---|---|
| JSP tag | `%{1 + 1}` | `2` |
| FreeMarker tag (`copyAttributes`) | `%{foo}` | `%{1 + 1}` |

## Goals

- JSP route: a prefixed dynamic attribute renders what the unprefixed one renders (`%{1 + 1}` above).
- FreeMarker and Velocity routes: a prefixed dynamic attribute renders as written, as the unprefixed one
  does (`%{foo}` above).
- `doubleListCssClass`, `doubleListCssStyle` and `doubleListTitle` are evaluated once, per item, in the
  template.

## Non-goals

- No change to `dynamic-attributes.ftl`, `radio`, `checkboxlist` or `lazyEvaluation()`.
- No change to the javatemplates plugin: it renders none of these tags, and its
  `DynamicAttributesHandler` evaluates only for the tags that ask for it.
- The html5 double-control templates do not render prefixed dynamic attributes or the second list's css
  and title attributes at all; adding that is not part of this ticket.
- No change on 6.x (the ticket's fix version is 7.6.0 only).

## Constraints

- Behaviour change on the FreeMarker and Velocity routes: `second-x="%{expr}"` was evaluated by the
  macro and is now rendered as written. It needs a Breaking changes line in the 7.6.0 Version Notes.
- Behaviour change for `doubleListCssClass="%{expr}"` (and style, title): the value is no longer
  evaluated before the template reads it as a per-item expression. Same Version Notes entry.

## Approaches

1. **Chosen — the macro prints the stored value.** `UIBean` stays the only place that evaluates on the
   JSP route, which is what WW-5117 set up for the unprefixed attributes; prefixed and unprefixed agree
   on every route. Cost: the behaviour change on the FreeMarker and Velocity routes above.
2. The macro evaluates only when the component has not. Keeps the FreeMarker and Velocity routes as they
   are, but needs the component to tell the template which route stored the value, and leaves prefixed
   and unprefixed attributes different on those routes.
3. The component leaves prefixed attributes unevaluated and the macro stays the only evaluation. The
   component would have to know each tag's prefix, and the evaluation would live in two places again.

For the second place there is one sensible way: stop the first evaluation, as `ListUIBean` does.
My call, not discussed: the values are passed as written (no `stripExpression`), to match
`listCssClass`, `listCssStyle` and `listTitle` exactly. The alternative is `stripExpression`, as
`doubleListValue` uses, which would keep `doubleListCssClass="%{cssClass}"` working as a per-item
expression.

## Design

- `template/simple/prefixed-dynamic-attributes.ftl`: a string value is printed as stored; the
  `struts.translateVariables` call goes. A non-string value keeps `?string`.
- `template/html5/prefixed-dynamic-attributes.ftl`: the same change, so the two copies stay in step
  (no html5 template includes it today).
- `DoubleListUIBean.evaluateExtraParams`: `doubleListCssClass`, `doubleListCssStyle` and
  `doubleListTitle` are added as written.
- `doubleselect.ftl` is not changed.

## Tests

- The ticket's example, verbatim: `data-note="%{note}"` and `second-data-note="%{note}"` on
  `doubleselect`, where the property holds `%{1 + 1}`; both render the property's text.
- The same pair for `right-` on `optiontransferselect` and `input-` on `inputtransferselect`.
- FreeMarker route (component filled through `copyAttributes`): both attributes render as written.
- `doubleListCssClass`, `doubleListCssStyle`, `doubleListTitle` naming a property of the second list's
  items render that property's value for each option; a property whose value is itself an expression is
  rendered as text.
- The existing fixtures `DoubleSelect-5.txt`, `optiontransferselect-8.txt` and
  `inputtransferselect-2.txt` (literal values) stay unchanged.

Every assertion compares the exact rendered text of the attribute. None asserts only that a value is
absent, so a test cannot pass because the attribute is missing or empty. Each test of a value that must
stay text has a positive control beside it: the unprefixed sibling for the dynamic attributes, and an
attribute naming a plain item property for the second list's css and title.

The FreeMarker-route test expects the text as written (`%{note}`), not the property's value.

Tests go into the existing JUnit 3 tag test classes and follow their style.

## Left to the builder

- Whether the FreeMarker-route test lives in `DoubleSelectTest` or next to `TagModelTest`.
- Which fixture classes carry the css and title properties for the second list.
