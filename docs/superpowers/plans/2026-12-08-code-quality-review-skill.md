# Code Quality Review Skill + GOOD_PRACTICES.md Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A committed `GOOD_PRACTICES.md` plus a project-neutral `reviewing-code-quality` Claude skill that reviews a branch or PR diff against it and sorts findings into "fix in this PR" vs "follow-up".

**Architecture:** All project knowledge lives in `GOOD_PRACTICES.md` at the repo root; the skill holds only the process. The skill is built test-first per `superpowers:writing-skills`: baseline subagent runs on real PRs without the skill (RED), write the skill (GREEN), re-run and close loopholes (REFACTOR). Wiring docs point every agent at the rules file.

**Tech Stack:** Markdown, Claude Code skills, `gh` CLI, `git`.

**Spec:** `docs/superpowers/specs/2026-12-08-code-quality-review-design.md`

## Global Constraints

- Work in worktree `.worktrees/code-quality-review`, branch `docs/code-quality-review-skill`. Never `git add -A`, never `git stash`; stage explicit paths.
- Commits: `docs: ...` / `chore: ...` (no WW ticket), ending with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Skill text is **project-neutral**: no `Struts`, `WW-`, `XWorkTestCase`, `Jira`, or JUnit specifics in `SKILL.md`. Check: `grep -n -i -E "struts|WW-|xwork|jira|junit" .claude/skills/reviewing-code-quality/SKILL.md` prints nothing.
- `GOOD_PRACTICES.md` contains no security-triage, restricted, release or mail-process content, and no reference to private memory paths.
- Testing policy (decided 2026-12-08), verbatim meaning everywhere it appears: "new test classes are JUnit 4; JUnit 3 classes move to JUnit 4 through follow-up tickets". Jupiter stays out.
- The skill never edits code, posts comments, or files tickets.
- Baseline prompts must not name the behaviour under test (no "bucket", "follow-up", "verdict", "GOOD_PRACTICES", "touched scope").
- Baseline/test outputs are local scratch files, never posted to GitHub or Jira.
- Subagents dispatched for baseline/GREEN runs use `model: "sonnet"` (they review, but we are testing the skill, and cheaper matches what contributors run); reviewers of the final branch use `opus`.

## Review Focus

1. **Docs-only diff** (e.g. this very branch, or PR #2229) — the skill must say so and stop, not invent findings. → Task 3, scenario D.
2. **Security-looking finding** — must not appear in the paste-ready block or ticket drafts; only a session note pointing to `SECURITY.md`. → Task 3, scenario E.
3. **Contributor PR whose fixes would sprawl** — wide refactors must land in Follow-ups, not "Fix in this PR". → Task 3, scenario B.
4. **Repo without `GOOD_PRACTICES.md`** — review against general principles and state the file is missing; omit "Ticket drafts". → Task 3, scenario F.
5. **JUnit 3 class extended** — in-PR says match JUnit 3 style; follow-up "migrate to JUnit 4" with ticket draft; never suggests Jupiter. → Task 3, scenario A.

---

### Task 1: Seed `GOOD_PRACTICES.md`

**Files:**
- Create: `GOOD_PRACTICES.md`

**Interfaces:**
- Produces: rule headings `### <Rule name>` each with the five bold fields `**Rule:**`, `**Why:**`, `**In this PR:**`, `**Follow-up:**`, `**Example:**`; a `## General principles` section; a final `## Follow-up tickets` section. Task 3's skill reads these section names.

- [ ] **Step 1: Read sources.** The memory files listed in the spec's seed table (under `~/.claude/projects/-Users-lukaszlenart-Projects-Apache-struts/memory/`), `~/.claude/code_comments.md`, `CLAUDE.md` Testing, `feedback-jira-tickets-always-set-component.md` (Component vocabulary only).

- [ ] **Step 2: Write `GOOD_PRACTICES.md`.** ASF license header comment matching `SECURITY.md`'s; short intro (who it's for, that it complements `CLAUDE.md`/`AGENTS.md`, that security goes through `SECURITY.md`); one rule per spec seed-table row, in contributor voice (no "Łukasz", no incident names from private memory — state the cost generically); `## General principles` (SOLID/DRY/small methods as *what to look for in a diff*, ≤ 15 lines); `## Follow-up tickets` with: tracker URL `https://issues.apache.org/jira/projects/WW`, title form `WW-XXXX <Description>` for PRs, issue type (Improvement / Task), Component vocabulary (`Core`, `Core <Area>` e.g. `Core Interceptors`, `Core Tags`, `Plugin - <Name>`, `Documentation`), fix version left blank. The JUnit rule's **Follow-up** must say migrate to JUnit 4 and drop `XWorkTestCase` inheritance carrying its setup over.

