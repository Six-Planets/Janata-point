package com.janata.servicepoint.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Google Stitch Design System: Janata Service Point
// Fresh Emerald, Deep Forest, Charcoal & Electric Lime palette
val ForestDeep = Color(0xFF082B0E)
val Emerald900 = Color(0xFF082B0E)
val Emerald800 = Color(0xFF005924)
val Emerald700 = Color(0xFF006B2C) // Stitch Light Primary
val Emerald600 = Color(0xFF00873A) // Stitch Light Primary Container
val Emerald500 = Color(0xFF1CA64D)
val Emerald400 = Color(0xFF62DF7D) // Stitch Dark Primary
val Emerald200 = Color(0xFFC2EABE) // Stitch Light Secondary Container
val Emerald100 = Color(0xFFD9E6D6) // Stitch Light Surface Variant
val Emerald50 = Color(0xFFF7FAF5)  // Stitch Light Background

val ElectricLime = Color(0xFFC8F30A)
val OnElectricLime = Color(0xFF111111)
val CharcoalDock = Color(0xFF111111)
val OnCharcoalDock = Color(0xFFFFFFFF)
val SageSecondary = Color(0xFF436743)
val SageDark = Color(0xFFA9D1A6)

// Former Saffron tokens, remapped to Stitch (500 stays as Stitch rating gold)
val Saffron700 = Color(0xFF082B0E) // Stitch: forest-deep (was amber)
val Saffron600 = Color(0xFF006B2C) // Stitch: emerald (was amber)
val Saffron500 = Color(0xFFF59E0B) // Stitch Rating Gold
val Saffron200 = Color(0xFFE0E3DE) // Stitch: container-highest
val Saffron100 = Color(0xFFECEFEA) // Stitch: container
val Saffron50 = Color(0xFFF1F4EF)  // Stitch: container-low

// Former Royal tokens, remapped to Stitch emerald/forest/mint
val Royal900 = Color(0xFF082B0E) // Stitch: forest-deep (was indigo)
val Royal700 = Color(0xFF006B2C) // Stitch: emerald (was indigo)
val Royal600 = Color(0xFF00873A) // Stitch: emerald container (was indigo)
val Royal100 = Color(0xFFC2EABE) // Stitch: mint

// Neutrals (Light - Stitch Mint-Tinted Surfaces)
val Slate950 = Color(0xFF171D16) // Stitch onBackground / onSurface
val Slate900 = Color(0xFF181D1A)
val Slate700 = Color(0xFF3E4A3D) // Stitch onSurfaceVariant
val Slate500 = Color(0xFF6E7B6C) // Stitch outline
val Slate400 = Color(0xFF879485)
val Slate200 = Color(0xFFBDCABA) // Stitch outlineVariant
val Slate100 = Color(0xFFECEFEA) // Stitch surfaceContainer
val PorcelainBg = Color(0xFFF7FAF5) // Stitch Light Background

// Brand header block (solid emerald, white wordmark)
val BrandHeader = Color(0xFF00873A)

// Minimal dark app body (default look)
val MinimalCanvas = Color(0xFF141417)       // near-black page
val MinimalSurface = Color(0xFF1C1C21)      // cards, bottom bar
val MinimalSurfaceHigh = Color(0xFF26262C)  // selected pill, inputs

// Stitch design-system tokens (light)
val StitchCanvas = Color(0xFFF7FAF5)      // light-background: off-white page canvas
val StitchInk = Color(0xFF181D1A)         // light-on-surface: primary text
val StitchHairline = Color(0xFFBDCABB)    // light-outline-variant: card & input borders
val StitchMint = Color(0xFFC2EABE)        // light-secondary-container: soft emerald highlight
val OnStitchMint = Color(0xFF153719)      // light-on-secondary-container

// Neutrals (Dark - Stitch Deep Forest Surfaces)
val ObsidianBg = Color(0xFF0E150F)       // Stitch Dark Background
val ObsidianCard = Color(0xFF171D16)     // Stitch Dark Surface Container Low
val ObsidianElevated = Color(0xFF1B211A) // Stitch Dark Surface Container
val ObsidianOutline = Color(0xFF3E4A3D)  // Stitch Dark Outline Variant

