# WW-5888 Align form field handling between the multipart parsers — design

Ticket: [WW-5888](https://issues.apache.org/jira/browse/WW-5888) · Fix versions: 7.6.0, 6.14.0

## Intent

`jakarta` and `jakarta-stream` must treat normal (non-file) form fields identically on each
maintenance line, so the File Upload page can describe one behaviour: one length limit, one
charset, `-1` meaning no limit, one result for a rejected field.

## Goals / non-goals

- Goals: the ticket's items 1, 3, 4, 5 and 6 on 7.x; items 3 and 4 on 6.x; one test per item in
  `AbstractMultiPartRequestTest` so it runs against both parsers.
- Non-goal: changing the unit of `struts.multipart.maxStringLength` on 6.x. It stays **bytes**
  there (decided — no behaviour change on a maintenance line); 7.x counts **characters** since WW-5874.
- Non-goal: ticket item 2 — already shipped on 6.x by #2204 (`32c995efa`).
- Anti-goal: a fix that leaves two counting implementations to drift apart again.

## Approaches

- **A. One shared bounded reader (picked).** Move `JakartaStreamMultiPartRequest#readStream` into
  `AbstractMultiPartRequest`, add a charset argument, and have both 7.x parsers read form fields
  through it. Fixes items 1, 3, 4 in one place; `jakarta` holds at most the limit in memory while
  still counting characters.
- B. Spot fixes. Smallest diff, but `jakarta` keeps decoding the whole field before checking it
  (item 1 dropped) and two counting paths remain.
- Rejected: FileUpload's per-part size cap — fails the whole request instead of dropping one field
  with an error, and counts bytes.

Item 1 as literally written ("compare the size first") would make 7.x `jakarta` count bytes
again, contradicting item 6; approach A meets its intent (no unbounded decode) instead.

## 7.x design (`main`, 7.6.0)

`AbstractMultiPartRequest`
- `protected long readFormField(InputStream, Charset, StringBuilder result, long maxLength)` —
  today's `readStream` body with the `Reader` built from the given charset; keeps at most
  `maxLength` chars, reads to the end, returns the total character count. Closes the stream.
- `-1`: one rule for "no limit". `exceedsMaxStringLength(String, long)` only rejects when
  `maxStringLength != null && maxStringLength >= 0`; the cap passed to `readFormField` is
  `Long.MAX_VALUE` in the same cases (small private helper).

`JakartaMultiPartRequest#processNormalFormField(DiskFileItem, Charset)` — same signature.
- Reads `item.getInputStream()` through `readFormField` with the given charset instead of
  `item.getString(charset)`.
- `parameters.computeIfAbsent` moves after the length check, so a rejected field yields `null`
  from `getParameterValues` (item 5). The `getSize() == 0` branch goes; an empty stream yields `""`.

`JakartaStreamMultiPartRequest`
- `processUpload` already computes `readCharsetEncoding(request)`; store it in a private field
  next to `fileCount`/`parameterCount` and use it in `processFileItemAsFormField`, whose
  signature stays unchanged (item 4). *My call* — avoids breaking subclass overrides.
- Private `readStream` removed in favour of the shared method.

## 6.x design (`support/struts-6-x-x`, 6.14.0)

- `-1`: same `>= 0` guard in `AbstractMultiPartRequest#exceedsMaxStringLength`, and the stream
  parser's `readFormField` cap becomes `Long.MAX_VALUE` for a negative value.
- Charset: `JakartaStreamMultiPartRequest#processFileItemStreamAsFormField` decodes with
  `request.getCharacterEncoding()`, falling back to `defaultEncoding`, instead of
  `ByteArrayOutputStream#toString()` (platform default). *My call:* `jakarta` on 6.x is left as is —
  its null-encoding path (`item.getString()`, WW-633) honours a per-part charset; in practice
  `Dispatcher` sets the request encoding, so both resolve the same charset.
- Item 5 already holds on 6.x (both return `null`) — add the test only.
- Reading and the byte-based limit are unchanged.

## Tests (both lines, `AbstractMultiPartRequestTest`, JUnit 4 as the file already is)

One per item: oversized field rejected without full decode (7.x: limit in chars with multi-byte
input accepted when chars ≤ limit < bytes); `-1` accepts a long field; ISO-8859-2 field bound
correctly; rejected field → `getParameterValues` is `null`.

## Documentation

struts-site PR, File Upload page, "Normal Field Size Limit": applies to both parsers; `-1`
disables it; counted in characters on 7.x and bytes on 6.x.

7.6.0 Version Notes line owed on merge: rejected form field now returns `null` instead of an empty
array from `jakarta`; `-1` now disables the limit instead of rejecting every field.

## Left to the builder

Helper names, exact test fixtures, whether the 6.x fix is a cherry-pick plus adjustments or a
fresh commit.
