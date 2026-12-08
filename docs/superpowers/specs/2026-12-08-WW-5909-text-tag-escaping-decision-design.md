# WW-5909 escaping default of the text tag — decision and design

Ticket: [WW-5909](https://issues.apache.org/jira/browse/WW-5909) (spike) · Fix version: 7.6.0

## Intent

`<s:text>` writes its message unescaped by default (`escapeHtml = false`), while THREAT_MODEL §8.8 says
tags escape what they render unless an attribute opts out. The spike decides which side moves.

## Decision

- **The message from the resource bundle is the application's own markup**; its safety is the
  developer's responsibility. The `escapeHtml` default of `<s:text>` stays `false`.
- **`<s:param>` values handed to `<s:text>` are values the tag renders**, so the framework offers to
  escape them: opt-in in 7.6.0 behind a global setting and a per-tag attribute.
- **The fallback key** (written when no message matches) comes from the template's `name` attribute:
  application responsibility, recorded in §11a.
- The param-escaping default is `false` in 7.x and flips to `true` in 8.0.0 (separate follow-up ticket).

## Goals

- An application can escape every `<s:text>` param globally, or per tag, without touching its bundles.
- Bundle markup keeps rendering; numeric/date `MessageFormat` arguments keep formatting.
- A custom `TagEscaper` can treat a text param differently from a text message.
- THREAT_MODEL §8.8 / §11a describe `<s:text>` as it behaves.

## Non-goals

- No change to `Param`: it keeps handing its raw value to the parent.
- No param escaping in other parents (`bean`, `url`/`a`, `include`, `action`, `component`, ...): each
  parent owns the scope its params land in, and for most of them HTML escaping would be wrong.
- No change to the default of `escapeHtml` or to `getText(...)` called outside the tag.

## Approaches

Decision level (chosen in conversation):

1. Documentation only — §8.8 carve-out covering message and params. Rejected: it would exempt
   request data passed as a param, the exact case §8.8 is meant to cover.
2. Escape params by default in 7.6.0. Rejected for a minor: visible change for apps passing markup
   through params.
3. **Chosen — param escaping behind a global setting, default off**, mirroring `struts.ui.escapeHtmlBody`.

TagEscaper level:

- **(a) Chosen — new `EscapeConfig` field** `EscapeTarget target` (`VALUE`, `PARAM`); the origin stays
  the parent tag (`TEXT`), so "in scope of the parent" is literal and new parents need no new enum values.
- (b) New `TagOrigin.TEXT_PARAM`. Rejected: conflates which tag with which part, one constant per pair.

## Design

- `EscapeTarget` enum in `org.apache.struts2.components.escape`: `VALUE`, `PARAM`.
- `EscapeConfig`: new `target` field, builder method `target(EscapeTarget)`, default `VALUE`; included
  in `equals`/`hashCode`/`toString`. `Property` and `Text` message escaping are unchanged (`VALUE`).
  `TagEscaper` shipped in unreleased 7.6.0, so this is a free addition.
- New constant `StrutsConstants.STRUTS_UI_ESCAPE_HTML_PARAMS = "struts.ui.escapeHtmlParams"`, commented
  example in `default.properties` next to `struts.ui.escapeHtmlBody` (a key without its constant twin
  is inert — add both).
- `Text`: field `escapeHtmlParams` injected from the constant (`required = false`), plus a
  `@StrutsTagAttribute` setter that overrides it. In `end()`, before `TextProviderHelper.getText`, each
  param other than `null`, `Number`, `Date` and `Calendar` is passed through (as `toString()`)
  `tagEscaper.escape(EscapeConfig.builder(TagOrigin.TEXT).target(EscapeTarget.PARAM).html(true).build(), ...)`;
  numbers, dates and `null` pass through untouched so `MessageFormat` number/date elements keep working
  (widened from "only `CharSequence`" after the final review: an object or collection param would
  otherwise reach the page unescaped through its `toString()`). Skipped when the whole message is
  already HTML- or XML-escaped (`escapeHtml` / `escapeXml`), to avoid double escaping.
- `TextTag` (JSP): holds the attribute as `Boolean` (null by default) and passes it to the component
  only when set, so the global setting is not overwritten (the WW-5907 trap); reset in
  `clearTagStateForTagPoolingServers()`.
- Docs: `Text` Javadoc and attribute description; THREAT_MODEL §8.8 (bundle message is application
  markup, param escaping opt-in), §11a (fallback key), §13 table row; Version Notes 7.6.0 line for the
  new setting/attribute.

## Tests (JUnit style of the existing `TextTagTest` / `TextTest`)

- Global setting on, no attribute: an `<script>` param is escaped, bundle markup is not.
- Attribute `false` overrides global `true`, and vice versa.
- Numeric param with `{0,number}` still formats.
- `escapeHtml="true"` + param escaping on: no double escaping.
- Custom `TagEscaper` receives `target == PARAM` with origin `TEXT`.
- Tag pooling: attribute reset between uses.

## Follow-up tickets

1. [WW-5911](https://issues.apache.org/jira/browse/WW-5911) — implementation of the design above, 7.6.0.
2. [WW-5912](https://issues.apache.org/jira/browse/WW-5912) — flip the param-escaping default to `true`, 8.0.0.

## Left to the builder

Exact Javadoc wording, test class placement, whether `Text` keeps a precomputed `EscapeConfig` for params.
