# Code Quality Review Skill + GOOD_PRACTICES.md — Design

Date: 2026-12-08 · Status: draft for approval · Ticket: none (`.claude/` + docs change, `docs:`/`chore:` form)

## Intent

Two problems, one tool:

1. **Outside contributors cannot see the project's conventions.** They live in the maintainer's
   private Claude memory (~20 `feedback-*.md` files) and in his head. Contributor PRs, and the
   agents that write them, repeat the same mistakes; 11 of the last 15 merged PRs carried no
   written review, so the conventions are enforced by the maintainer silently fixing things.
2. **Every change should leave the code better, not only fix the problem** (boy-scout rule). The
   maintainer's own changes need a check that this actually happened, not just an intention.

The deliverable is a committed, tool-neutral rules file (`GOOD_PRACTICES.md`) plus a committed
Claude skill that reviews a diff against it and sorts every finding into **fix in this PR** or
**follow-up**.

## Goals

- A contributor's agent (Claude, Copilot, Cursor, …) can find and follow the project's code
  conventions without access to anyone's private memory.
- One skill, two entry points:
  - **Own branch, before a PR** — reviews `origin/main...HEAD`.
  - **Someone else's PR** — `reviewing-code-quality <PR#>` reviews `gh pr diff <PR#>`.
- Every finding lands in exactly one bucket:
  - **In this PR** — the fix stays inside code the diff already touches.
  - **Follow-up** — worth doing, but reaches beyond the touched code.
- A one-line **verdict on whether the change leaves the code better** (Improves / Neutral /
  Degrades), with the evidence.
- Follow-ups come out as ready-to-use drafts: a WW ticket body for the maintainer, or a
  "Suggested follow-ups" PR-description section for a contributor without an ASF Jira account.

## Non-goals

- Bug hunting — `/code-review` does that.
- Applying fixes — the skill reports; the author (human or agent) applies. `/simplify` remains the
  tool that edits.
- Security review — `/security-review` + `SECURITY.md` / `THREAT_MODEL.md` own it.
- Running in CI (option C). Deferred until the rules have settled.
- Automatically mining PR review comments into rules. Too little signal today; the rules file grows
  by hand (see *How the rules grow*).
- Filing or transitioning Jira tickets. Drafts only — the ticket workflow is the maintainer's.

## Anti-goals (failure even if it "works")

- **Scope creep.** "Improve if possible" turning a ten-line fix into a sprawling PR that is hard to
  review and hard to backport to 6.x. The touched-scope boundary is the main guard.
- **Style-nit noise.** A wall of findings nobody reads. Only report what a rule in
  `GOOD_PRACTICES.md` or a named principle (SOLID, DRY, …) backs, with a concrete reason.
- **Leaking security context.** A public PR comment or follow-up that names a weakness. Anything
  that looks security-relevant is not a quality finding: stop, and route it through `SECURITY.md`.
  `GOOD_PRACTICES.md` contains no security-triage or restricted content.
- **Contradicting existing project rules.** E.g. suggesting JUnit 5 when `CLAUDE.md` forbids
  introducing Jupiter without its own ticket.

## Constraints

- Skill lives in the repo (`.claude/skills/reviewing-code-quality/`) so contributors who use Claude
  get it with a clone. Skill text is **project-neutral**: no Struts specifics, so the directory can
  be copied unchanged into another project; only `GOOD_PRACTICES.md` differs per project.
- `GOOD_PRACTICES.md` at the repo root, beside `SECURITY.md` and `THREAT_MODEL.md`; plain Markdown,
  readable by any agent.
- Built with the `superpowers:writing-skills` workflow: a baseline run on a real past PR *before*
  the skill exists, and the baseline prompt must not name the behaviour being tested.
- `.github/skills` (Copilot) is kept in step with `CLAUDE.md` changes.
- Tests in this repo are JUnit 3 or 4, never 5 (`CLAUDE.md`); JUnit 3 → 4 migration is now
  wanted, via follow-ups (see Wiring). Rules must agree with `CLAUDE.md`;
  where they overlap, `GOOD_PRACTICES.md` links to `CLAUDE.md` rather than restating it.

