# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

For detailed procedures, use the specialized skills in `.claude/skills/`.

## Versioning & Build

**Version**: the `-SNAPSHOT` in the root `pom.xml` is a placeholder — the release version is chosen at
release time from the semver impact of the accumulated changes. Released versions are git tags like `STRUTS_7_2_1`.

### Build Commands

```bash
# Run tests (skip assembly for speed)
mvn test -DskipAssembly

# Single test in specific module
mvn test -DskipAssembly -pl core -Dtest=MyClassTest#testMethodName

# Jakarta EE 11 / Spring 7 profile
mvn clean install -Pjakartaee11
```

## Security-Critical Patterns

Apache Struts has a history of security vulnerabilities (OGNL injection, temp file exploits). Apply these Struts-specific patterns:

1. **Temporary files**: Use UUID-based names in controlled locations (see `AbstractMultiPartRequest#createTemporaryFile`)
2. **OGNL expressions**: Evaluate only framework-generated OGNL; use allowlist member access
3. **File uploads**: Validate content types, sanitize filenames, enforce size limits
4. **Parameter filtering**: Use `ParameterNameAware` to restrict accepted parameter names

## Security Reports & Scans

For any security-related activity, **[`SECURITY.md`](SECURITY.md) is the source of truth** — read it first. Reports go privately to
`security@struts.apache.org`; never open a public GitHub issue, Jira issue, pull request, or mailing list thread for a suspected vulnerability
before private triage. [`AGENTS.md`](AGENTS.md) holds the pre-PR security workflow. Before judging whether a finding is real, read the
[`THREAT_MODEL.md`](THREAT_MODEL.md) sections that [`SECURITY.md` › When to read it](SECURITY.md#when-to-read-it) names: most candidate
findings close as application responsibility or non-default configuration, not framework bugs.

## Testing

**Tests are JUnit 3 or 4, never JUnit 5.** Classes extending `XWorkTestCase` are JUnit 3: only `testXxx()`
methods run, and a Jupiter `@Test` there **silently never runs**. New test classes are JUnit 4; a test added to
an existing class matches its style. JUnit 3 → 4 migration and introducing Jupiter each need their own `WW-`
ticket. Details: [`GOOD_PRACTICES.md` › Match the test class's style](GOOD_PRACTICES.md#match-the-test-classs-style-new-test-classes-are-junit-4).

## Code Quality

[`GOOD_PRACTICES.md`](GOOD_PRACTICES.md) holds the code conventions reviewers check; read it before writing code.
Before pushing a branch or opening a PR, run the `reviewing-code-quality` skill on the branch and resolve its "Fix in this PR" items;
its follow-ups go in the PR description, not the PR. Then run the security review on the final diff: a suspected vulnerability
means push nothing and open no PR (`AGENTS.md` step 4, linked below); a weakness the diff itself introduces is fixed in the branch.
The security review follows [`AGENTS.md` § Workflow: Before Opening a Pull Request](AGENTS.md#workflow-before-opening-a-pull-request);
in Claude Code, the `reviewing-security-before-pr` skill runs its steps 2–4 in a subagent and returns a verdict report. In this repo it
replaces `/security-review`, which never reads `SECURITY.md` or `THREAT_MODEL.md`.
To review someone else's pull request (quality, security, bugs, and the ticket and description against the diff, with a draft review that is posted only
after approval), use the `reviewing-pull-requests` skill.

## Pull Requests

- **Title format**: `WW-XXXX Description` — a Jira ticket ID is required for any code change.
  Pure documentation and build/CI changes (`SECURITY.md`, `AGENTS.md`, `CLAUDE.md`, `.claude/`,
  workflows) take no ticket and use conventional-commit form instead: `docs: ...`, `build(ci): ...`,
  `chore: ...`
- **Link ticket in description**: `Fixes [WW-XXXX](https://issues.apache.org/jira/browse/WW-XXXX)`
- **Issue tracker**: https://issues.apache.org/jira/projects/WW
- **Never submit a PR that fixes a suspected vulnerability.** Before opening a PR, verify the change is not a security patch (OGNL injection, parameter
  filtering bypass, file upload exploit, auth bypass, RCE, SSRF, path traversal, deserialization, XSS in framework components, etc.). If it is, stop and report
  it privately to `security@struts.apache.org` — see [`SECURITY.md`](SECURITY.md).