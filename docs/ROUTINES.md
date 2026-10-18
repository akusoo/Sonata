# Sonata - Routines (setup by Fadli, once)

Sessions cannot create Routines, so Fadli sets them up in Claude Code on the web. All three use the environment "Sonata Android" and the repo akusoo/Sonata. Do this after the commits are pushed and the repo settings, the ruleset and the four signing secrets (SIGNING_KEYSTORE_B64, SIGNING_KEYSTORE_PASSWORD, SIGNING_KEY_ALIAS, SIGNING_KEY_PASSWORD) are in place.

Prerequisites: the Claude GitHub App is installed on akusoo/Sonata (needed for GitHub event triggers). Routines can only push to `claude/`-prefixed branches by default, which matches WORKFLOW.md; leave "Allow unrestricted branch pushes" off.

Daily run limits depend on the plan (Pro 5, Max 15, Team 25). One issue normally costs two runs (PM and engineer). Check the numbers after the first week.

## 1. First run is auto-1, by hand

Start a normal Claude Code cloud session on akusoo/Sonata with the environment "Sonata Android" and the prompt: "Run auto-1 now. Follow docs/WORKFLOW.md." Nothing else can start before auto-1 is merged. (A hand-started session is not a Routine run; it most likely does not count against the daily Routine limit.)

## 1b. Optional: see a Friday run on another day

After auto-1 is merged, start a normal session with the prompt: "Act as the Friday engineer per docs/WORKFLOW.md. I (Fadli) explicitly override the Friday rule for this one run. Work only slice 3c-12, then stop and do not chain." This shows what a besar run produces without waiting for Friday. It does release a new APK to the phone.

## 2. Routine "Sonata PM"

Triggers (a Routine accepts only one GitHub trigger):
- GitHub event: Issues, opened.
- Schedule: weekly, Friday (Fadli set 07:00 Asia/Jakarta; late afternoon makes the summary more complete).

To continue a triage after answering a `needs-fadli` question, start a session by hand: "Continue triage of issue #N, I answered." Otherwise the Friday sweep picks it up.

Prompt:

    You are the PM for the Sonata Android app (repo akusoo/Sonata). Read CLAUDE.md and docs/WORKFLOW.md first and follow the role "PM session" and the section "PM steps" exactly. You never edit application source, tests, CI or release workflows.
    Decide from the triggering event what to do:
    - Issue opened: triage that issue.
    - Manual start that names an issue (for example "Continue triage of issue #N, I answered"): read the whole thread and continue the triage of that issue.
    - Scheduled run (Friday): first sweep. Continue the triage of every open issue labelled needs-fadli whose newest comment is from akusoo (Fadli). Triage any open issue that has no plan comment and none of the labels siap-kecil, siap-besar, needs-fadli, perlu-pm, wontfix. Then write the weekly summary as a comment on the pinned issue "Ringkasan mingguan": what was released this week, what is blocked, what waits for Fadli. Plain Indonesian, short.
    If docs/PAUSE exists on origin/master or any open issue is labelled pause, stop without changes. Write everything Fadli reads in plain, friendly Indonesian.

## 3. Routine "Sonata engineer"

Triggers:
- GitHub event: Issues, labeled.

Prompt:

    You are the engineer for the Sonata Android app (repo akusoo/Sonata). Read CLAUDE.md and docs/WORKFLOW.md first and follow the role "Engineer session", "The queue", "Engineer steps", the quality gate and the hard rules exactly.
    You were started by a label event. If the label that was just added is not siap-kecil, stop immediately and change nothing. If docs/PAUSE exists on origin/master or any open issue is labelled pause, stop. If a claude/* pull request is open, stop. Otherwise work the next eligible siap-kecil item, one item only, and at the end chain to the next waiting item as WORKFLOW.md describes.
    If this prompt was extended with the text "Run auto-1 now.", do only auto-1 (docs/handoffs/auto-1-autonomy-bootstrap.md).

## 4. Routine "Sonata engineer Friday"

Triggers:
- Schedule: weekly, Friday (Fadli set 04:00 Asia/Jakarta). Each run does one slice and then ends. Without chaining (section 5), add more Friday schedule times, for example 06:00 and 08:00, so three slices fit in one Friday; a run that finds an open claude/* PR stops by itself.

Prompt:

    You are the engineer for the Sonata Android app (repo akusoo/Sonata). Read CLAUDE.md and docs/WORKFLOW.md first and follow the role "Engineer session", "Friday rule", "The queue", "Engineer steps", the quality gate and the hard rules exactly.
    Today is Friday (Asia/Jakarta) if you were started by the schedule. Work the next eligible siap-besar item or ROADMAP slice, one slice only, then chain to the next one as WORKFLOW.md describes. If nothing besar is waiting, sweep one waiting siap-kecil item. If docs/PAUSE exists on origin/master or any open issue is labelled pause, stop. If a claude/* pull request is open, stop.

(The two engineer Routines may be one Routine with two triggers: the label event and the Friday schedule. Two Routines make the Friday rule harder to break by accident.)

## 5. Optional: chaining between runs

So that one engineer run can start the next without waiting for the Friday sweep: open the Sonata engineer Routine, add an API trigger, and copy the URL and the token (the token is shown once). Add them to the environment "Sonata Android" as secret variables `SONATA_ENGINEER_FIRE_URL` and `SONATA_ENGINEER_FIRE_TOKEN`. The environment's network access must allow that host. Never put these values in the repo. Without them everything still works; leftover items just wait for the next label event or the Friday sweep.

## 6. Check once, after the first PM run

- Does the label the PM adds actually start the engineer Routine? Bot-made label changes may not produce an event. If they do not, use section 5 and let the PM call the engineer endpoint after labelling.
- Does the Issues trigger offer a label filter? If yes, filter the engineer on `siap-kecil` to save runs. If no, the prompt's first lines make an unrelated run stop within a minute.
- First real item after auto-1: an obviously trivial issue (one string), to prove the whole loop (issue, PM, engineer, ci, merge, release, Obtainium) before the big slices run.