## Approaches considered

| # | Approach | Trade-off | Verdict |
|---|----------|-----------|---------|
| 1 | Generic skill committed in the repo + Struts rules in `GOOD_PRACTICES.md` | Copy per project, but the copy is unchanged; contributors get it | **Chosen** |
| 2 | User-level skill in `~/.claude/skills` reading any repo's `GOOD_PRACTICES.md` | One copy for all projects, but contributors don't have it — fails goal 1 | Rejected |
| 3 | No skill; `GOOD_PRACTICES.md` + `/code-review` / `/simplify` pointed at it | Cheapest, but no two-bucket triage, no "leaves code better" verdict, no follow-up drafts | Rejected |

Where it runs: **A + B** — contributors run it themselves (skill + `AGENTS.md` pointer), and the
maintainer runs it on their PR number. CI (C) later.

## Decided design

### `GOOD_PRACTICES.md` (repo root)

Each rule has the same shape so both humans and the skill can apply it:

```markdown
### <Rule name>
**Rule:** one sentence.
**Why:** the reason (the incident or cost behind it).
**In this PR:** what to do when the diff touches this.
**Follow-up:** what reaches beyond the diff and becomes a ticket (or "none").
**Example:** before/after, a few lines.
```

Seed content — distilled from the maintainer's code-style memories (only the code-convention ones;
process, mail, release and security memories stay private):

| Source memory | Rule |
|---|---|
| `core-tests-are-junit4.md` + `CLAUDE.md` Testing | In this PR: match the test class's existing style (JUnit 3 `testXxx` vs JUnit 4 `@Test`); never add Jupiter. New test classes are JUnit 4. Follow-up: migrate a touched JUnit 3 class to JUnit 4 (drop `XWorkTestCase` inheritance and carry its setup over — a real ticket, not a one-liner) |
| `feedback-no-flag-arguments.md` | No boolean flag arguments; named post-step or dedicated methods |
| `feedback-no-parameter-reassignment.md` | No parameter reassignment; use a new local |
| `feedback-no-null-guard-on-required-beans.md` | No null guard on required injected beans; inject in tests instead |
| `feedback-deprecation-needs-annotation-and-removal-ticket.md` | `@Deprecated(since, forRemoval = true)` + a removal ticket at the next major |
| `feedback-no-member-since-in-new-classes.md` | Class-level `@since` covers members of a new class |
| `feedback_no_placeholder_todos.md` | No TODOs that reference unfiled tickets |
| `prefer-struts-prefix-default-impls.md` | Default implementations are `Struts*`, not `Default*` |
| `feedback-migrate-xwork-naming-to-struts.md` | Never create `XWork*` names; rename what the change touches. Follow-up: wider renames |
| `testaction-properties-pinned-by-debugging-test.md` | Don't grow `TestAction`; push a dedicated action |
| `~/.claude/code_comments.md` | Default to no comment; the checks a comment must pass |

Plus a short general section: SOLID / DRY / small focused methods, stated as *what to look for in
a diff*, not a textbook.

*Call made during design:* the builder is the maintainer's own Claude session, which may read
those memory files and distils them into rule text; the maintainer reviews the seed text before
commit — memory files are written for an agent, the public file is for contributors. The seed
text is written before the baseline run, so the baseline tests against real rules.

A final **Follow-up tickets** section holds the project's ticket conventions (tracker, `WW-` key,
issue type, the Component vocabulary, fix version left blank), so the skill stays project-neutral.

### The skill — `.claude/skills/reviewing-code-quality/SKILL.md`

Process (project-neutral):

1. **Find the diff.** No argument → `git diff origin/<default>...HEAD`. PR number → `gh pr diff <N>`
   and `gh pr view <N>` for title/description/author. Docs-only diff → say so and stop.
