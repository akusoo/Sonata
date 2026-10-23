Slice: i49-a
Branch: claude/i49-a-replaygain-playback
Depends on: nothing on master.
Parallel with: none. i49-b (Settings row) runs after this one, never at the same time (both read `PreferencesRepository`).
Issue: #49 (Refs #49 in the PR, not Closes: i49-b is the last slice).
Gate: automated (docs/WORKFLOW.md). Whether the volume actually evens out can only be heard on Fadli's phone; say so in the status file.

I49-A REPLAYGAIN IN PLAYBACK (read tags, apply gain, saved mode)

WHAT FADLI WANTS (issue #49)
Songs from many sources jump in loudness on shuffle. Sonata reads the ReplayGain tags (track and album) that a file already has and adjusts the volume while playing. Files without tags play unchanged. No clipping. No network, no new dependency, no loudness analysis of our own (separate future issue), and no scan of the whole library at cold start.

This slice is the engine and the saved setting. Default mode is TRACK, so after this slice normalization is already on, before any Settings UI exists. i49-b adds the Settings row.

PART 1 - PURE LOGIC (write the tests first)
In `playback/` (for example `ReplayGain.kt`):
- `enum class ReplayGainMode { OFF, TRACK, ALBUM }`.
- `data class ReplayGainInfo(trackGainDb: Float?, trackPeak: Float?, albumGainDb: Float?, albumPeak: Float?)`.
- Tag value parser: accepts the usual spellings, e.g. "-7.53 dB", "-7.53dB", "+2.10 dB", " -7.53 ", "-7,53 dB" (comma decimal); peaks like "0.988525" or "1.2". Returns null for garbage, empty, NaN/infinite, and absurd values (gain outside -60..+60 dB, peak <= 0). Key matching is case-insensitive (`REPLAYGAIN_TRACK_GAIN`, `replaygain_track_gain`, ...).
- Choice: TRACK uses track gain/peak, falling back to album when the track tag is missing; ALBUM uses album gain/peak, falling back to track; OFF and "no gain tag at all" mean no change (linear factor exactly 1.0).
- Linear factor = 10^(gainDb / 20), then clipping guard: if a peak is known, factor = min(factor, 1 / peak); if no peak is known, factor = min(factor, 1.0) (no positive boost without a peak). Negative gains always apply in full.
- Tests: each spelling above; garbage -> null; TRACK/ALBUM fallbacks; OFF -> 1.0; -6.02 dB -> ~0.5; +3 dB with peak 0.9 -> 1/0.9; +3 dB with peak 0.5 -> 10^(3/20); +3 dB without peak -> 1.0; peak > 1 with a negative gain -> min of both.

PART 2 - READING THE TAGS FROM MEDIA3 METADATA
- Media3 1.5.1 (already pinned) extracts the tags itself while it prepares an item, so there is no separate file read and nothing at cold start. A pure-ish function `replayGainInfoFrom(metadata: List<Metadata>)` (or from one `Metadata`) walks the entries:
  - MP3 ID3v2: `TextInformationFrame` with id "TXXX" and `description` = the key; value from `values` (first) - check the field names in 1.5.1.
  - FLAC / Ogg / Opus: `VorbisComment` (key, value).
  - Other formats Media3 hands over the same way (for example MP4 `MdtaMetadataEntry` / iTunes `----` freeform atoms) only if they come out as plain key/value entries without extra work; otherwise leave a `// TODO` and list them in the status file as not supported.
  - Opus `R128_TRACK_GAIN` / header output gain: not in this slice; `// TODO` + status file.
- Where the metadata comes from: the `Format.metadata` of the selected audio track (`Player.Listener.onTracksChanged` -> `Tracks.groups`, audio type, selected), inside `PlaybackService`. Tests: Robolectric-free unit tests building `Metadata` with these entry types.

PART 3 - APPLYING THE GAIN (playback/, PlaybackService.kt)
- A `ReplayGainAudioProcessor : BaseAudioProcessor` that multiplies PCM samples by the current factor. Support `C.ENCODING_PCM_16BIT` (clamp to Short range) and `C.ENCODING_PCM_FLOAT`; for any other encoding `onConfigure` returns `AudioFormat.NOT_SET` (inactive, pass-through). When the factor is exactly 1.0 it should be a cheap pass-through. The factor is set from the main thread and read on the playback thread: use a `@Volatile` field (or atomic), no locks in the audio path.
- Wire it in through a `DefaultRenderersFactory` subclass overriding `buildAudioSink(...)` to return `DefaultAudioSink.Builder(context).setAudioProcessors(arrayOf(processor))...build()`, passed to `ExoPlayer.Builder(this, renderersFactory)`. Keep everything else in the player setup as it is (audio attributes, focus, noisy, wake mode, audio session id from i16, the effects broadcasts). Do NOT enable offload, float output or anything that changes the output path. Not `player.volume`: it cannot boost above 1.0 and is the same knob other things may use.
- On `onTracksChanged` (and when the mode changes) compute the factor for the current item and set it on the processor. Accept that at an automatic track change the new factor can land a fraction of a second after the new song starts (the sink still holds a little of the old one); write that in a code comment and the status file. Do not build anything heavier for it in this slice.
- If the processor or the tag read throws, log and play at factor 1.0. Never stop playback because of ReplayGain.

PART 4 - THE SAVED MODE (data/prefs/)
- `PreferencesRepository`: `val replayGainMode: Flow<ReplayGainMode>` (default TRACK; unknown stored value -> TRACK) and `suspend fun setReplayGainMode(mode)`, new key `replay_gain_mode` as a string, same style as `sortOrder`. Tests in `PreferencesRepositoryTest` with the real temp-file DataStore (default, round trip, unknown value).
- `PlaybackService` collects that flow in a scope tied to the service's lifetime (cancel in `onDestroy`) and applies a change to the item that is playing right away. Read `preferencesRepository` from `SonataApplication` like `audioSessionProvider`. The first read must not block `onCreate`; until it answers, use TRACK.

DONE MEANS
- A tagged MP3 or FLAC plays at its ReplayGain level; an untagged file plays exactly as before; loud masters are turned down, quiet tracks are boosted only as far as their peak allows.
- No new dependency, no network, no change to cold start work, no Room change.
- Unit tests for parser, choice, factor, metadata walk and preference are written first and pass; `ci` green.
- `docs/status/i49-a.md` says plainly that the audible result, the short lag at track changes, and the formats actually tested need Fadli's phone. `docs/ARCHITECTURE.md` gets a short paragraph on the audio processor pattern (where it is wired, threading rule).
- Tick `i49-a` in `docs/ROADMAP.md`.

ASSUMPTIONS (PM, 2026-10-23)
- TRACK falls back to album gain and ALBUM to track gain when one is missing (common player behaviour).
- No peak tag -> no positive gain at all (safe side of "batasi gain positif"). No pre-amp setting.
- Mode is stored as a preference; there is nothing to migrate.
