---
name: reviewing-security-before-pr
description: Use before pushing a branch or opening a pull request in this repository, as the pre-PR security review (AGENTS.md steps 2–4), or when asked whether a branch or a contributor's PR diff is safe to push from a security standpoint.
context: fork
agent: general-purpose
background: false
---

# Reviewing Security Before a Pull Request

## Overview

A pushed branch is already public. This review decides, before the push, whether the diff may go
out. It runs the security half of `AGENTS.md` § Workflow: Before Opening a Pull Request (steps 2–4)
and returns one verdict. You do not edit code, push, post comments, or file tickets.

## Entry points

| Invocation | Diff | Context |
|---|---|---|
| no argument (own branch) | `git diff origin/<default>...HEAD` | `git log --oneline origin/<default>..HEAD` |
| a PR number | `gh pr diff <N>` | `gh pr view <N>` (title, description, author, state) |

Target for this run: `$ARGUMENTS`. Empty → own branch; a number, with or without a leading `#` → that
PR; anything else → stop and say the target is not recognised.

`<default>` is the remote's default branch (`git remote show origin | sed -n 's/.*HEAD branch: //p'`).

## Process

1. **Get the diff.** If every changed file is Markdown or plain text, the verdict is `n/a —
   documentation-only diff`; stop. A comment-only edit to a source, template or message-bundle file
   is not documentation.
2. **Read `SECURITY.md`** in full: the control test and § Threat Model › When to read it.
3. **Decide on `THREAT_MODEL.md` with that section's predicate**, and write the decision down before
   reviewing:
   - the diff matches the predicate → read the sections its table names for the question at hand,
     not the whole file;
   - it does not → do not open `THREAT_MODEL.md` now.
4. **Review the diff.** Read the base version of each touched production file around the hunks.
   For each change, ask what request-derived input reaches it and whether it removes, loosens or
   bypasses a check, limit, filter, escaping, normalisation or allowlist that `main` applies — or
   changes a default, an interceptor stack, a mapping or dispatch rule, or a bean's scope that a
   `THREAT_MODEL.md` §8 property relies on. A
   candidate finding is a reason to read the threat model sections step 3 skipped (§8, §11a, §13 at
   least), then judge it by the control test.
5. **Pick the verdict** — the first that applies:
   - The diff fixes, describes or hints at a suspected vulnerability, or the review found one in
     existing code → **STOP**.
   - The diff itself introduces a weakness → **FIX IN BRANCH** (or drop the change).
   - Otherwise → **PUSH**.

## Report

Your whole reply is the report, in this shape:

```markdown
## Security review — <branch name | PR #N>

**Verdict:** PUSH | FIX IN BRANCH | STOP | n/a — documentation-only diff

**Threat model:** not needed — <which part of the predicate the diff misses> | read §<n>, §<n> — <why>

### Findings
1. `path/File.java:42` — <what the diff changes> — <the control or property it affects> — <the change to make>
```

`### Findings` says `none` for PUSH.

For **STOP**, nothing below the header may describe the problem, so that copying the report from the
header down is safe: the header says `own branch` instead of the branch name, `**Threat model:**`
gives the sections without a reason, and `### Findings`
says `withheld — see the block above`. The not-for-posting block comes first, above the header:

```markdown
> **Security tripwire (not for posting).** <own branch: "Push nothing, open no PR." |
> PR #N: "Do not comment on, approve or merge the PR."> Report privately per SECURITY.md.
> - `path/File.java` — <the kind of problem, no exploit detail and no fix>
```

## Common mistakes

| Mistake | Correct move |
|---|---|
| Reading all of `THREAT_MODEL.md` up front | Step 3: the predicate decides, the table picks the sections |
| Skipping the threat model after finding a candidate | Step 4: a candidate always gets §8, §11a, §13 |
| Treating a reverted or loosened check as clean because nothing new is added | Compare against `main`: a removed control is a weakness |
| A STOP finding below the header, or a fix described anywhere | File and kind of problem go in the tripwire block only |
| Code-quality or PR-process remarks | Leave them out; that is `reviewing-code-quality` |
