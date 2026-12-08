# WW-5907 JSP submit tag honours `struts.ui.escapeHtmlBody` — design

Ticket: [WW-5907](https://issues.apache.org/jira/browse/WW-5907) · Fix versions: 7.6.0, 6.14.0

## Intent

`struts.ui.escapeHtmlBody` is injected into every component, but a JSP `<s:submit>` overwrites it with
`false` in `SubmitTag.populateParams()` because the tag keeps the attribute as a primitive `boolean`.
The global setting should apply unless the tag sets the attribute itself, as `AnchorTag` already does.
The FreeMarker `<@s.submit>` is not affected.

## Goals

- `struts.ui.escapeHtmlBody=true` and no attribute: the JSP submit body is escaped.
- An explicit `escapeHtmlBody="false"` on the tag still overrides the global setting.
- `clearTagStateForTagPoolingServers()` resets the attribute.

## Non-goals

- No change to `Submit`, `Component`, the templates or the TLD.
- No change to other tags (audit of other `boolean`-held tag attributes is out of scope).

## Constraints

- The public `SubmitTag.setEscapeHtmlBody(boolean)` setter keeps its signature, so the generated TLD and
  existing callers are unchanged.
- Same bug and same code on `main` and `support/struts-6-x-x`: two PRs, identical change.

## Approaches

1. **Chosen — `protected Boolean escapeHtmlBody` (null by default)**, passed to the component only when
   non-null. Mirrors `AnchorTag`. Cost: a source-level change for third-party subclasses reading the
   protected field as a primitive (possible NPE on unboxing); none exist in the repo.
2. Keep `boolean` and add a separate "was set" field. Fully compatible, but two fields for one value and
   inconsistent with `AnchorTag`.

## Design

- `SubmitTag`: field becomes `protected Boolean escapeHtmlBody;` the setter stays
  `setEscapeHtmlBody(boolean)`; `populateParams()` calls `submit.setEscapeHtmlBody(escapeHtmlBody)` only
  when the field is non-null; `clearTagStateForTagPoolingServers()` sets it to `null`.
- Tests in `SubmitTest` (JUnit 3 style, `AbstractUITagTest`), modelled on
  `AnchorTest.testInjectEscapeHtmlBodyFlag` / `testTagAttributeTakesPrecedenceOverInjectEscapeHtmlBodyFlag`
  with `struts-escape-body.xml`:
  - global `true`, no attribute → `component.escapeHtmlBody()` is `true`
  - global `true`, attribute `false` → `false`
  - pooled-tag reset clears the attribute
- Version Notes (7.6.0 and 6.14.0 draft pages, added when each PR merges): applications with
  `struts.ui.escapeHtmlBody=true` and markup in JSP submit bodies will now see it escaped; subclasses of
  `SubmitTag` reading the protected `escapeHtmlBody` field must handle `Boolean`.

## Left to the builder

- Whether the reset test drives a real pooled-tag cycle or asserts the field directly.
