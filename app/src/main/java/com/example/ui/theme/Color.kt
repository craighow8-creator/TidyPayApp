package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Constant Brand Accent Tokens (used where solid button fills or static swatches require non-composable Color)
val TidyCobalt = Color(0xFF4F46E5)           // Crisp royal indigo for light-mode primary fills & brand identity
val TidyCobaltDark = Color(0xFFA5A0FF)       // Luminous soft-indigo dark-mode primary (>= 7.5:1 on dark cards)
val TidyEmerald = Color(0xFF16805A)
val TidyEmeraldBright = Color(0xFF34D399)
val TidyFocusIndigo = TidyCobalt
val TidySecurityScrim = Color(0xB80E0F14)
val TidyBonusGold = Color(0xFFD98218)
val TidyStreakOrange = Color(0xFFEA7B1C)

// Constant Dark Theme Raw Neutral Charcoal Tokens (calm iOS/M3 neutral dark posture)
val TidyDarkBackground = Color(0xFF0E0F14)
val TidyDarkSurface = Color(0xFF171821)
val TidyDarkSurfaceElevated = Color(0xFF222430)
val TidyDarkOutline = Color(0xFF2D3040)
val TidyDarkOutlineVariant = Color(0xFF252836)
val TidyDarkTextPrimary = Color(0xFFF3F4F8)
val TidyDarkTextSecondary = Color(0xFFBCC0D0)
val TidyDarkTextMuted = Color(0xFF9EA4B8)

// Unified inclusive, high-contrast child profile avatar spectrum shared across Quick Setup & Admin HQ
val TidyAvatarSwatches = listOf(
    "#4F46E5", // Royal Indigo
    "#DB2777", // Berry Pink
    "#9333EA", // Vivid Violet
    "#1D63B8", // Cobalt Sky
    "#0D9488", // Ocean Teal
    "#16805A", // Meadow Green
    "#EA580C", // Tangerine Sunset
    "#C53030"  // Coral Rose
)

/**
 * Adaptive semantic palette provided via [LocalTidyColors] inside [TidyPayTheme] so every screen,
 * card, sheet, and status indicator adapts seamlessly between Light and Dark modes with >= 4.5:1 text contrast.
 */
@Immutable
data class TidyAdaptiveColors(
    val navyDeepText: Color,
    val headerDarkSurface: Color,
    val primaryAccent: Color,
    val blueLight: Color,
    val blueSurfaceTint: Color,
    val onbCardTop: Color,
    val onbCardBottom: Color,
    val emeraldContainer: Color,
    val emeraldOnContainer: Color,
    val statusAmberContainer: Color,
    val statusAmberText: Color,
    val goldText: Color,
    val orangeText: Color,
    val statusSkyContainer: Color,
    val statusSkyText: Color,
    val statusCoralContainer: Color,
    val statusCoralText: Color,
    val statusPurpleContainer: Color,
    val statusPurpleText: Color,
    val canvas: Color,
    val cardSurface: Color,
    val cardSurfaceTranslucent: Color,
    val tintBorder: Color,
    val hairlineDivider: Color,
    val surfaceSubtle: Color,
    val pillNeutral: Color,
    val navIndicator: Color,
    val outlineSubtle: Color,
    val borderControl: Color,
    val markerNeutral: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val trackNeutral: Color,
    val switchTrackOff: Color
)

val LightTidyColors = TidyAdaptiveColors(
    navyDeepText = Color(0xFF141624),
    headerDarkSurface = Color(0xFF171824),
    primaryAccent = Color(0xFF4F46E5),
    blueLight = Color(0xFFEEEDFD),
    blueSurfaceTint = Color(0xFFF6F6FC),
    onbCardTop = Color(0xFFFFFFFF),
    onbCardBottom = Color(0xFFFFFFFF),
    emeraldContainer = Color(0xFFE7F5EE),
    emeraldOnContainer = Color(0xFF116B4A),
    statusAmberContainer = Color(0xFFFEF3E2),
    statusAmberText = Color(0xFFB45309),
    goldText = Color(0xFF9A5706),
    orangeText = Color(0xFFB84700),
    statusSkyContainer = Color(0xFFEAF2FC),
    statusSkyText = Color(0xFF1D63B8),
    statusCoralContainer = Color(0xFFFCECEC),
    statusCoralText = Color(0xFFC53030),
    statusPurpleContainer = Color(0xFFEEEDFD),
    statusPurpleText = Color(0xFF4F46E5),
    canvas = Color(0xFFF4F5F8),
    cardSurface = Color(0xFFFFFFFF),
    cardSurfaceTranslucent = Color(0xFFFFFFFF),
    tintBorder = Color(0xFFE6E8F0),
    hairlineDivider = Color(0xFFE8EAF1),
    surfaceSubtle = Color(0xFFEFF1F6),
    pillNeutral = Color(0xFFECEEF4),
    navIndicator = Color(0xFFEEEDFD),
    outlineSubtle = Color(0xFFE3E5EE),
    borderControl = Color(0xFFC5C9D8),
    markerNeutral = Color(0xFFADB3C6),
    textPrimary = Color(0xFF141624),
    textSecondary = Color(0xFF4F566B),
    textMuted = Color(0xFF5A6275),
    trackNeutral = Color(0xFFE9ECF3),
    switchTrackOff = Color(0xFFD6DAE6)
)