// Semantic
val SuccessGreen = Color(0xFF006B2C)
val SuccessSoft = Color(0xFFC2EABE)
val DangerRed = Color(0xFFBA1A1A)
val DangerSoft = Color(0xFFFFDAD6)
val PurpleInk = Color(0xFF111111) // Stitch: charcoal (was purple)
val PurpleSoft = Color(0xFFC8F30A) // Stitch: electric lime (was lavender)

// Food & Promo tokens
val PromoRose = Color(0xFFBA1A1A) // Stitch: light-error (promo badges)
val PromoPink = Color(0xFFBA1A1A) // Stitch: light-error
val FlashDealLight = Color(0xFFC2EABE) // Stitch: mint
val FlashDealDark = Color(0xFF082B0E) // Stitch: forest-deep

data class StatusPalette(
    val container: Color,
    val content: Color,
    val dot: Color
)

fun statusColors(status: String, isDark: Boolean): StatusPalette {
    if (isDark) {
        return when (status) {
            "requested", "open", "pending", "placed" -> StatusPalette(Color(0xFF3B2A0A), Color(0xFFFCD34D), Color(0xFFF59E0B))
            "assigned", "owner_approved" -> StatusPalette(Color(0xFF102A4C), Color(0xFF93C5FD), Color(0xFF3B82F6))
            "on_the_way" -> StatusPalette(Color(0xFF1E1B4B), Color(0xFFA5B4FC), Color(0xFF6366F1))
            "in_progress", "preparing", "agreement_ready" -> StatusPalette(Color(0xFF2E1065), Color(0xFFD8B4FE), Color(0xFFA855F7))
            "completed", "resolved", "paid", "active", "approved", "delivered", "active_lease" ->
                StatusPalette(Color(0xFF0A3622), Emerald400, Emerald400)
            "cancelled", "rejected", "blocked", "unpaid" ->
                StatusPalette(Color(0xFF3F1111), Color(0xFFFFB4AB), Color(0xFFEF4444))
            else -> StatusPalette(Color(0xFF1F2937), Color(0xFFDDE5D9), Color(0xFF879485))
        }
    }
    // Stitch chips: neutral for waiting, mint for assigned/done, electric lime for live/moving, red for stopped.
    return when (status) {
        "requested", "open", "pending", "placed" -> StatusPalette(Color(0xFFE6E9E4), StitchInk, Saffron500)
        "assigned", "owner_approved" -> StatusPalette(StitchMint, OnStitchMint, Emerald700)
        "on_the_way", "in_progress", "preparing", "agreement_ready" -> StatusPalette(ElectricLime, OnElectricLime, CharcoalDock)
        "completed", "resolved", "paid", "active", "approved", "delivered", "active_lease" ->
            StatusPalette(StitchMint, OnStitchMint, Emerald700)
        "cancelled", "rejected", "blocked", "unpaid" ->
            StatusPalette(DangerSoft, Color(0xFF93000A), DangerRed)
        else -> StatusPalette(Color(0xFFECEFEA), Color(0xFF3E4A3E), Color(0xFF6E7A6D))
    }
}

// Stitch uses flat surfaces, not gradients: forest-deep promo blocks and charcoal docks.
val HeroEmeraldBrush = Brush.linearGradient(
    colors = listOf(ForestDeep, ForestDeep)
)

val ActiveTrackerBrush = Brush.linearGradient(
    colors = listOf(CharcoalDock, CharcoalDock)
)

val RentGoldBrush = Brush.linearGradient(
    colors = listOf(ForestDeep, ForestDeep)
)

val PromoMagentaBrush = Brush.linearGradient(
    colors = listOf(CharcoalDock, CharcoalDock)
)

val GroceryGreenBrush = Brush.linearGradient(
    colors = listOf(ForestDeep, ForestDeep)
)