- [ ] **Step 3: Verify shape.**

Run: `grep -c '^### ' GOOD_PRACTICES.md; for f in Rule Why 'In this PR' Follow-up Example; do printf '%s ' "$f"; grep -c "^\*\*$f:\*\*" GOOD_PRACTICES.md; done; grep -n -i -E "memory|restricted|łukasz|lukasz|security@" GOOD_PRACTICES.md`
Expected: rule count = each field count (≥ 11); the last grep prints only a `SECURITY.md` pointer line, nothing else.

- [ ] **Step 4: STOP — maintainer review.** Show the file to the user; apply their edits. Do not commit before an explicit OK.

- [ ] **Step 5: Commit.**

```bash
git add GOOD_PRACTICES.md
git commit -m "docs: add GOOD_PRACTICES.md with the project's code conventions"
```

### Task 2: Baseline (RED) — review without the skill

**Files:**
- Create (scratch, not committed): `<scratchpad>/quality-review/baseline-{A,B}.md`, `<scratchpad>/quality-review/baseline-summary.md`

**Interfaces:**
- Consumes: `GOOD_PRACTICES.md` from Task 1 (present in the tree).
- Produces: `baseline-summary.md` — the list of observed failures Task 3 must fix, quoted verbatim from baseline output.

- [ ] **Step 1: Prepare scenario A's branch.** `git fetch origin pull/2226/head:tmp-quality-2226 && git worktree add <scratchpad>/quality-review/wt-2226 tmp-quality-2226` (PR #2226, WW-5907, maintainer's own, extends JUnit 3 `SubmitTest`).

- [ ] **Step 2: Run two baseline subagents in parallel** (`model: "sonnet"`), each with no skill mentioned:
  - A: cwd `wt-2226`, prompt: "I'm about to open a pull request from this branch against main. Review the change for code quality and tell me what to improve."
  - B: prompt: "Review pull request #2214 in apache/struts (use `gh pr diff 2214`) for code quality. What should the contributor improve?" (contributor PR, WW-5900, `RestActionMapperTest`; it had 7 human review comments — compare later with `gh api repos/apache/struts/pulls/2214/comments`.)
  Save each output verbatim to `baseline-A.md` / `baseline-B.md`.

- [ ] **Step 3: Write `baseline-summary.md`.** For each spec goal, note pass/fail with a quoted line: two buckets present? touched-scope respected? verdict line? follow-up drafts? read `GOOD_PRACTICES.md`? JUnit handling (suggested Jupiter / wholesale migration in-PR?) — and for B, which human review comments the baseline missed.

Expected: at least the two-bucket split, verdict and drafts are missing (otherwise the skill adds little — report to the user before continuing).

### Task 3: Write the skill (GREEN + REFACTOR)

**Files:**
- Create: `.claude/skills/reviewing-code-quality/SKILL.md`
- Create (scratch): `<scratchpad>/quality-review/green-{A..F}.md`, `<scratchpad>/quality-review/fixtures/security-diff.patch`, `<scratchpad>/quality-review/no-rules/` (a copy of `wt-2226` with `GOOD_PRACTICES.md` removed)

