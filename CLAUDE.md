# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

For detailed procedures, use the specialized skills in `.claude/skills/`.

## Project Overview

Apache Struts is a mature MVC web application framework for Java (originally WebWork 2). Uses OGNL for value stack expressions and FreeMarker for UI tag templates.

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

1. **Temporary files**: Use UUID-based names in controlled locations (see example below)
2. **OGNL expressions**: Evaluate only framework-generated OGNL; use allowlist member access
3. **File uploads**: Validate content types, sanitize filenames, enforce size limits
4. **Parameter filtering**: Use `ParameterNameAware` to restrict accepted parameter names

```java
// Secure temporary file pattern
protected File createTemporaryFile(String fileName, Path location) {
    String uid = UUID.randomUUID().toString().replace("-", "_");
    return location.resolve("upload_" + uid + ".tmp").toFile();
}
```

## Security Reports & Scans

For any security-related activity — vulnerability scans, security analysis, drafting security reports — **[`SECURITY.md`](SECURITY.md) is the source of truth**.
Read it first and follow its pre-reporting checks, assessment checklist, and reporting requirements. Reports must be sent privately to
`security@struts.apache.org`; do not open a public GitHub issue, Jira issue, pull request, or mailing list thread for a suspected vulnerability before private
triage. [`AGENTS.md`](AGENTS.md) is a shorter LLM-facing wrapper around the same process, and holds the tool-neutral pre-PR security workflow.
[`THREAT_MODEL.md`](THREAT_MODEL.md) is where the scope lives — trust boundaries, the security properties the framework does and does not provide, the
recurring non-findings (§11a), and the triage dispositions (§13). [`SECURITY.md` § Threat Model › When to read it](SECURITY.md#when-to-read-it) says when it is needed and
which section answers which question; read those sections before judging whether a finding is real: on Struts most candidate findings are closed as
application responsibility or non-default configuration rather than as framework bugs.

## Testing

**Tests are JUnit 4 — there is no JUnit 5 anywhere in this repo.** `parent/pom.xml` declares
`junit:junit:4.13.2`; there are zero `org.junit.jupiter` imports. Two styles coexist:

- **JUnit 3 style** — classes extending `XWorkTestCase` (which extends `junit.framework.TestCase`).
  Methods must be named `testXxx()`. A Jupiter `@Test` annotation added to one of these **silently
  never runs** — it does not fail, it is simply not collected.
- **JUnit 4 style** — classes using `import org.junit.Test`.

Both styles are widespread. New test classes are JUnit 4; JUnit 3 classes move to JUnit 4 through
follow-up tickets, never as a side effect of an unrelated change. `grep -rl` for either marker gives
the current split.

Before adding a test, open the target file and match the style already there. AssertJ assertions and
Mockito mocks are both available and widely used. Introducing Jupiter is a build-infrastructure change
that needs its own `WW-` ticket, never a side effect of a feature.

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