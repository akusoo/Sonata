Slice: i133-a
Branch: claude/i133-a-release-mirror
Issue: #133. Not the last slice: PR body uses `Refs #133`.
Depends on: nothing.
Gate: the automated gate in docs/WORKFLOW.md. No app code, no Room change, no new dependency. This changes the release workflow: say so in the PR and the status file.

I133-A MIRROR EACH RELEASE TO THE PUBLIC REPO akusoo/Sonata-releases

BACKGROUND
Issue #133 (Fadli, 2026-11-29): in-app updates (check, download, install), the source repo akusoo/Sonata stays private, and friends with test builds must be able to update without a token. Decision: every signed release APK is also published to a public, APK-only repo `akusoo/Sonata-releases`. The app (i133-b/c) and Obtainium read that repo anonymously. Fadli creates the repo and the secret himself (steps are in the issue); no session can create a repo.

SCOPE
1. `.github/workflows/release.yml`: after "Publish GitHub Release", add a step "Mirror to Sonata-releases" that runs only when the secret `SONATA_RELEASES_TOKEN` is non-empty (pass it as an env var and test it in the shell; `if:` cannot read secrets directly). It runs `gh release create "v$VERSION_NAME" "sonata-$VERSION_NAME.apk" --repo akusoo/Sonata-releases --title "Sonata $VERSION_NAME" --notes-file notes.md` with `GH_TOKEN` set to that secret. No `--target`: the public repo has its own default branch, and the tag is created there.
2. Missing secret: `echo "::warning::SONATA_RELEASES_TOKEN not set; release not mirrored to akusoo/Sonata-releases."` and exit 0. A mirror failure (repo missing, token expired) is also a warning, never a failed release: the private release and Obtainium's existing setup must keep working. Use `continue-on-error: true` on the step as well as the shell guard.
3. Same tag, same APK file name, same notes as the private release, so the app can compare `tag_name` (`v0.2.N`) with its own versionName.
4. Never print the token, never commit it. The workflow keeps `permissions: contents: write` for the private repo; the public repo is written only with the PAT.
5. README: one short paragraph "Updates" saying releases are mirrored to `akusoo/Sonata-releases` (public, APKs only), which is the address for Obtainium and for friends.

TESTS
- No app logic. Validate the YAML (CI already parses workflows when it runs; additionally run `actionlint` if available, otherwise a careful read). `ci` must stay green.

DONE MEANS
- `ci` green. After the merge the release run is green; check its log: either the mirror step published (secret present) or it printed the warning (secret absent). Report which one in the issue comment.
- `docs/status/i133-a.md`: what changed, that release behaviour changed (one extra publish step), and whether the first mirror actually ran.
- ROADMAP tick of i133-a. `## Catatan rilis` e.g. "Setiap rilis sekarang juga terbit di repo publik Sonata-releases, supaya app dan teman penguji bisa update tanpa token."

ASSUMPTIONS (PM)
- Repo name `akusoo/Sonata-releases`, secret name `SONATA_RELEASES_TOKEN` (fine-grained PAT, only that repo, Contents read/write). If Fadli names them differently he will say so in the issue.
- Old releases are not back-filled; the first mirrored release is the first one after this merge.
