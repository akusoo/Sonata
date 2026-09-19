package com.fadhli.sonata.ui.theme

import androidx.compose.ui.graphics.Color

// Concept C ("Deconstructed") — fixed light ink-on-newsprint palette.
// See docs/PRD.md's Aesthetic principle for the source tokens.
val SonataPaper = Color(0xFFE9E6DF)
val SonataPaper2 = Color(0xFFDEDAD0)
val SonataInk = Color(0xFF111111)
val SonataInkSoft = Color(0xFF6B665D)

// The one accent. Line/underline/"tape" use only — never a shape fill.
// Deliberately NOT wired into any Material3 role in Theme.kt: reference it
// directly from decorative call sites. Too light (2.9:1 on paper) for text
// or icon tint — use SonataAccentStrong for those.
val SonataShock = Color(0xFFFF2F6B)

// Same hue as SonataShock, darkened for text/icon tint. Mapped to `primary`
// in Theme.kt. Contrast: 4.53:1 on SonataPaper, but only 4.05:1 on
// SonataPaper2 (dialog/container surfaces) — enough for icons, below AA for
// small text there.
val SonataAccentStrong = Color(0xFFCF003C)

// Decorative registration-mark/guide-line color. Optional, no MVP screen
// uses it yet.
val SonataWire = Color(0xFF1F5EFF)