2. **Read the rules.** `GOOD_PRACTICES.md`, then `CLAUDE.md` / `AGENTS.md` for overlapping rules.
   No `GOOD_PRACTICES.md` → review against general principles only and say the file is missing.
3. **Establish the touched scope.** For each changed file: the methods/classes the hunks fall in.
   For a changed test, the whole test class counts as touched for *style consistency* only.
4. **Review.** For each finding: the rule (or principle) it breaks, location, why it matters here,
   and the bucket:
   - **In this PR** if the fix stays inside the touched scope and doesn't change behaviour beyond
     the PR's purpose.
   - **Follow-up** otherwise — including any fix that would touch untouched files, change public
     API, or need a backport decision.
5. **Security tripwire.** A finding that looks security-relevant is removed from the output; the
   reviewer is told privately (in the session) to follow `SECURITY.md`. Never written into a PR
   comment or follow-up text.
6. **Verdict.** Improves / Neutral / Degrades, one line of evidence. On the *own-branch* entry with
   Neutral: name the one in-scope improvement most worth making, or state that none is.
7. **Output** (below). The skill does not edit code, post comments, or file tickets.

Output shape:

```markdown
## Code quality review — <branch or PR #N>
**Verdict:** Improves | Neutral | Degrades — <evidence>

### Fix in this PR
1. `path/File.java:42` — <rule> — <what and why> — <suggested change>

### Follow-ups
1. <title> — <scope> — <why it's worth doing>

### Suggested follow-ups (paste-ready)
<a block to paste into the PR description or a review comment>

### Ticket drafts
<one per follow-up, in the format from GOOD_PRACTICES.md "Follow-up tickets"; omitted when that section is missing>
```

*Call made during design:* both draft forms are produced every time, from the same follow-up list,
instead of switching on entry point or guessing who runs it. A contributor ignores the ticket
drafts; the maintainer reviewing a contributor PR can file one directly.

Empty buckets say "none" — a clean pass is worth stating.

### Wiring

- `AGENTS.md` — under "Rules for AI Agents": read `GOOD_PRACTICES.md` before writing code; Claude
  users run the `reviewing-code-quality` skill before opening a PR.
- `CLAUDE.md` — one line pointing to `GOOD_PRACTICES.md` and the skill. **Testing policy changes**
  (decided 2026-12-08): "neither is being migrated away from" becomes "new test classes are JUnit 4;
  JUnit 3 classes move to JUnit 4 through follow-up tickets". Jupiter stays out.
- `.github/skills/code-review/SKILL.md` — the same Testing-policy sentence, in step with `CLAUDE.md`.
- `CONTRIBUTING.md` — a line for human contributors pointing at `GOOD_PRACTICES.md`.
- `.github/skills/` — Copilot instructions point at `GOOD_PRACTICES.md`.
- `~/.claude/pr_guideline.md` (maintainer's own, outside the repo) — a "Quality review before
  opening" step, run **before** `/security-review`, so the security review sees the final diff.
  *Call made during design:* in scope, but as a separate step outside the PR, applied only after
  the maintainer approves that exact edit. The same ordering is also stated in `AGENTS.md` so
  contributors get it without the global file.

### How the rules grow

Manual. When the maintainer corrects a contributor or an agent on a convention, the correction
becomes a rule in `GOOD_PRACTICES.md` (in the same PR or a `docs:` follow-up). A code-convention
memory that gets promoted to the file is pruned from memory to a pointer.

## Left to the builder

- Exact wording of `SKILL.md` and its `description` trigger line (per `writing-skills`).
- Which past PRs to use for the baseline and pressure tests — pick at least one contributor PR and
  one of the maintainer's own, ideally one where a JUnit 3 test class was extended.
- The general-principles section's length and examples.
- Whether the Copilot pointer is a new file under `.github/skills` or an edit to the existing
  `code-review` one.
- The pressure test on an extended JUnit 3 class must expect: "match JUnit 3 style" in this PR,
  and a "migrate to JUnit 4" follow-up with a ticket draft.
