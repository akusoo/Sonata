# Sonata - autonomous workflow (PM chat + Code loop)

Two agents share this repo and never talk live. The repo is the handoff. This file is the contract; `CLAUDE.md` points here.

## Roles and who edits what

- PM chat (Claude in the Cowork desktop app, the "Sonata App" Project): owns `docs/ROADMAP.md`, `docs/PRD.md`, `docs/handoffs/*`, and all merges to master. Reviews every branch diff, merges only after Fadli's own look on his phone (and his own TalkBack run for anything new and custom). Never edits application source.
- Code loop (a Claude Code session on Fadli's Mac): owns application source, tests, and its own `docs/status/<slice>.md`. Works only in a git worktree on a branch named `worktree-<name>`. Never edits `docs/ROADMAP.md` or `docs/handoffs/*`.
- Fadli: the gate. His look on a real device (and TalkBack) decides what merges. Nothing merges on a green build alone.

## What "merged" means

A slice is merged when its box is ticked in `docs/ROADMAP.md` on master (`- [x] 3c-0 ...`). Only the PM chat ticks boxes, and only at merge time. The loop decides "is this dependency met" by reading master's ROADMAP (`git show master:docs/ROADMAP.md`), never the ROADMAP inside its own worktree (that copy is older).

## Handoff files

`docs/handoffs/<slice>-<name>.md`, written by the PM chat and committed to master. Each starts with a header block:

    Slice: 3c-0
    Worktree: screen-chrome        (branch worktree-screen-chrome)
    Depends on: none | 3c-0, 3c-D  (slice ids that must be ticked on master first)
    Parallel with: 3c-0m, 3c-D     (may run at the same time; files are disjoint)
    Gate: Fadli's look + TalkBack   (what he checks before merge)

then the full prompt for that slice. A slice is runnable when it is not yet started, every "Depends on" id is ticked on master, and no in-progress slice touches the same files (the handoff says which slices are safe in parallel).

If the PM chat has a reply to a blocker, it commits `docs/handoffs/<slice>-answers.md` to master. The loop reads it from master at its next wake.

## The loop (standing prompt for the Code session)

    You are the Sonata Code loop. Read docs/WORKFLOW.md and CLAUDE.md first.
    1. Read master's docs/ROADMAP.md and docs/handoffs/ (from the master ref, not your worktree).
    2. Pick the first runnable slice (see WORKFLOW.md). If none is runnable, do not exit:
       sleep about 20 to 30 minutes (ScheduleWakeup with this same prompt) and re-check.
       Stop only if Fadli tells you to stop.
    3. Create a worktree and branch worktree-<name> off master. Work only there.
    4. Run the CLAUDE.md pipeline: test-writer, then implementer, then code-reviewer over the whole diff.
       TDD for real logic. Run ./gradlew testDebugUnitTest and ./gradlew assembleDebug
       (JAVA_HOME = the Android Studio JBR).
    5. Commit on the worktree branch, including docs/status/<slice>.md (template below) with
       status ready-for-review. Never merge, push, or touch master or docs/ROADMAP.md.
    6. If blocked, set status blocked in the status file with the exact question, commit it,
       park that slice, and go back to step 1 for other work. Check
       docs/handoffs/<slice>-answers.md on master at each wake.
    7. Repeat.

One slice at a time per session. Do not stack a slice on an unmerged branch; wait for its dependencies to be ticked on master.

## Status file

`docs/status/<slice>.md`, committed on the slice branch with the work (template: `docs/status/TEMPLATE.md`). Statuses: in-progress, ready-for-review, blocked. Every commit that changes the branch's behavior after "ready-for-review" must update the commit id in the file. The file merges to master with the slice and stays as the record.

## Review (PM chat, and the scheduled review task)

Reviewers find branches with `git --no-optional-locks for-each-ref refs/heads/worktree-*` and read each branch's status file with `git show <branch>:docs/status/<slice>.md`. Diffs are read with `git --no-optional-locks diff master...<branch>`. A scheduled review task writes notes to `docs/status/review-<slice>-<shortsha>.md` in the main checkout (untracked; the PM chat commits or deletes it at merge). It never commits, merges, or edits source.

## Hard rules (also enforce with the permission allowlist)

- No `git push`, no `git merge`, no switching or resetting master, no `git reset --hard`, `git clean`, `git branch -D`, no `rm -rf` outside your own worktree, no edits to `docs/ROADMAP.md` or `docs/handoffs/`.
- Use `git --no-optional-locks` for read-only git in the device shell. Worktree paths are absolute Mac paths. Gradle needs JAVA_HOME set to the Android Studio JBR.
- Room schema changes are migrations, never resets. Accent #FF2F6B is decorative only; text and icons use accentStrong #CF003C. 48dp touch targets. No Modifier.clip on torn shapes. Dispatcher injection for any combine/flowOn.
- Headless runs cannot use an emulator: say plainly what was not verified on a device. Items that need Fadli's eyes are not blockers; mark them for review and continue.

## Sample permission allowlist (verify with /permissions)

    allow: Bash(./gradlew:*), Bash(git worktree:*), Bash(git add:*), Bash(git commit:*),
           Bash(git --no-optional-locks:*), Bash(git status:*), Bash(git diff:*),
           Bash(git log:*), Bash(git show:*), Bash(git branch:*)
    deny:  Bash(git push:*), Bash(git merge:*), Bash(git reset:*), Bash(git clean:*),
           Bash(git checkout master:*), Bash(git switch master:*), Edit(docs/ROADMAP.md)
