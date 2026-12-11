---
name: reviewing-pull-requests
description: Use when asked to review a pull request in this repository end to end (code quality, security and bugs together), to draft the review comments to post on a PR, or to decide whether a contributor's PR is ready to approve.
---

# Reviewing Pull Requests

## Overview

A full PR review is three independent reviews plus a ticket check, merged into one report and one
draft GitHub review. The security verdict gates everything: nothing is drafted for a PR the
security review stops. Nothing is posted until the maintainer approves the exact draft.

This skill runs in the main conversation, because posting needs the maintainer's approval. The
three reviews run as their own skills.

## Process

Target: a PR number, with or without a leading `#`. Anything else: stop and ask for one.

1. **Read the PR.** `gh pr view <N> --json number,title,author,state,mergedAt,headRefOid,baseRefName,body,reviews,files`.
   Write down whether the PR is open, merged or closed. On a merged or closed PR, every comment is
   a post-merge note. Read the earlier reviews and their inline comments (`gh api
   repos/apache/struts/pulls/<N>/comments`). The new draft does not repeat a point they already
   made.
2. **Run the three reviews in one message**, so they run in parallel:
   - `reviewing-security-before-pr` with argument `<N>`
   - `reviewing-code-quality` with argument `<N>`
   - `code-review` with argument `high <N>`, the bug pass. Never pass `--comment` or `--fix`.

   A review may return in the background. Wait for all three results before step 5.
3. **Check the ticket.** Take the `WW-XXXX` from the title and read it with the Jira MCP. List each
   thing the ticket asks this repository to do and whether the diff delivers it. Each listed
   behaviour or test case is one item. Items outside the repository (struts-site, Jira, release
   notes) are not counted; they go under `### For you only`. If the ticket gives a literal example,
   look for it verbatim in the test suite, identifiers included: `present` if found as written,
   `adapted` if only a variant is there (name the difference under `### For you only`), `missing`
   otherwise. A missing item or example is a Must-fix finding.
4. **Verify the findings.** For each bug, nit and Fix-in-this-PR item, open the code at
   `headRefOid` (`git fetch origin pull/<N>/head`, then `git show <sha>:<path>` with the literal
   SHA, or `"${SHA}:<path>"` braced, because zsh reads `$SHA:c` as a history modifier). Confirm the finding and take its line number from
   that file, not from the sub-review. Drop anything that does not hold up, and list what you
   dropped. A bug-pass nit that holds up becomes a Should-fix item and is not counted as a bug. An
   inline comment needs a line inside a diff hunk of the PR. A finding without one goes in the
   review body.
5. **Apply the security gate**, keyed to the security verdict:
   - **STOP**, or **FIX IN BRANCH** on a PR that is already merged (the weakness is on `main`
     now): the report is the security tripwire block followed by the sections below with
     `### Draft review` set to `none — security STOP: do not comment on, approve or merge`. The
     other findings go under `### For you only`. Then point to `SECURITY.md` and stop.
   - **FIX IN BRANCH** on an open PR: the finding goes in the draft, written as a functional
     change ("this drops the length check that `main` applies to X, please keep it"). Never call
     it a vulnerability or give an exploit.
   - **PUSH** or **n/a**: carry on.
6. **Write the report** in the shape below.
7. **Ask before posting.** When `### Draft review` is `none`, there is nothing to ask; the run
   ends with the report. Otherwise show the draft and ask which event to use: comment, request
   changes or approve. Post only after the maintainer says yes to that draft (see Posting). Never merge.

## Report

Your reply is the report, in these sections and this order. An empty section says `none`.

```markdown
## PR review — #<N> <title>
**State:** open | merged <ISO date>: comments are post-merge notes
**Recommendation:** approve | request changes | comment | no post needed | hold (security)
**Security:** <verdict> · **Bugs:** <confirmed count> · **Quality:** <n> fix-in-PR, <n> follow-ups · **Ticket:** <n>/<m> items delivered, literal example present | adapted | missing | none in ticket

### Must fix
1. `path:line` — <bug, missing ticket item, or FIX IN BRANCH finding> — <the change to make>

### Should fix in this PR
1. `path:line` — <rule> — <the change to make>

### Follow-ups
1. <imperative title> — <area> — <why>

### For you only
<what the contributor cannot act on: THREAT_MODEL / SECURITY.md gaps, tickets to open, version
notes lines, struts-site docs, disagreements with a sub-review, findings dropped in step 4>

### Draft review
**Event:** <proposed event>

**Body:**
> <two to five sentences: thanks, overall verdict, Follow-ups as suggestions for the contributor>

**Inline comments:**
1. `path:line` — > <comment text>
```

The draft review carries only what the contributor can act on. On an open PR, that means the Must
fix and Should fix items, plus Follow-ups that have no existing ticket and that no earlier review
has raised. On a merged PR, it means only the Must fix and Should fix items worth a follow-up PR;
Follow-ups and cosmetic items go under `### For you only`. Everything from `### For you only`
stays out of the draft. When nothing is left for the contributor, the
recommendation is `no post needed` and `### Draft review` says `none`. The draft
speaks for the maintainer, so it commits them to nothing: it offers no ticket, follow-up PR or
future action.

## Posting

After an explicit yes to the draft and the event, write the review to a JSON file in the
scratchpad and post it in one call:

```json
{
  "commit_id": "<headRefOid>",
  "event": "COMMENT | REQUEST_CHANGES | APPROVE",
  "body": "<body>",
  "comments": [{ "path": "core/src/...java", "line": 42, "side": "RIGHT", "body": "<text>" }]
}
```

```bash
gh api --method POST repos/apache/struts/pulls/<N>/reviews --input <file>.json
```

A merged PR takes `COMMENT` only. If GitHub rejects a line ("line must be part of the diff"), move
that comment into the body and post again. Never re-anchor it to a different line.

## Common mistakes

| Mistake | Correct move |
|---|---|
| "No bugs" from reading the diff yourself | Step 2: the bug pass is `code-review`, every time |
| Skipping the ticket because the PR description explains it | Step 3: the ticket is the spec, the description is a claim |
| Threat-model or security-doc gaps in the draft | `### For you only`: public text stays functional |
| "I'll open a ticket for that" in the draft | The draft promises nothing; the ticket goes in `### For you only` |
| Drafting quality comments on a STOP PR "since they're harmless" | Step 5: any comment draws attention to the PR; draft nothing |
| Posting because the review was clean | Step 7: the maintainer approves every post |
| Trusting a sub-review's line number or bug claim | Step 4: re-read it at `headRefOid`; the bug pass reports false positives |
| Repeating a follow-up that is already a ticket or an earlier comment | Leave it out of the draft |
| Writing up the bug pass before its result arrives | Step 2: wait for all three before step 5 |