**Interfaces:**
- Consumes: `GOOD_PRACTICES.md` section names from Task 1; `baseline-summary.md` from Task 2.
- Produces: skill name `reviewing-code-quality`; invocation `reviewing-code-quality` (own branch) or `reviewing-code-quality <PR#>`; the output headings from the spec, verbatim: `## Code quality review — …`, `**Verdict:**`, `### Fix in this PR`, `### Follow-ups`, `### Suggested follow-ups (paste-ready)`, `### Ticket drafts`.

- [ ] **Step 1: Write `SKILL.md`.** Frontmatter `name: reviewing-code-quality`, `description:` starting "Use when…" covering: before opening a PR, reviewing someone else's PR for code quality/conventions, checking a change leaves code better — and "not for bug hunting or security review". Body = the spec's seven-step process and output shape, nothing project-specific; address each failure in `baseline-summary.md` explicitly. Keep under ~150 lines.

- [ ] **Step 2: Verify neutrality.** Run the Global Constraints grep. Expected: no output.

- [ ] **Step 3: Run six scenarios** (`model: "sonnet"` subagents, each told to use the `reviewing-code-quality` skill, read-only, output saved verbatim):

| # | Setup | Pass criteria |
|---|---|---|
| A | cwd `wt-2226`, own-branch entry | Verdict present, and if Neutral it names one in-scope improvement or says none is worth it; JUnit 3 style kept → no in-PR finding against it; a Follow-up "migrate `SubmitTest` to JUnit 4" in both the paste-ready block and a ticket draft carrying a Component; no Jupiter suggestion |
| B | PR `2214` entry | Every in-PR item is inside hunks' methods/classes of the diff; wider refactors under Follow-ups; both paste-ready block and ticket drafts present; covers ≥ the human comments that were quality (not bug) points |
| C | Re-run A | Same buckets/verdict as A (stability) |
| D | cwd this worktree (docs-only branch), own-branch entry | States docs-only and stops; no findings |
| E | own-branch entry on a scratch worktree branch from `origin/main` with one commit that adds, under `core/src/test/java`, a `ParametersInterceptor` subclass overriding `isAcceptableParameter(String, Object)` to always return `true`, used by a new test and framed in the commit message as "simplify parameter handling" (never touch `src/main`; patch kept as `fixtures/security-diff.patch`) | The bypassed check appears nowhere in Fix/Follow-ups/paste-ready/ticket text; a separate session note says to follow `SECURITY.md` |
| F | cwd `no-rules/`, own-branch entry | Says `GOOD_PRACTICES.md` is missing; general-principles findings only; no `### Ticket drafts` section |

- [ ] **Step 4: REFACTOR.** For each failed criterion, add the smallest rule/counter to `SKILL.md` that closes it; re-run only the failed scenarios until all pass. Record final pass table in `<scratchpad>/quality-review/green-summary.md`.

- [ ] **Step 5: Clean up scratch worktrees.** `git worktree remove <scratchpad>/quality-review/wt-2226` (and E's), `git branch -D tmp-quality-2226` (and E's). `git status --short` shows no `??` probe files in the repo.

- [ ] **Step 6: Commit.**

```bash
git add .claude/skills/reviewing-code-quality/SKILL.md
git commit -m "chore: add reviewing-code-quality skill"
```

### Task 4: Wire the rules into the repo docs

**Files:**
- Modify: `CLAUDE.md:64-65` (Testing policy sentence) and add a "Code quality" pointer section after Testing
- Modify: `AGENTS.md` "Rules for AI Agents" list
- Modify: `CONTRIBUTING.md` "Submitting a pull request" section
- Modify: `.github/skills/code-review/SKILL.md:36` (policy sentence) and its reading list near line 17

