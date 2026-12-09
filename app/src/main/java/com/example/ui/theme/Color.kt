package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Kairo "Midnight Screening Room" — Fixed 5-color core palette
val KairoMidnightBg = Color(0xFF101721)
val KairoRaisedSurface = Color(0xFF1B2734)
val KairoPrimaryText = Color(0xFFF1F4F3)
val KairoSecondaryText = Color(0xFFAAB8C2)
val KairoCoralAccent = Color(0xFFF4A58A)

// Subtle opacity & tonal derivations strictly from the 5 base colors
val KairoRaisedSurfaceHigh = Color(0xFF223040)
val KairoDividerDark = Color(0x1FF1F4F3) // 12% primary text
val KairoOutlineDark = Color(0x2EAAB8C2) // 18% secondary text
val KairoCoralSubtle = Color(0x26F4A58A) // 15% coral pill tint
val KairoCoralMuted = Color(0x40F4A58A)
val KairoScrimDark = Color(0xE6101721)

// Accessible Light Mode palette (separately crafted, never a simple inversion)
val KairoLightBg = Color(0xFFF4F6F8)
val KairoLightSurface = Color(0xFFFFFFFF)
val KairoLightSurfaceVariant = Color(0xFFE7EDF2)
val KairoLightPrimaryText = Color(0xFF101721)
val KairoLightSecondaryText = Color(0xFF4A5C6A)
val KairoLightCoralAccent = Color(0xFFC45B3E) // WCAG AA compliant with white text
val KairoLightCoralContainer = Color(0xFFFCE4DC)
val KairoLightOutline = Color(0x29101721)
