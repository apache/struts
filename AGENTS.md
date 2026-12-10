# AI Agents in Apache Struts

This file is for AI agents in two roles: helping a security researcher evaluate and report a potential vulnerability, and helping a contributor
prepare a pull request. The rules below apply in whichever role you are in; the workflows are under their own headings.

[`SECURITY.md`](SECURITY.md) is the source of truth for the Apache Struts vulnerability reporting process. **Read it first and follow it.**
The vulnerability workflow below is a short LLM-facing wrapper around that policy; it does not replace it.

## Workflow: Evaluating a Potential Vulnerability

Before drafting any report, opening an issue, posting publicly, or reaching a security conclusion:

1. **Pre-reporting checks** — complete every step in [`SECURITY.md` § Before Reporting](SECURITY.md#before-reporting):
   - read the Struts security policy,
   - read the Struts security guidelines,
   - check previously disclosed vulnerabilities and Security Bulletins.
2. **Assess** the finding against the questions in [`SECURITY.md` § Assessment](SECURITY.md#assessment), and route it through the disposition guide in
   [`THREAT_MODEL.md`](THREAT_MODEL.md) (scope, trust boundaries, in-model security properties, and the known-non-findings list). If the answers do not still
   point to a likely new framework vulnerability, stop and explain — do not draft a new report.
3. **Report privately** to `security@struts.apache.org` following [`SECURITY.md` § Private Report Requirements](SECURITY.md#private-report-requirements) and
   [§ Report Quality Rules](SECURITY.md#report-quality-rules).

Do not open a public GitHub issue, Jira issue, pull request, mailing list thread, or discussion for a suspected vulnerability before private triage.

## Workflow: Before Opening a Pull Request

Before pushing a branch or opening a pull request, unless every changed file is Markdown or plain text (a comment-only edit to a source, template, or
message-bundle file still counts as code):

1. **Review the branch against [`GOOD_PRACTICES.md`](GOOD_PRACTICES.md)** and fix what belongs in this pull request; wider improvements go in a
   "Suggested follow-ups" section of the PR description. Do this first, so the security review sees the final diff.
2. **Read [`SECURITY.md`](SECURITY.md)** — the control test, and [§ Threat Model › When to read it](SECURITY.md#when-to-read-it), which says whether this diff
   needs [`THREAT_MODEL.md`](THREAT_MODEL.md) and which of its sections.
3. **Review the final branch diff for security issues**, with whatever security-review tool your environment provides, and judge each candidate finding
   against the control test — in particular, whether the diff weakens a `THREAT_MODEL.md` §8 property or a documented limit
   (`VALID: control-not-enforced` in §13). A candidate finding is a reason to read the threat model sections step 2 skipped.
   When in doubt, treat it as security-sensitive.
4. **Stop before pushing if the diff fixes, describes, or hints at a suspected vulnerability, or the review turns up one in existing code.** Push nothing
   and open no pull request; tell the contributor to report it privately to `security@struts.apache.org` per
   [`SECURITY.md`](SECURITY.md#do-not-disclose-through-a-pull-request-commit-or-issue). A pushed branch or public pull request is already a disclosure.
   If the diff itself introduces a weakness, fix it in the branch before pushing, or drop the change.

## Rules for AI Agents

- **Follow the code conventions in [`GOOD_PRACTICES.md`](GOOD_PRACTICES.md).** Read it before writing code.
- **Never submit a pull request that fixes a suspected vulnerability** — OGNL injection, parameter filtering bypass, file upload exploit, authentication
  or authorization bypass, RCE, SSRF, path traversal, deserialization, XSS in framework components, etc. Vulnerability fixes go through the private
  security process; see step 4 of the pull-request workflow above.
- Do not speculate beyond what can be demonstrated. If severity is uncertain, say so explicitly.
- If the issue turns out to be application misconfiguration, an already-disclosed CVE, or a non-Struts problem, stop and explain — do not draft a new report.
