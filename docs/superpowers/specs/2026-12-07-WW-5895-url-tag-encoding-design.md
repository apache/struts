# WW-5895 URL tag: encode `value` and `anchor` — design

Ticket: [WW-5895](https://issues.apache.org/jira/browse/WW-5895) · Fix version 7.6.0 · Component: Core Tags

## Intent

`s:url` must return a well-formed URL whatever its `value` and `anchor` attributes contain. Today only nested
parameters are encoded (`ServletUrlRenderer.renderUrl`). This is URL encoding, not HTML escaping: the result is
often stored with `var` and escaped later by another tag, so HTML escaping here would escape twice.

## Goals

- `anchor` is encoded with fragment rules.
- `value` has only characters that are never valid in a URL encoded; everything else is left alone.
- Encoding lives on the replaceable `UrlEncoder` bean so applications keep control of it.
- `StrutsWebJarUrlProvider` uses the same bean instead of its private helper.

## Non-goals

- The other `UrlHelper.buildUrl` callers (form action, `Component.determineActionURL`, `URLBean`, `StrutsUtil`).
- The `UrlRenderer` / `UrlProvider` abstraction.
- HTML escaping.

## Anti-goals

- Breaking hash-routed SPA anchors (`anchor="/users/1"`).
- Double-encoding already-encoded input (`a%20b` → `a%2520b`).
- Changing output for values that are already valid URLs.

## Approaches

1. **Encoding on the `UrlEncoder` bean, applied in `ServletUrlRenderer` (chosen).** Matches the ticket's
   proposed shape, keeps the change scoped to `s:url`, and a replaced bean controls the encoding.
2. Encoding inside `DefaultUrlHelper.buildUrl` — rejected: silently widens scope to four other callers.
3. A static utility — rejected: bypasses the replaceable bean, which the ticket explicitly wants.

Anchor rule options considered: strict path-segment encoding (encodes `/`, `?`, `%`) versus RFC 3986 fragment
rules. Łukasz chose **fragment rules** so hash routes and pre-encoded anchors survive.

## Design

### `org.apache.struts2.url.UrlEncoder`

Three new `default` methods; `encodeFragment` and `encodeUrl` are overridden in `StrutsUrlEncoder`. All use `%20` for a space (never `+`) and the
configured encoding (`struts.i18n.encoding`, default UTF-8) for non-ASCII. Default bodies give existing
third-party implementations the Struts behaviour, so they keep compiling and working.

- `encodePathSegment(String)` — the encoding WW-5866 shipped, moved onto the bean: `encode(input)` with `+`
  replaced by `%20`. Everything but `A-Z a-z 0-9 - . _ *` is encoded, including `/`, `?`, `%` and `;` (an
  unencoded `;` would become a servlet path parameter). Used by WebJars; the merged
  `StrutsWebJarUrlProviderTest` expectations pin it. Implemented once as a default method — it only calls the
  abstract `encode(String)`, so `StrutsUrlEncoder` does not override it. (Changed from a `pchar` rule during
  planning: `pchar` keeps `;` and the sub-delims and would break the WW-5866 tests.)
- `encodeFragment(String)` — percent-encodes everything outside RFC 3986 fragment characters
  (`pchar / "/" / "?"`). A `%` followed by two hex digits is kept; a lone `%` becomes `%25`.
- `encodeUrl(String)` — percent-encodes only characters never valid in a URL: space, `"`, `<`, `>`, backtick,
  `{ } | \ ^`, control characters, and non-ASCII. `%` and all reserved characters stay.

### `ServletUrlRenderer.renderUrl`

- `value`: passed through `encodeUrl` after the existing `?` strip, before `urlHelper.buildUrl`.
- `anchor`: the evaluated anchor is passed through `encodeFragment` before being appended after `#`.
- The `action` and current-action branches are otherwise unchanged.
- `UrlEncoder` is injected via a new `@Inject` setter.

### `StrutsWebJarUrlProvider`

`encodeSegments` maps each segment through `UrlEncoder.encodePathSegment`; the private `URLEncoder` call and
`+`→`%20` replace go. Note: encoding now follows `struts.i18n.encoding` instead of hard-coded UTF-8.
Tests that build the provider with `new` inject a `StrutsUrlEncoder` (no null guard in production code).

## Tests

Ticket cases, verbatim:

- `value` and `anchor` with `a b"x`, written directly and stored with `var`.
- `https://example.org/a%20b/c;x=1/d.html` as `value` comes out unchanged.
- `anchor` combined with `action` and with nested parameters.
- Existing `URLTagTest` expectations stay as they are.

Additional:

- `anchor="/users/1"` and `anchor="a%20b"` are unchanged.
- Unit tests for each new `StrutsUrlEncoder` method, including a lone `%` and non-ASCII input.
- Existing WebJar tests still pass.

## Compatibility

Output changes for templates passing raw spaces, quotes or other invalid characters in `value` or `anchor`.
One Breaking-changes line goes on the 7.6.0 Version Notes draft page once the PR merges.

## Left to the builder

- Exact character tables and their implementation (lookup table vs. `BitSet`).
- Test style: match `URLTagTest` and the existing `StrutsUrlEncoder` test.
