package com.fadhli.sonata.ui.theme

import androidx.compose.ui.graphics.Color

// Concept C ("Deconstructed") palettes: light ink-on-newsprint, and the dark set (identity 2026-11). Light is the default
// (SonataTheme(darkTheme = false)); the dark set is used when darkTheme is true.
// See docs/PRD.md's Aesthetic principle for the source tokens.
val SonataPaper = Color(0xFFE9E6DF)
val SonataPaper2 = Color(0xFFDEDAD0)
val SonataInk = Color(0xFF111111)
// Secondary text. 5.6:1 on paper, 5.0:1 on paper-2 (was 0xFF6B665D).
val SonataInkSoft = Color(0xFF5E5950)

// The one accent. Line/underline/"tape" use only — never a shape fill.
// Deliberately NOT wired into any Material3 role in Theme.kt: reference it
// directly from decorative call sites. Too light (2.9:1 on paper) for text
// or icon tint — use SonataAccentStrong for those.
val SonataShock = Color(0xFFFF2F6B)

// Same hue as SonataShock, darkened for text/icon tint. Mapped to `primary`
// in Theme.kt. Contrast: 5.2:1 on SonataPaper and 4.6:1 on SonataPaper2
// (was 0xFFCF003C, 4.05:1 on paper-2). Passes 4.5:1 on both.
val SonataAccentStrong = Color(0xFFBE0038)

// Decorative registration-mark/guide-line color. Optional, no MVP screen
// uses it yet.
val SonataWire = Color(0xFF1F5EFF)

// Dark palette (identity 2026-11, issue #125). Wired by Theme.kt (SonataDarkColorScheme and
// the extra colors); call sites read the active theme, not these constants.
val SonataPaperDark = Color(0xFF141311)
val SonataPaper2Dark = Color(0xFF24221E)
val SonataInkDark = Color(0xFFECE8DF)
val SonataInkSoftDark = Color(0xFFA39D92)
val SonataAccentStrongDark = Color(0xFFFF5C85)

// Rule / scrim / play-disc values both themes need (README Colors table).
val SonataRule = Color(0x47111111)          // rgba(17,17,17,0.28)
val SonataRuleDark = Color(0x3DECE8DF)      // rgba(236,232,223,0.24)
val SonataRuleSoft = Color(0x595E5950)      // rgba(94,89,80,0.35)
val SonataRuleSoftDark = Color(0x59A39D92)  // rgba(163,157,146,0.35)
val SonataScrim = Color(0x73111111)         // rgba(17,17,17,0.45)
val SonataScrimDark = Color(0x99000000)     // rgba(0,0,0,0.60)
val SonataPlayDisc = Color(0xFF111111)
val SonataPlayDiscDark = Color(0xFFFF2F6B)
val SonataPlayGlyph = Color(0xFFFF2F6B)
val SonataPlayGlyphDark = Color(0xFF141311)
val SonataOnAccent = Color(0xFF111111)
val SonataOnAccentDark = Color(0xFF141311)
