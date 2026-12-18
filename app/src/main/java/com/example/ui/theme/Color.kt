package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// ---------------------------------------------------------------------------
// Colour tokens - "Hardware OLED".
//
// The owner picked this palette and it is the only one the app uses. His values, by
// name, are the ones at the top of each block; everything else is derived from them
// rather than invented, and the derivation is written next to the value.
//
//   Ground #0B0B0B   Surface #161616   Raised #232323
//   Primary #F5F5F5  Secondary #9E9E9E  Text-2 #A3A3A3
//   Live #E53935     Following #34C759
//
// Two measured constraints ride with it:
//   * #E53935 on #161616 is 4.28:1. It clears the 3:1 icon floor and misses 4.5:1 for
//     text, so LIVE is a solid pill with light text and a live clock is light text
//     beside a red dot. Red is never 12sp text on a dark surface.
//   * Red for live and green for following is the worst pair for red-green colour
//     blindness, so live always carries a shape and the word (a dot plus LIVE) and
//     following always carries a shape or a word. Hue is never the only signal.
// ---------------------------------------------------------------------------

// Surfaces, in the order they stack.
val NexusBackground = Color(0xFF0B0B0B) // ground: the screen itself
val NexusSurface = Color(0xFF161616) // surface: bars, sheets, cards
val NexusCard = Color(0xFF161616) // a card is the surface step, on the ground
val NexusSurfaceRaised = Color(0xFF232323) // raised: chips, monogram tiles, pressed
val NexusHairline = Color(0xFF232323) // row separators: the raised step, used as a line
val NexusHairlineSoft = Color(0x14FFFFFF) // derived: 8% primary, a 1dp top highlight
val NexusShadow = Color(0x99000000) // the one shadow colour, 60% black

// The live field: the hero's gradient, derived from Live over the ground. Nothing else
// in the app uses these.
val NexusLiveField = Color(0xFF150B0B) // ground pulled toward Live
val NexusLiveFieldTop = Color(0xFF2A1010) // the top edge, where Live sits
val NexusLiveEdge = Color(0x8CE53935) // 55% Live: the hero's border
val NexusLiveText = Color(0xFFF5F5F5) // text on the live field: primary

// Text. Primary and Text are the same value in his set; the third step is his
// Secondary, one notch under Text-2.
val NexusTextPrimary = Color(0xFFF5F5F5)
val NexusTextSecondary = Color(0xFFA3A3A3) // his Text-2
val NexusTextTertiary = Color(0xFF9E9E9E) // his Secondary

// Signals.
val NexusLive = Color(0xFFE53935) // live only: pill fill, dot, edge
val NexusLiveGlow = Color(0x33E53935) // derived: 20% Live, a fill behind a live element
val NexusFollow = Color(0xFF34C759) // following only, and always with a shape or a word
val NexusClutch = Color(0xFFF5F5F5) // derived: match point takes the primary, not a new hue

// Interaction. His set names no accent, so interaction is the primary white: on an OLED
// board a white control is the loudest thing on the screen and it cannot be mistaken for
// live red or following green.
val NexusAccent = Color(0xFFF5F5F5)
val NexusAccentPressed = Color(0xFFD4D4D4) // derived: primary pressed one step down
val NexusOnAccent = Color(0xFF0B0B0B) // the ground: text and icons on an accent fill
val NexusAccentTint = Color(0x1FF5F5F5) // derived: 12% primary

// Retired as a signal, kept for the one place that still reads it. A result is a number,
// not a colour.
val NexusStatPositive = Color(0xFF34C759) // following green, reused rather than added

// Per-game brand accents stay as they are, for game tags only: a game's identity is not
// the app's palette, and these never appear as a surface or as text the app writes.
val ValorantRed = Color(0xFFFF4655)
val LolGold = Color(0xFFC89B3C)
val Cs2Orange = Color(0xFFDE9B35)
val DotaRed = Color(0xFFE24242)
val RocketBlue = Color(0xFF0088FE)