val DarkTidyColors = TidyAdaptiveColors(
    navyDeepText = Color(0xFFF3F4F8),
    headerDarkSurface = Color(0xFF212331),
    primaryAccent = Color(0xFFA5A0FF),
    blueLight = Color(0xFF2A284A),
    blueSurfaceTint = Color(0xFF1C1E2B),
    onbCardTop = Color(0xFF171821),
    onbCardBottom = Color(0xFF171821),
    emeraldContainer = Color(0xFF14352A),
    emeraldOnContainer = Color(0xFF6EE7B7),
    statusAmberContainer = Color(0xFF3A2910),
    statusAmberText = Color(0xFFFCD34D),
    goldText = Color(0xFFFCD34D),
    orangeText = Color(0xFFFDBA74),
    statusSkyContainer = Color(0xFF152B46),
    statusSkyText = Color(0xFF7CB4FF),
    statusCoralContainer = Color(0xFF3F1B1F),
    statusCoralText = Color(0xFFFF8A8A),
    statusPurpleContainer = Color(0xFF29274A),
    statusPurpleText = Color(0xFFB3AEFF),
    canvas = TidyDarkBackground,
    cardSurface = TidyDarkSurface,
    cardSurfaceTranslucent = TidyDarkSurface,
    tintBorder = Color(0xFF2B2E3C),
    hairlineDivider = Color(0xFF282B38),
    surfaceSubtle = TidyDarkSurfaceElevated,
    pillNeutral = Color(0xFF242735),
    navIndicator = Color(0xFF2E2C52),
    outlineSubtle = TidyDarkOutline,
    borderControl = Color(0xFF43475D),
    markerNeutral = Color(0xFF646982),
    textPrimary = TidyDarkTextPrimary,
    textSecondary = TidyDarkTextSecondary,
    textMuted = TidyDarkTextMuted,
    trackNeutral = Color(0xFF262936),
    switchTrackOff = Color(0xFF383C4F)
)

val LocalTidyColors = staticCompositionLocalOf { LightTidyColors }

// Adaptive semantic color accessors — resolve dynamically against the active Light/Dark palette
val TidyNavyDeep: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.navyDeepText

/** Adaptive primary accent color with >= 4.5:1 text contrast on both light and dark surfaces. */
val TidyPrimaryText: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.primaryAccent

/** Always-dark rich neutral container surface paired with white foreground text in both themes. */
val TidyHeaderDark: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.headerDarkSurface

val TidyBlueLight: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.blueLight

val TidyBlueSurfaceTint: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.blueSurfaceTint

val TidyOnbCardTop: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.onbCardTop

val TidyOnbCardBottom: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.onbCardBottom

val TidyEmeraldContainer: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.emeraldContainer

val TidyEmeraldOnContainer: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.emeraldOnContainer

val StatusAmberContainer: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusAmberContainer

val StatusAmberText: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusAmberText

/** Adaptive warm gold accent with >= 4.5:1 contrast on light and dark card surfaces. */
val TidyGoldText: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.goldText

/** Adaptive warm orange accent with >= 4.5:1 contrast on light and dark card surfaces. */
val TidyOrangeText: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.orangeText

val StatusSkyContainer: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusSkyContainer

val StatusSkyText: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusSkyText

val StatusCoralContainer: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusCoralContainer

val StatusCoralText: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusCoralText

val StatusPurpleContainer: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusPurpleContainer

val StatusPurpleText: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusPurpleText

// Explicit Financial Semantic Tokens: Spendable (Emerald), Pending (Amber), Locked/Vault (Sky), Alert/IOU (Coral)
val FinancialSpendableText: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.emeraldOnContainer

val FinancialSpendableContainer: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.emeraldContainer

val FinancialPendingText: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusAmberText

val FinancialPendingContainer: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusAmberContainer

val FinancialLockedText: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusSkyText

val FinancialLockedContainer: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusSkyContainer

val FinancialAlertText: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusCoralText

val FinancialAlertContainer: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.statusCoralContainer

val TidyCanvas: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.canvas

val TidyCardWhite: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.cardSurface

val TidyCardTranslucent: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.cardSurfaceTranslucent

val TidyTintBorder: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.tintBorder

val TidyHairline: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.hairlineDivider

val TidySurfaceSubtle: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.surfaceSubtle

val TidyPillNeutral: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.pillNeutral

val TidyNavIndicator: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.navIndicator

val TidyOutlineSubtle: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.outlineSubtle

val TidyBorderControl: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.borderControl

val TidyMarkerNeutral: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.markerNeutral

val TidyTextPrimary: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.textPrimary

val TidyTextSecondary: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.textSecondary

val TidyTextMuted: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.textMuted

val TidyTrackNeutral: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.trackNeutral

val TidySwitchTrackOff: Color
    @Composable @ReadOnlyComposable get() = LocalTidyColors.current.switchTrackOff