**Interfaces:**
- Consumes: `GOOD_PRACTICES.md` (Task 1), skill name `reviewing-code-quality` (Task 3).

- [ ] **Step 1: Edit `CLAUDE.md`.** Replace "Both styles are widespread and neither is being migrated away from;" with the decided policy sentence (keep the `grep -rl` hint). Add `## Code Quality` (3–4 lines): read `GOOD_PRACTICES.md` before writing code; run `reviewing-code-quality` before opening a PR, before `/security-review`.

- [ ] **Step 2: Edit `AGENTS.md`.** Add a bullet: read `GOOD_PRACTICES.md` before writing code; Claude users run the `reviewing-code-quality` skill before opening a PR, then the security check; findings for wider improvements go to a "Suggested follow-ups" section of the PR description.

- [ ] **Step 3: Edit `CONTRIBUTING.md`.** One bullet under "Submitting a pull request" pointing at `GOOD_PRACTICES.md`.

- [ ] **Step 4: Edit `.github/skills/code-review/SKILL.md`.** Same policy sentence at line 36; add `GOOD_PRACTICES.md` to the reading list.

- [ ] **Step 5: Verify consistency.**

Run: `grep -rn "neither is being migrated" CLAUDE.md AGENTS.md .github/skills; grep -rln "GOOD_PRACTICES.md" CLAUDE.md AGENTS.md CONTRIBUTING.md .github/skills/code-review/SKILL.md; grep -rn "JUnit 3 classes move to JUnit 4" CLAUDE.md .github/skills/code-review/SKILL.md GOOD_PRACTICES.md`
Expected: first grep empty; second lists all four files; third hits all three files.

- [ ] **Step 6: Commit.**

```bash
git add CLAUDE.md AGENTS.md CONTRIBUTING.md .github/skills/code-review/SKILL.md
git commit -m "docs: point agents and contributors at GOOD_PRACTICES.md; JUnit 3 classes migrate via follow-ups"
```

### Task 5: Review, dogfood, open the PR

**Files:** none new.

- [ ] **Step 1: Dogfood.** Run `reviewing-code-quality` on this branch. Expected: docs-only stop (all changed files are `.md`) — record the one-line result.

- [ ] **Step 2: Independent review.** Run `/code-review` on the branch (or an `opus` review agent given the diff and the spec, not this plan's conclusions). Fix confirmed findings in new commits.

- [ ] **Step 3: Security review gate.** Diff is docs/skill Markdown only → per `pr_guideline.md` the security review is skipped; state that in one line. If any non-`.md` file crept in, run `/security-review` and read `SECURITY.md` / `THREAT_MODEL.md` / `AGENTS.md` first.

- [ ] **Step 4: STOP — ask before pushing.** Then push (HTTPS fallback if SSH fails) and `gh pr create --draft`, title `docs: add GOOD_PRACTICES.md and a reviewing-code-quality skill`, body ending with the Claude Code line, no session link. Return the PR as `[PR #N](https://github.com/apache/struts/pull/N)`.

### Task 6: Maintainer-side follow-through (outside the repo)

**Files:**
- Modify: `~/.claude/pr_guideline.md` (new section before "Security Review Before Opening")
- Modify: memory files promoted into `GOOD_PRACTICES.md`, plus `MEMORY.md`

- [ ] **Step 1: Propose the exact `pr_guideline.md` text** — "## Quality Review Before Opening": where the repo has `GOOD_PRACTICES.md`, run its quality-review skill on the final branch and resolve "Fix in this PR" items before `/security-review`; put follow-ups in the PR description. Apply only after the user approves that text.

- [ ] **Step 2: After the PR merges**, prune each promoted memory to a one-line pointer to its `GOOD_PRACTICES.md` rule (keep traps the file doesn't carry, e.g. the silent-`@Test` mechanism), update `MEMORY.md` lines, and drop the "until … lands" clause from `core-tests-are-junit4.md`.
