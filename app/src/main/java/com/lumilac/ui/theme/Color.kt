package com.lumilac.ui.theme

import androidx.compose.ui.graphics.Color

// Core Brand Identity Tokens (Deep Royal Navy & Champagne Gold)
val NavyBrand = Color(0xFF15325B)            // Deep Royal Navy
val NavyBrandMid = Color(0xFF1E447A)         // Subtle Royal Navy Gradient Highlight
val NavyBrandDeep = Color(0xFF0C1F3C)        // Midnight Executive Navy
val NavyBrandSoft = Color(0xFFEAF0F8)        // Soft Navy Tonal Tint (Light containers)

val GoldAccent = Color(0xFFC4962C)           // Champagne Gold Accent
val GoldAccentDark = Color(0xFF9A7218)       // High-Contrast Accessible Gold for Light Mode text/icons
val GoldAccentSoft = Color(0xFFE4BE63)       // Luminous Champagne Gold for Dark Mode primary
val GoldContainerLight = Color(0xFFFAF3E1)   // Soft Ivory-Gold Container
val GoldContainerDark = Color(0xFF2B2312)    // Deep Bronze-Gold Container

// Light Mode Surfaces (Pearl Canvas)
val LightBackground = Color(0xFFF7F6F2)      // Warm Alabaster Pearl Canvas
val LightSurface = Color(0xFFFFFFFF)         // Crisp Pure White Elevated Card
val LightSurfaceVariant = Color(0xFFEEECE5)  // Warm Linen-Stone Tonal Surface
val LightBorder = Color(0xFFE4DFD3)          // Subtle Champagne-Stone Hairline Border
val LightTextPrimary = Color(0xFF0F1B2D)     // Ink Navy-Charcoal
val LightTextSecondary = Color(0xFF5A6577)   // Slate Gray

// Dark Mode Surfaces ("Executive Obsidian" Navy Canvas)
val DarkBackground = Color(0xFF090F1A)       // Deep Obsidian Midnight
val DarkSurface = Color(0xFF111A2B)          // Elevated Slate Navy Card
val DarkSurfaceVariant = Color(0xFF18243A)   // Secondary Slate Navy Container
val DarkBorder = Color(0xFF25344E)           // Luminous Slate Hairline Border
val TextPrimaryDark = Color(0xFFF4F6FA)      // Crisp Alabaster White
val TextSecondaryDark = Color(0xFF9AA8BE)    // Cool Silver Slate

// Semantic Status Accents
val GlowingGreenSuccess = Color(0xFF10B981)  // Emerald Verified / Checked In
val SuccessContainerLight = Color(0xFFECFDF5)
val SuccessContainerDark = Color(0xFF072E22)

val GlowingAmberWarning = Color(0xFFF59E0B)  // Warm Amber Pending / Warning
val AmberWarning = Color(0xFFD97706)
val WarningContainerLight = Color(0xFFFFFBEB)
val WarningContainerDark = Color(0xFF2D1E08)

val GlowingRedAlert = Color(0xFFEF4444)      // Crimson Alert / Checked Out
val NeonRedAlert = GlowingRedAlert
val AlertContainerLight = Color(0xFFFEF2F2)
val AlertContainerDark = Color(0xFF311014)

// Camera HUD Overlay Tokens (Consistent dark glass readability over live camera feed)
val CameraHudSurface = Color(0xCC0A111D)
val CameraHudBorder = Color(0x40E4BE63)

// Legacy Compatibility Aliases (mapped cleanly to the active Brand System)
val BeigePrimary = GoldAccent
val BeigePrimaryVariant = GoldAccentDark
val BeigePrimaryContainer = GoldContainerLight
val BeigeOnPrimary = Color(0xFFFFFFFF)
val BeigeSecondary = NavyBrand
val BeigeSecondaryContainer = NavyBrandSoft

val WarmBackground = LightBackground
val WarmSurface = LightSurface
val WarmSurfaceVariant = LightSurfaceVariant
val WarmBorder = LightBorder
val WarmTextPrimary = LightTextPrimary
val WarmTextSecondary = LightTextSecondary

val DarkCard = DarkSurface
val BorderDark = DarkBorder

val CyanPrimary = NavyBrand
val CyanPrimaryContainer = NavyBrandSoft
val CyanOnPrimary = Color.White
val ElectricBlueSecondary = GoldAccent
val ElectricBlueContainer = GoldContainerLight
