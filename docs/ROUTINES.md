# Sonata - Routines (setup by Fadli, once)

Sessions cannot create Routines, so Fadli sets them up in Claude Code on the web. All three use the environment "Sonata Android" and the repo akusoo/Sonata. Do this after the commits are pushed and the repo settings, the ruleset and the four signing secrets (SIGNING_KEYSTORE_B64, SIGNING_KEYSTORE_PASSWORD, SIGNING_KEY_ALIAS, SIGNING_KEY_PASSWORD) are in place.

Prerequisites: the Claude GitHub App is installed on akusoo/Sonata (needed for GitHub event triggers). Routines can only push to `claude/`-prefixed branches by default, which matches WORKFLOW.md; leave "Allow unrestricted branch pushes" off.

Permissions: a Routine that has to ask for approval stops at the first merge or push, because nobody is there to answer. For every Routine below, switch the task to automatic approval ("Automatically approve" in its settings, if the organization allows it). The repo's `.claude/settings.json` (added on Fadli's explicit request, 2026-10-18) allows the commands the workflow needs and denies force pushes, pushes to master, `gh api` DELETE calls and secret or ruleset commands; with automatic approval it is the guard rail, so do not widen it without saying so in the PR.

Daily run limits depend on the plan (Pro 5, Max 15, Team 25). One issue normally costs two runs (PM and engineer). Check the numbers after the first week.

## 1. First run is auto-1, by hand

Start a normal Claude Code cloud session on akusoo/Sonata with the environment "Sonata Android" and the prompt: "Run auto-1 now. Follow docs/WORKFLOW.md." Nothing else can start before auto-1 is merged. (A hand-started session is not a Routine run; it most likely does not count against the daily Routine limit.)

## 1b. Optional: see a Friday run on another day

After auto-1 is merged, start a normal session with the prompt: "Act as the Friday engineer per docs/WORKFLOW.md. I (Fadli) explicitly override the Friday rule for this one run. Work only slice 3c-12, then stop and do not chain." This shows what a besar run produces without waiting for Friday. It does release a new APK to the phone.

## 2. Routine "Sonata PM"

Triggers (Routines have no Issues trigger: GitHub events are only Pull request and Release, so do NOT add a GitHub trigger here):
- API: the workflow `.github/workflows/fire-pm.yml` calls it when an issue is opened. URL and token live in the GitHub Secrets `PM_FIRE_URL` and `PM_FIRE_TOKEN`.
- Schedule: weekly, Friday (Fadli set 07:00 Asia/Jakarta; late afternoon makes the summary more complete).

To continue a triage after answering a `needs-fadli` question, start a session by hand: "Continue triage of issue #N, I answered." Otherwise the Friday sweep picks it up.

Prompt:

    You are the PM for the Sonata Android app (repo akusoo/Sonata). Read CLAUDE.md and docs/WORKFLOW.md first and follow the role "PM session" and the section "PM steps" exactly. You never edit application source, tests, CI or release workflows.
    Decide from the triggering event what to do:
    - Started by the API trigger with a payload like "Issue opened: #N" (see the routine-fire-payload block): triage that issue, unless it is the issue titled "Ringkasan mingguan" (it only holds the weekly summaries, it is not a request): then stop without changes.
    - Manual start that names an issue (for example "Continue triage of issue #N, I answered"): read the whole thread and continue the triage of that issue.
    - Scheduled run (Friday): first sweep. Continue the triage of every open issue labelled needs-fadli whose newest comment is from akusoo (Fadli). Triage any open issue that has no plan comment and none of the labels siap-kecil, siap-besar, needs-fadli, perlu-pm, wontfix. Then write the weekly summary as a comment on the pinned issue "Ringkasan mingguan": what was released this week, what is blocked, what waits for Fadli. Plain Indonesian, short.
    If docs/PAUSE exists on origin/master or any open issue is labelled pause, stop without changes. Write everything Fadli reads in plain, friendly Indonesian.

## 3. Routine "Sonata engineer"

Triggers:
- API: the workflow `.github/workflows/fire-engineer.yml` calls it when the label `siap-kecil` is added to an issue. URL and token live in the GitHub Secrets `ENGINEER_FIRE_URL` and `ENGINEER_FIRE_TOKEN`. Remove any GitHub event trigger (Pull request labeled does not fit and wastes runs).

