package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Minimalist Swiss Architectural Palette - Dark (Obsidian & Titanium)
val ObsidianBg = Color(0xFF090D16)
val ObsidianSurface = Color(0xFF111827)
val ObsidianSurfaceVariant = Color(0xFF1A2234)
val ObsidianBorder = Color(0xFF26324A)
val ElectricCobalt = Color(0xFF3B82F6)
val CyanPulse = Color(0xFF06B6D4)
val IceInk = Color(0xFFF8FAFC)
val SlateMuted = Color(0xFF94A3B8)

// Minimalist Swiss Architectural Palette - Light (Alabaster & Slate Ink)
val AlabasterBg = Color(0xFFF5F6F8)
val AlabasterSurface = Color(0xFFFFFFFF)
val AlabasterSurfaceVariant = Color(0xFFEAECEF)
val AlabasterBorder = Color(0xFFD5DAE3)
val DeepCobalt = Color(0xFF2563EB)
val DeepTeal = Color(0xFF0891B2)
val CharcoalInk = Color(0xFF0F172A)
val GraphiteMuted = Color(0xFF475569)

// Semantic Status Tokens
val StatusSuccess = Color(0xFF10B981)
val StatusWarn = Color(0xFFF59E0B)
val StatusError = Color(0xFFEF4444)

fun parseHexColorOrDefault(hex: String, fallback: Color = ElectricCobalt): Color {
    return try {
        val cleaned = hex.trim().removePrefix("#")
        when (cleaned.length) {
            6 -> Color(android.graphics.Color.parseColor("#$cleaned"))
            8 -> Color(android.graphics.Color.parseColor("#$cleaned"))
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
