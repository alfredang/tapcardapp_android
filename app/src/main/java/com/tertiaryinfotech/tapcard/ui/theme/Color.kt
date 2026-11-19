package com.tertiaryinfotech.tapcard.ui.theme

import androidx.compose.ui.graphics.Color

// ─── Brand ───────────────────────────────────────────────────────────────────
// Matches the tapcard.tertiaryinfotech.com palette: a violet primary paired with
// a coral and a teal secondary, on a bright near-white canvas.
// (Names kept as "BrandBlue*"/"BrandViolet*" so existing imports keep working.)
val BrandViolet = Color(0xFF7C5CFF)      // primary  (web --primary)
val BrandVioletDeep = Color(0xFF5B3FE0)  // gradient end / pressed
val BrandVioletSoft = Color(0xFFE7E0FF)  // soft tint behind icons / chips
val BrandVioletTint = Color(0xFFF3F0FF)  // faintest fill

// Secondary + tertiary accents, used for gradients, stats and highlights.
val BrandCoral = Color(0xFFFA6B55)       // web --accent
val BrandCoralSoft = Color(0xFFFFE2DC)
val BrandTeal = Color(0xFF16B5A3)        // web --highlight
val BrandTealSoft = Color(0xFFD3F5F0)

// Backwards-compatibility aliases — older code imports the blue names.
val BrandBlue = BrandViolet
val BrandBlueDeep = BrandVioletDeep
val BrandBlueSoft = BrandVioletSoft
val BrandBlueTint = BrandVioletTint

// ─── Light scheme ────────────────────────────────────────────────────────────
val LightBackground = Color(0xFFFCFAFF)       // faintly violet off-white canvas
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF5F1FE)
val LightOnSurface = Color(0xFF1B1030)        // deep violet-black text
val LightOnSurfaceVariant = Color(0xFF645C7A) // muted violet-grey
val LightOutline = Color(0xFFE6E0F2)          // soft violet border

// ─── Dark scheme ─────────────────────────────────────────────────────────────
// The web's `.dark` palette (globals.css), as sRGB hex of its HSL channels.
val DarkBackground = Color(0xFF0D0916)       // --background 258 44% 6%
val DarkSurface = Color(0xFF130E20)          // --surface 258 38% 9%
val DarkSurfaceVariant = Color(0xFF1D162C)   // --surface-2 258 34% 13%
val DarkMuted = Color(0xFF251F33)            // --muted 258 24% 16%
val DarkOnSurface = Color(0xFFF9F8FC)        // --foreground 264 40% 98%
val DarkOnSurfaceVariant = Color(0xFFA8A0BA) // --muted-foreground 258 16% 68%
val DarkOutline = Color(0xFF2E2640)          // --border 258 26% 20%
val DarkPrimary = Color(0xFF886CF9)          // --primary 252 92% 70%
val DarkCoral = Color(0xFFF77864)            // --accent 8 90% 68%
val DarkTeal = Color(0xFF23C7B2)             // --highlight 172 70% 46%