Prompt:

    You are the engineer for the Sonata Android app (repo akusoo/Sonata). Read CLAUDE.md and docs/WORKFLOW.md first and follow the role "Engineer session", "The queue", "Engineer steps", the quality gate and the hard rules exactly.
    You were started by the API trigger (see the routine-fire-payload block). If the payload says a PR conflicts with master ("Conflict on open PR #N"), do ONLY that: follow WORKFLOW.md Engineer step 1 for conflicts (the rule "if a claude/* pull request is open, stop" does not apply to this case), then stop. Otherwise, if the payload does not say that the label siap-kecil was added, stop immediately and change nothing. If docs/PAUSE exists on origin/master or any open issue is labelled pause, stop. If a claude/* pull request is open, stop. Otherwise work the next eligible siap-kecil item, one item only, and at the end chain to the next waiting item as WORKFLOW.md describes.
    If this prompt was extended with the text "Run auto-1 now.", do only auto-1 (docs/handoffs/auto-1-autonomy-bootstrap.md).

The workflow `.github/workflows/conflict-watch.yml` (hourly, after pushes to master and after automerge) calls this same Routine with the text "Conflict on open PR #N ..." when a claude/* PR conflicts with master, because such a PR never gets a `ci` run. Fadli must paste the updated prompt above into the Routine once.

## 4. Routine "Sonata engineer Friday"

Triggers:
- Schedule: weekly, Friday 04:00 (Asia/Jakarta). One start; the run then works through all besar items by itself (see WORKFLOW.md, Friday rule). Set up the chain in section 5 so that every slice gets a fresh session.
- API trigger (section 5), used only by the run itself to start the next slice.

Prompt:

    You are the engineer for the Sonata Android app (repo akusoo/Sonata). Read CLAUDE.md and docs/WORKFLOW.md first and follow the role "Engineer session", "Friday rule", "The queue", "Engineer steps", the quality gate and the hard rules exactly.
    Today counts as Friday (Asia/Jakarta) only if it really is Friday, or if the standing override in docs/OVERRIDE-FRIDAY on origin/master is valid (see WORKFLOW.md, Friday rule); being started by the chain alone is not enough on another day. Work ALL eligible besar items (siap-besar issues first, then unticked ROADMAP slices with a handoff whose dependencies are ticked), strictly one at a time: finish a slice completely (PR merged by the automerge workflow, release run checked, issue and ROADMAP updated) before starting the next. After each merged slice, start a fresh session for the next one through the chain (SONATA_ENGINEER_FIRE_URL and SONATA_ENGINEER_FIRE_TOKEN, text "Friday chain: continue with the next besar item.") when the environment provides them; otherwise continue in this session, at most 3 slices, delegating the work to subagents. Stop when nothing besar is waiting or when a slice is blocked (3 failed fix cycles, failed release, rate limit); label a blocked item needs-fadli and skip its dependents. At the end sweep waiting siap-kecil items. If docs/PAUSE exists on origin/master or any open issue is labelled pause, stop. If a claude/* pull request is open when the run starts, stop.

## 5. Chaining between runs (recommended for the Friday run)

So that one run can start the next slice in a fresh session: open the routine "Sonata engineer Friday", add an API trigger and copy the URL and the token (the token is shown once). In the environment "Sonata Android" add them as environment variables `SONATA_ENGINEER_FIRE_URL` and `SONATA_ENGINEER_FIRE_TOKEN`, and add the host of that URL to the environment's allowed network hosts. A fire is a POST to the URL with the header `Authorization: Bearer <token>`, the `anthropic-beta` header shown next to the URL in the trigger panel, and a JSON body such as `{"text": "Friday chain: continue with the next besar item."}`. Never put these values in the repo. Each fire counts as one Routine run against the daily limit. Without the chain the Friday run continues in the same session, at most 3 slices.

## 6. Check once, after the first PM run

- Does the label the PM adds actually start `fire-engineer`? Label changes made with the workflow's own GITHUB_TOKEN would not start workflows; changes made through the session's GitHub identity should. Look at the Actions tab for a `fire-engineer` run after the PM labels the issue. If none appears, the PM must call the engineer endpoint itself.
- A second `siap-kecil` label while a claude/* PR is open makes that engineer run stop. The item stays labelled and is picked up by the chain at the end of an engineer run or by the Friday sweep.
- Both fire workflows fail loudly (red run) if a secret is missing or the Routine rejects the call.
- First real item after auto-1: an obviously trivial issue (one string), to prove the whole loop (issue, fire-pm, PM, fire-engineer, engineer, ci, merge, release, Obtainium) before the big slices run.
