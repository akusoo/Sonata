Slice: i51-a
Branch: claude/i51-a-headset-autoplay-service
Depends on: nothing. Runs after i49-a and i50-a if they are still open (shared file `PreferencesRepository.kt`).
Parallel with: none.
Issue: #51 (Refs #51 in the PR; i51-b closes it).
Gate: automated (docs/WORKFLOW.md). The real behaviour (headphones plugged in, Bluetooth connecting, Android 12+ background limits) can only be checked on Fadli's phone: say so in the status file.

I51-A AUTO-PLAY WHEN HEADPHONES CONNECT, LIMITED VERSION (service side)

WHAT FADLI WANTS, AND WHAT HE ACCEPTED (issue #51, 2026-10-23)
Music resumes the current queue when wired, USB or Bluetooth headphones connect. A Settings switch, default OFF. Never start when another app is playing, never start with an empty queue.
Fadli chose the LIMITED version: no new permission. It works only while Sonata's process is alive (app open, or paused recently with the notification still there). When the process is dead nothing happens, by design: no manifest receiver, no BLUETOOTH_CONNECT, no ACTION_HEADSET_PLUG (cannot be manifest-registered on API 26+). Do not try to work around this.

PREFERENCE (data/prefs/PreferencesRepository.kt)
- `autoPlayOnHeadset: Flow<Boolean>`, default false, and `suspend fun setAutoPlayOnHeadset(enabled: Boolean)`. Same pattern as the other keys. Test it like the existing preference tests.

DECISION (pure, new file playback/HeadsetAutoPlay.kt)
- A pure function, test-first, e.g. `shouldAutoPlay(enabled, headsetWasConnected, headsetIsConnected, queueSize, isPlaying, otherAppPlaying): Boolean`.
  True only when: enabled, a headset output went from none to at least one (a transition, not "a second device was added while one was already there"), queue not empty, Sonata not already playing, and no other app playing.
- A pure classifier `isHeadsetOutput(type: Int, sdkInt: Int)`: TYPE_WIRED_HEADSET, TYPE_WIRED_HEADPHONES, TYPE_USB_HEADSET, TYPE_BLUETOOTH_A2DP, and TYPE_BLE_HEADSET on API 31+. Not the phone speaker, not TYPE_BLUETOOTH_SCO alone (calls), not HDMI.
- Tests: each rule above flips the answer; the transition rule; the classifier per type and the BLE API gate.

SERVICE (playback/PlaybackService.kt)
- Register an `AudioDeviceCallback` (`AudioManager.registerAudioDeviceCallback`, main handler) in onCreate, unregister in onDestroy. Only output devices (`isSink`).
- `onAudioDevicesAdded` is called once right after registering with every device already connected: treat that first call as the starting state, never as a connection (otherwise opening the app with earphones in would start music). Track "headset connected" from the device list.
- On a real transition: read the preference (`first()` in a small service scope cancelled in onDestroy, or a collected field; your call), check `player.mediaItemCount`, `player.isPlaying`, `AudioManager.isMusicActive()` (other app), then call the pure decision. If true: if the player is IDLE (after a stop) `prepare()`, then `play()`. Media3's own audio focus handling stays on.
- Bluetooth often reports several device entries (A2DP plus BLE or SCO) within a second: trigger at most once per connection.
- Android 12+ may refuse to start the foreground service from the background. Media3 1.5.1 reports this through `MediaSessionService.Listener.onForegroundServiceStartNotAllowedException` (check the exact API in 1.5.1; no version bump). In that case pause again and log; never crash, never leave sound playing without a notification. Name this in the status file as unverified.
- Keep the callback code thin; the logic lives in the pure functions. Dispatcher injection for any `combine`/`flowOn` (hard rule).

DONE MEANS
- Unit tests for the decision, classifier and preference, written first. `ci` green.
- With the preference on (set from a test or adb for now; the Settings row is i51-b), plugging in headphones while Sonata is alive with a paused queue resumes it.
- `docs/status/i51-a.md` lists the device-only checks: wired, Bluetooth, app open, app paused a few minutes ago, Android 12+ background refusal, another app playing.
- `docs/ARCHITECTURE.md`: one short paragraph under playback describing the headset callback and its limit (process alive only, no extra permission).
- `docs/ROADMAP.md`: tick i51-a.

ASSUMPTIONS (PM, 2026-10-23)
- "Antrean terakhir" means the queue the player holds right now. The queue is not saved across process death today, and the limited version does not need it to be.
- No user feedback (toast) when auto-play is refused; it just does nothing.
