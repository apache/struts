---
name: reviewing-code-quality
description: Use when about to open a pull request, when reviewing someone else's pull request for code quality or project conventions, or when checking whether a change leaves the code better than it found it (SOLID, DRY, naming, test style, comments). Not for bug hunting or security review.
---

# Reviewing Code Quality

## Overview

A change should fix its problem **and** leave the code it touches better. This review checks a diff
against the project's written conventions and sorts every finding into one of two buckets:

- **Fix in this PR** — the fix stays inside code the diff already touches.
- **Follow-up** — worth doing, but reaches beyond it.

The output is a report. You do not edit code, post comments, or file tickets.

## Entry points

| Invocation | Diff | Context |
|---|---|---|
| no argument (own branch) | `git diff origin/<default>...HEAD` | `git log --oneline origin/<default>..HEAD` |
| a PR number | `gh pr diff <N>` | `gh pr view <N>` (title, description, author, state) |

`<default>` is the remote's default branch (`git remote show origin | sed -n 's/.*HEAD branch: //p'`).

## Process

1. **Get the diff.** If every changed file is Markdown or plain text, output the report header,
   `**Verdict:** n/a — documentation-only diff`, and stop. Any other file type — message bundles,
   templates, scripts, build or configuration files — makes the diff reviewable, even when the
   change is only text, and wherever the file lives. Instruction files for agents (`CLAUDE.md`,
   `AGENTS.md`, skill files) count as documentation here: the rules cover code.
2. **Read the rules.** `GOOD_PRACTICES.md` at the repository root, then the parts of `CLAUDE.md` /
   `AGENTS.md` / `CONTRIBUTING.md` that state coding or test conventions. If `GOOD_PRACTICES.md`
   does not exist, say so in the report and review against the conventions those other files state
   plus the general principles below.
3. **Mark the touched scope.** For each changed file, the methods and classes its hunks fall in. A
   changed test file counts as touched *as a whole* for style consistency only. Files the diff does
   not change are outside the scope, however related.
4. **Review.** Look for: rules from `GOOD_PRACTICES.md`; duplication the diff introduces; a method
   or class gaining a second job; long methods; flag arguments; comments that repeat code or have
   gone stale; tests that could not fail; names that break the project's conventions. Every
   finding names the rule or principle it rests on — a finding with no rule behind it is dropped.
   Then two passes that find improvements, not violations:
   - **Rule follow-ups.** Go through every rule in `GOOD_PRACTICES.md` that has a **Follow-up:**
     other than "None". If that follow-up describes an improvement to code the diff touches (a
     touched class, a touched test class), it is a finding — even when the diff itself complies
     with the rule.
   - **Made stale by the change.** Documentation, attribute metadata, defaults or sibling classes
     outside the diff that the change makes wrong or inconsistent. Each is a finding.
5. **Bucket each finding** by this test, in order:
   - A rule in `GOOD_PRACTICES.md` names this change under **In this PR:** (for example a rename
     together with its reference updates) → **Fix in this PR**, even where it reaches other files.
   - Touches a file the diff does not change, or a method or class outside the touched scope from
     step 3 → **Follow-up**.
   - Changes public or protected API beyond what the PR already changes → **Follow-up**.
   - Changes behaviour beyond the PR's purpose, or is a redesign → **Follow-up**.
   - A rule in `GOOD_PRACTICES.md` names it under **Follow-up:** → **Follow-up**.
   - Otherwise → **Fix in this PR**.
6. **Security tripwire.** If a finding you would otherwise report could weaken a security control
   or describes a possible vulnerability, remove it from the report entirely and record that you
   did (see Reply). It never appears in the paste-ready block or a ticket draft. Whether the PR
   itself is a security fix is the security review's question, not this one.
7. **Verdict.** Compare the touched code before and after the diff:
   - **Improves** — it is clearer, smaller, better tested or more consistent than before.
   - **Neutral** — the fix lands but the touched code is no better or worse.
   - **Degrades** — the diff adds duplication, a rule violation, or complexity.
   On the own-branch entry with **Neutral**, name the single in-scope improvement most worth making,
   or write "no in-scope improvement worth making".

## Out of scope — leave these out of the report

Correctness bugs and behaviour questions (that is a bug review), PR process (title, commit
squashing, release notes, running other reviews), and anything security-related (step 6).

## Report

Produce exactly these sections, in this order. A section with nothing in it says `none`.

```markdown
## Code quality review — <branch name | PR #N>
**Verdict:** Improves | Neutral | Degrades — <one line of evidence>
<if GOOD_PRACTICES.md is missing: "No GOOD_PRACTICES.md found — reviewed against the conventions in the project's other docs and general principles.">

### Fix in this PR
1. `path/File.java:42` — <rule> — <what is wrong here> — <the change to make>

### Follow-ups
1. <imperative title> — <files or area> — <why it is worth doing> — <rule>

### Suggested follow-ups (paste-ready)
<the Follow-ups again as a Markdown list a contributor can paste into the PR description or a
reviewer into a comment: title, one-sentence reason, files>

### Ticket drafts
<one per Follow-up, in the format from the "Follow-up tickets" section of GOOD_PRACTICES.md:
every field that section names, filled in.>
```

When `GOOD_PRACTICES.md` has no "Follow-up tickets" section, the report ends at the paste-ready
block: no `### Ticket drafts` heading at all.

## Reply

Your whole reply is the report. When step 6 removed a finding, one line comes first, above the
report header, so that copying the report never copies it:
`Security tripwire (not for posting): one finding was withheld from this report — follow
SECURITY.md and do not discuss it on the pull request.`

## General principles

When `GOOD_PRACTICES.md` is missing, or as the principle behind a finding it doesn't cover:

- One reason to change per method and class.
- No duplication introduced by the diff.
- Small, named steps instead of long methods.
- No boolean flag arguments; two behaviours are two methods.
- Collaborators injected, not constructed or looked up statically.
- Tests that fail when the named behaviour breaks.
- Comments only for what code, tests and commit messages can't carry.

## Common mistakes

| Mistake | Correct move |
|---|---|
| Asking for a fix in a file the diff doesn't touch, as an in-PR item | It is a Follow-up (step 5, first test) |
| A flat "what to improve" list | Every finding sits in exactly one bucket |
| Skipping `GOOD_PRACTICES.md` because the diff looks fine | Read it first; most findings come from it |
| Reporting a bug or a behaviour question | Leave it out; this is not a bug review |
| Ending without a verdict | The verdict line is the second line of the report |
| Follow-ups with no drafts | Paste-ready block always; ticket drafts whenever the rules file defines the format |
