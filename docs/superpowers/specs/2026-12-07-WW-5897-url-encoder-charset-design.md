# WW-5897 Resolve the URL encoding charset once; WebJar segments always UTF-8

Follow-up to WW-5895 (#2209). Fix version 7.6.0.

## Intent

`StrutsUrlEncoder` handles `struts.i18n.encoding` in two inconsistent ways. When the name isn't supported, `encode` /
`encodePathSegment` log a warning and return their input unencoded. `encodeFragment` / `encodeUrl` fall back to
UTF-8 but resolve the charset, and log a warning, on every call. No method should ever return its input unencoded
because of the encoding name, and a bad name should be reported once.

Under the default UTF-8 there is no visible change.

## Goals

- Resolve the charset once, in `setEncoding`: one warning and a UTF-8 fallback when the name is unsupported or illegal.
- `encode(String)`, `encodeFragment` and `encodeUrl` use the resolved charset. This also fixes query strings
  (`StrutsQueryStringBuilder` calls `encode(String)`), which today come out unencoded under an unsupported name.
- `encode(String, String)`: when the caller-supplied name is unsupported, log a warning and encode with the resolved
  default charset instead of returning the input.
- WebJar path segments are always encoded as UTF-8, whatever `struts.i18n.encoding` is set to.

## Non-goals

- No change to the encoding rules themselves (which characters each method encodes). WW-5895 settled those: the
  anchor uses fragment rules and path segments keep the WW-5866 `URLEncoder` rules.
- No change to the charset that query strings use. They keep following `struts.i18n.encoding`.

## Approaches (WebJar segment charset)

- **A. Always UTF-8. Chosen.** Servlet containers decode request paths as UTF-8, so a non-ASCII WebJar file name
  resolves only if it is encoded as UTF-8. This is also how WW-5866 behaved before WW-5895.
- **B. Follow `struts.i18n.encoding`.** One rule everywhere, but on a non-UTF-8 app a non-ASCII WebJar file name would
  produce a URL that returns 404. Rejected.

## Design

- `StrutsUrlEncoder` keeps a `Charset` field, defaulting to UTF-8. `setEncoding` resolves the configured name with
  `Charset.forName`, catching `IllegalArgumentException`, which covers both illegal and unsupported names. On failure
  it logs one warning and keeps UTF-8. An empty name keeps UTF-8, as it does today.
- `encode(String)` becomes `URLEncoder.encode(input, charset)`. `encodeFragment` / `encodeUrl` pass the field. The
  per-call `charset()` helper is removed.
- `encode(String, String)` resolves the given name. When that fails, it logs a warning and uses the field.
- `UrlEncoder.encodePathSegment` (the interface default) becomes
  `encode(input, StandardCharsets.UTF_8.name()).replace("+", "%20")`, and its Javadoc says it always encodes as
  UTF-8. Every `UrlEncoder` implementation inherits this, so `StrutsWebJarUrlProvider` needs no change.

## Tests (the ticket's literal cases first)

- Unsupported `struts.i18n.encoding`: `encode`, `encodePathSegment`, `encodeFragment` and `encodeUrl` all return
  encoded output, and the warning is logged once.
- A WebJar path containing `;` and a space is encoded the same way under UTF-8 and under an unsupported encoding name.
- A supported non-UTF-8 encoding (e.g. ISO-8859-2) with a non-ASCII input: `encodePathSegment` emits the UTF-8 bytes,
  while `encode` emits the configured charset's bytes.
- `encode(input, "no-such-charset")` returns encoded output.

## Left to the builder

- How to assert "logged once": no shared log-capture helper was found in `core/src/test`. A Log4j2 test appender
  scoped to the test is fine.
- Match the style of the existing `StrutsUrlEncoderTest` / `StrutsWebJarUrlProviderTest` (JUnit 3 or 4, whichever the
  file already uses).
