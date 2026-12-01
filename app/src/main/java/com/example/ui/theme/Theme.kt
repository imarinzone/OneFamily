package com.example.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.LocalAccountSessionManager

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Returns Material Design 3 Expressive connected card stack shape:
 * - Single card: `outerCorner` on all 4 corners
 * - Top card: `outerCorner` on top, `innerCorner` on bottom
 * - Middle card: `innerCorner` on all 4 corners
 * - Bottom card: `innerCorner` on top, `outerCorner` on bottom
 */
fun groupedCardShape(
    index: Int,
    count: Int,
    outerCorner: Dp = 24.dp,
    innerCorner: Dp = 6.dp
): RoundedCornerShape {
    return when {
        count <= 1 -> RoundedCornerShape(outerCorner)
        index <= 0 -> RoundedCornerShape(
            topStart = outerCorner,
            topEnd = outerCorner,
            bottomStart = innerCorner,
            bottomEnd = innerCorner
        )
        index >= count - 1 -> RoundedCornerShape(
            topStart = innerCorner,
            topEnd = innerCorner,
            bottomStart = outerCorner,
            bottomEnd = outerCorner
        )
        else -> RoundedCornerShape(innerCorner)
    }
}

/**
 * Centralized haptic feedback dispatcher that reliably triggers both View haptics (ignoring
 * view-level mute flags) and hardware Vibrator/VibratorManager crisp tactile pulse when enabled.
 */
object AppHapticManager {
    fun performHaptic(
        context: Context,
        view: View? = null,
        hapticFeedback: HapticFeedback? = null,
        durationMs: Long = 18L
    ) {
        LocalAccountSessionManager.ensureInitialized(context)
        if (!LocalAccountSessionManager.hapticFeedbackEnabled.value) return

        runCatching {
            @Suppress("DEPRECATION")
            view?.performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
            )
        }
        runCatching {
            hapticFeedback?.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(durationMs, 140))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(durationMs)
                }
            }
        }
    }
}

/**
 * Returns a haptic tick callback that respects the user's Haptic Feedback setting.
 */
@Composable
fun rememberAppHapticPerformer(): () -> Unit {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val enabled by LocalAccountSessionManager.hapticFeedbackEnabled.collectAsStateWithLifecycle()
    return remember(context, view, haptic, enabled) {
        {
            if (enabled) {
                AppHapticManager.performHaptic(
                    context = context,
                    view = view,
                    hapticFeedback = haptic
                )
            }
        }
    }
}

enum class AppPrimaryColorOption(
    val lightPrimary: Color,
    val lightContainer: Color,
    val onLightContainer: Color,
    val darkPrimary: Color,
    val darkContainer: Color,
    val onDarkContainer: Color
) {
    KIWI_GREEN(
        lightPrimary = KiwiPrimaryLight,
        lightContainer = KiwiContainerLight,
        onLightContainer = OnKiwiContainerLight,
        darkPrimary = KiwiPrimaryDark,
        darkContainer = KiwiContainerDark,
        onDarkContainer = OnKiwiContainerDark
    ),
    SYSTEM_DYNAMIC(
        lightPrimary = KiwiPrimaryLight,
        lightContainer = KiwiContainerLight,
        onLightContainer = OnKiwiContainerLight,
        darkPrimary = KiwiPrimaryDark,
        darkContainer = KiwiContainerDark,
        onDarkContainer = OnKiwiContainerDark
    ),
    CORAL_POP(
        lightPrimary = CoralPrimaryLight,
        lightContainer = CoralContainerLight,
        onLightContainer = OnCoralContainerLight,
        darkPrimary = CoralPrimaryDark,
        darkContainer = CoralContainerDark,
        onDarkContainer = OnCoralContainerDark
    ),
    OCEAN_BLUE(
        lightPrimary = Color(0xFF0284C7),
        lightContainer = Color(0xFFE0F2FE),
        onLightContainer = Color(0xFF082F49),
        darkPrimary = Color(0xFF38BDF8),
        darkContainer = Color(0xFF082F49),
        onDarkContainer = Color(0xFFE0F2FE)
    ),
    ROYAL_BERRY(
        lightPrimary = Color(0xFF7C3AED),
        lightContainer = Color(0xFFEDE4FF),
        onLightContainer = Color(0xFF28005C),
        darkPrimary = Color(0xFFC4B5FD),
        darkContainer = Color(0xFF3E2270),
        onDarkContainer = Color(0xFFEDE4FF)
    ),
    EMERALD_TEAL(
        lightPrimary = Color(0xFF059669),
        lightContainer = Color(0xFFD1FAE5),
        onLightContainer = Color(0xFF064E3B),
        darkPrimary = Color(0xFF34D399),
        darkContainer = Color(0xFF064E3B),
        onDarkContainer = Color(0xFFD1FAE5)
    ),
    SUNNY_AMBER(
        lightPrimary = Color(0xFFD97706),
        lightContainer = Color(0xFFFEF3C7),
        onLightContainer = Color(0xFF451A03),
        darkPrimary = Color(0xFFFBBF24),
        darkContainer = Color(0xFF451A03),
        onDarkContainer = Color(0xFFFEF3C7)
    ),
    ROSE_PINK(
        lightPrimary = Color(0xFFDB2777),
        lightContainer = Color(0xFFFCE7F3),
        onLightContainer = Color(0xFF500724),
        darkPrimary = Color(0xFFF472B6),
        darkContainer = Color(0xFF500724),
        onDarkContainer = Color(0xFFFCE7F3)
    ),
    CUSTOM_COLOR(
        lightPrimary = KiwiPrimaryLight,
        lightContainer = KiwiContainerLight,
        onLightContainer = OnKiwiContainerLight,
        darkPrimary = KiwiPrimaryDark,
        darkContainer = KiwiContainerDark,
        onDarkContainer = OnKiwiContainerDark
    )
}

@Immutable
data class AppDimens(
    val screenWidth: Dp,
    val screenHeight: Dp,
    val widthScale: Float,
    val heightScale: Float,
    val horizontalPadding: Dp,
    val cardPadding: Dp,
    val itemSpacing: Dp,
    val cardCornerRadius: Dp,
    val smallCornerRadius: Dp,
    val rowIconBoxSize: Dp,
    val rowIconSize: Dp,
    val pulseRingSize: Dp,
    val donutChartSize: Dp,
    val barChartHeight: Dp,
    val navPillHeight: Dp,
    val navItemWidth: Dp,
    val bottomListPadding: Dp
)

val LocalAppDimens = staticCompositionLocalOf {
    AppDimens(
        screenWidth = 390.dp,
        screenHeight = 844.dp,
        widthScale = 1f,
        heightScale = 1f,
        horizontalPadding = 16.dp,
        cardPadding = 18.dp,
        itemSpacing = 12.dp,
        cardCornerRadius = 24.dp,
        smallCornerRadius = 16.dp,
        rowIconBoxSize = 46.dp,
        rowIconSize = 22.dp,
        pulseRingSize = 88.dp,
        donutChartSize = 128.dp,
        barChartHeight = 152.dp,
        navPillHeight = 48.dp,
        navItemWidth = 64.dp,
        bottomListPadding = 96.dp
    )
}

private val BaseTonalDarkColorScheme = darkColorScheme(
    primary = KiwiPrimaryDark,
    onPrimary = OnKiwiDark,
    primaryContainer = KiwiContainerDark,
    onPrimaryContainer = OnKiwiContainerDark,
    secondary = MarigoldSecondaryDark,
    onSecondary = OnMarigoldDark,
    secondaryContainer = MarigoldContainerDark,
    onSecondaryContainer = OnMarigoldContainerDark,
    tertiary = BerryTertiaryDark,
    onTertiary = OnBerryDark,
    tertiaryContainer = BerryContainerDark,
    onTertiaryContainer = OnBerryContainerDark,
    background = TonalBackgroundDark,
    onBackground = OnCreamSurfaceDark,
    surface = TonalSurfaceDark,
    onSurface = OnCreamSurfaceDark,
    surfaceVariant = TonalSurfaceVariantDark,
    onSurfaceVariant = OnWarmSurfaceVariantDark,
    surfaceTint = KiwiPrimaryDark,
    surfaceDim = SurfaceDimDark,
    surfaceBright = SurfaceBrightDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    outline = Color(0xFF7B7F75),
    outlineVariant = Color(0xFF3A3E36)
)

private val BaseAmoledDarkColorScheme = BaseTonalDarkColorScheme.copy(
    background = CreamBackgroundDark,
    surface = PaperSurfaceDark,
    surfaceVariant = WarmSurfaceVariantDark,
    surfaceTint = Color.Transparent,
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF222520),
    surfaceContainerLowest = AmoledSurfaceContainerLowest,
    surfaceContainerLow = AmoledSurfaceContainerLow,
    surfaceContainer = AmoledSurfaceContainer,
    surfaceContainerHigh = AmoledSurfaceContainerHigh,
    surfaceContainerHighest = AmoledSurfaceContainerHighest,
    outline = Color(0xFF565A51),
    outlineVariant = Color(0xFF262923)
)

private val BaseLightColorScheme = lightColorScheme(
    primary = KiwiPrimaryLight,
    onPrimary = OnKiwiLight,
    primaryContainer = KiwiContainerLight,
    onPrimaryContainer = OnKiwiContainerLight,
    secondary = MarigoldSecondaryLight,
    onSecondary = OnMarigoldLight,
    secondaryContainer = MarigoldContainerLight,
    onSecondaryContainer = OnMarigoldContainerLight,
    tertiary = BerryTertiaryLight,
    onTertiary = OnBerryLight,
    tertiaryContainer = BerryContainerLight,
    onTertiaryContainer = OnBerryContainerLight,
    background = CreamBackgroundLight,
    onBackground = OnCreamSurfaceLight,
    surface = PaperSurfaceLight,
    onSurface = OnCreamSurfaceLight,
    surfaceVariant = WarmSurfaceVariantLight,
    onSurfaceVariant = OnWarmSurfaceVariantLight,
    surfaceTint = KiwiPrimaryLight,
    surfaceDim = SurfaceDimLight,
    surfaceBright = SurfaceBrightLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    outline = Color(0xFF817D73),
    outlineVariant = Color(0xFFDAD3C5)
)

private fun blendColors(from: Color, to: Color, ratio: Float): Color {
    val r = ratio.coerceIn(0f, 1f)
    return Color(
        red = from.red * (1f - r) + to.red * r,
        green = from.green * (1f - r) + to.green * r,
        blue = from.blue * (1f - r) + to.blue * r,
        alpha = 1f
    )
}

private fun contrastRatio(fg: Color, bg: Color): Float {
    val l1 = fg.luminance()
    val l2 = bg.luminance()
    val lighter = maxOf(l1, l2)
    val darker = minOf(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

private fun pickBestOnColor(background: Color, darkCandidate: Color, lightCandidate: Color): Color {
    return if (contrastRatio(darkCandidate, background) >= contrastRatio(lightCandidate, background)) {
        darkCandidate
    } else {
        lightCandidate
    }
}

/**
 * Generates an expressive tonal color at [tone] (0 = black, 50 = pure chromatic hue, 100 = white)
 * for a given [hue] (0..360) and [chroma] (0..1).
 */
private fun m3ToneColor(hue: Float, chroma: Float, tone: Float): Color {
    val normHue = ((hue % 360f) + 360f) % 360f
    val clampedChroma = chroma.coerceIn(0f, 1f)
    val t = tone.coerceIn(0f, 100f)
    // Pure mid-tone anchor at tone = 50
    val anchor = Color.hsv(
        hue = normHue,
        saturation = clampedChroma,
        value = (0.78f + 0.22f * clampedChroma).coerceIn(0.65f, 1f)
    )
    return when {
        t >= 50f -> {
            val whiteRatio = ((t - 50f) / 50f).coerceIn(0f, 1f)
            // Keep slightly richer tint at high tones for Expressive M3 surface warmth/coolness
            val curved = whiteRatio * whiteRatio * 0.28f + whiteRatio * 0.72f
            blendColors(anchor, Color.White, curved)
        }
        else -> {
            val blackRatio = ((50f - t) / 50f).coerceIn(0f, 1f)
            val curved = blackRatio * 0.88f + (blackRatio * blackRatio) * 0.12f
            blendColors(anchor, Color.Black, curved)
        }
    }
}

/**
 * Generates a full Expressive Material Design 3 [ColorScheme] from any [seedColor].
 * Dynamically derives primary, secondary (+18° analogous), tertiary (+62° expressive triad),
 * 5-tier hue-tinted surface containers, outlines, and inverse tokens with WCAG-checked on* text.
 */
fun buildExpressiveM3ColorScheme(
    seedColor: Color,
    darkTheme: Boolean,
    amoledDark: Boolean = false
): ColorScheme {
    val hsv = FloatArray(3)
    val argb = android.graphics.Color.argb(
        255,
        (seedColor.red * 255f).toInt().coerceIn(0, 255),
        (seedColor.green * 255f).toInt().coerceIn(0, 255),
        (seedColor.blue * 255f).toInt().coerceIn(0, 255)
    )
    android.graphics.Color.colorToHSV(argb, hsv)

    val baseHue = hsv[0]
    val rawSat = hsv[1]
    val rawVal = hsv[2]
    val isNeutralSeed = rawSat < 0.08f
    val primaryChroma = if (isNeutralSeed) 0.08f else rawSat.coerceIn(0.45f, 0.96f)
    val secondaryHue = (baseHue + 18f) % 360f
    val secondaryChroma = if (isNeutralSeed) 0.06f else (primaryChroma * 0.56f).coerceIn(0.24f, 0.58f)
    val tertiaryHue = (baseHue + 62f) % 360f
    val tertiaryChroma = if (isNeutralSeed) 0.12f else (primaryChroma * 0.76f).coerceIn(0.36f, 0.78f)
    val surfaceChroma = if (isNeutralSeed) 0.05f else (primaryChroma * 0.40f).coerceIn(0.18f, 0.38f)

    if (darkTheme) {
        val primary = if (isNeutralSeed) {
            m3ToneColor(baseHue, 0.08f, 82f)
        } else {
            val darkValBoost = rawVal.coerceIn(0.78f, 1f)
            val candidate = Color.hsv(baseHue, (rawSat * 0.74f).coerceIn(0.42f, 0.82f), darkValBoost)
            if (candidate.luminance() < 0.24f) {
                blendColors(candidate, Color.White, 0.36f)
            } else {
                candidate
            }
        }
        val onPrimary = pickBestOnColor(primary, m3ToneColor(baseHue, primaryChroma, 10f), Color.White)
        val primaryContainer = m3ToneColor(baseHue, (primaryChroma * 0.84f).coerceIn(0.12f, 0.85f), 25f)
        val onPrimaryContainer = pickBestOnColor(primaryContainer, Color.Black, m3ToneColor(baseHue, primaryChroma, 93f))

        val secondary = m3ToneColor(secondaryHue, secondaryChroma, 76f)
        val onSecondary = pickBestOnColor(secondary, m3ToneColor(secondaryHue, secondaryChroma, 12f), Color.White)
        val secondaryContainer = m3ToneColor(secondaryHue, (secondaryChroma * 0.95f).coerceIn(0.10f, 0.62f), 24f)
        val onSecondaryContainer = pickBestOnColor(secondaryContainer, Color.Black, m3ToneColor(secondaryHue, secondaryChroma, 92f))

        val tertiary = m3ToneColor(tertiaryHue, tertiaryChroma, 77f)
        val onTertiary = pickBestOnColor(tertiary, m3ToneColor(tertiaryHue, tertiaryChroma, 12f), Color.White)
        val tertiaryContainer = m3ToneColor(tertiaryHue, (tertiaryChroma * 0.82f).coerceIn(0.12f, 0.68f), 25f)
        val onTertiaryContainer = pickBestOnColor(tertiaryContainer, Color.Black, m3ToneColor(tertiaryHue, tertiaryChroma, 93f))

        val onSurface = m3ToneColor(baseHue, (surfaceChroma * 0.45f).coerceAtMost(0.18f), 93f)
        val onSurfaceVariant = m3ToneColor(baseHue, (surfaceChroma * 0.72f).coerceAtMost(0.28f), 76f)
        val outline = m3ToneColor(baseHue, (surfaceChroma * 0.80f).coerceAtMost(0.32f), 55f)
        val outlineVariant = m3ToneColor(baseHue, (surfaceChroma * 0.92f).coerceAtMost(0.36f), 26f)
        val inverseSurface = m3ToneColor(baseHue, (surfaceChroma * 0.50f).coerceAtMost(0.20f), 92f)
        val inverseOnSurface = m3ToneColor(baseHue, (surfaceChroma * 0.55f).coerceAtMost(0.22f), 14f)
        val inversePrimary = m3ToneColor(baseHue, primaryChroma, 38f)

        return if (amoledDark) {
            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                tertiary = tertiary,
                onTertiary = onTertiary,
                tertiaryContainer = tertiaryContainer,
                onTertiaryContainer = onTertiaryContainer,
                background = Color(0xFF000000),
                onBackground = onSurface,
                surface = m3ToneColor(baseHue, surfaceChroma, 3.2f),
                onSurface = onSurface,
                surfaceVariant = m3ToneColor(baseHue, surfaceChroma * 1.1f, 15.5f),
                onSurfaceVariant = onSurfaceVariant,
                surfaceTint = Color.Transparent,
                surfaceDim = Color(0xFF000000),
                surfaceBright = m3ToneColor(baseHue, surfaceChroma * 1.05f, 18.5f),
                surfaceContainerLowest = Color(0xFF000000),
                surfaceContainerLow = m3ToneColor(baseHue, surfaceChroma * 1.05f, 6.8f),
                surfaceContainer = m3ToneColor(baseHue, surfaceChroma * 1.10f, 10.0f),
                surfaceContainerHigh = m3ToneColor(baseHue, surfaceChroma * 1.15f, 13.5f),
                surfaceContainerHighest = m3ToneColor(baseHue, surfaceChroma * 1.20f, 17.2f),
                outline = outline,
                outlineVariant = m3ToneColor(baseHue, surfaceChroma, 20f),
                inverseSurface = inverseSurface,
                inverseOnSurface = inverseOnSurface,
                inversePrimary = inversePrimary
            )
        } else {
            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                tertiary = tertiary,
                onTertiary = onTertiary,
                tertiaryContainer = tertiaryContainer,
                onTertiaryContainer = onTertiaryContainer,
                background = m3ToneColor(baseHue, surfaceChroma * 1.05f, 8.2f),
                onBackground = onSurface,
                surface = m3ToneColor(baseHue, surfaceChroma * 1.05f, 8.2f),
                onSurface = onSurface,
                surfaceVariant = m3ToneColor(baseHue, surfaceChroma * 1.15f, 21.5f),
                onSurfaceVariant = onSurfaceVariant,
                surfaceTint = primary,
                surfaceDim = m3ToneColor(baseHue, surfaceChroma, 6.5f),
                surfaceBright = m3ToneColor(baseHue, surfaceChroma * 1.15f, 24.5f),
                surfaceContainerLowest = m3ToneColor(baseHue, surfaceChroma * 0.95f, 5.2f),
                surfaceContainerLow = m3ToneColor(baseHue, surfaceChroma * 1.10f, 11.8f),
                surfaceContainer = m3ToneColor(baseHue, surfaceChroma * 1.15f, 14.8f),
                surfaceContainerHigh = m3ToneColor(baseHue, surfaceChroma * 1.20f, 18.8f),
                surfaceContainerHighest = m3ToneColor(baseHue, surfaceChroma * 1.25f, 23.0f),
                outline = outline,
                outlineVariant = outlineVariant,
                inverseSurface = inverseSurface,
                inverseOnSurface = inverseOnSurface,
                inversePrimary = inversePrimary
            )
        }
    } else {
        // Light Mode — Expressive Material 3 palette with unmistakably tinted surface hierarchy
        val primary = when {
            isNeutralSeed -> m3ToneColor(baseHue, 0.08f, 32f)
            seedColor.luminance() > 0.42f -> blendColors(seedColor, Color.Black, 0.30f)
            seedColor.luminance() < 0.04f -> blendColors(seedColor, Color.White, 0.16f)
            else -> seedColor.copy(alpha = 1f)
        }
        val onPrimary = pickBestOnColor(primary, m3ToneColor(baseHue, primaryChroma, 10f), Color.White)
        val primaryContainer = m3ToneColor(baseHue, (primaryChroma * 0.78f).coerceIn(0.10f, 0.80f), 87.5f)
        val onPrimaryContainer = pickBestOnColor(primaryContainer, m3ToneColor(baseHue, primaryChroma, 13f), Color.White)

        val secondary = m3ToneColor(secondaryHue, (secondaryChroma * 1.15f).coerceIn(0.12f, 0.72f), 40f)
        val onSecondary = pickBestOnColor(secondary, m3ToneColor(secondaryHue, secondaryChroma, 10f), Color.White)
        val secondaryContainer = m3ToneColor(secondaryHue, (secondaryChroma * 0.90f).coerceIn(0.10f, 0.60f), 86.5f)
        val onSecondaryContainer = pickBestOnColor(secondaryContainer, m3ToneColor(secondaryHue, secondaryChroma, 14f), Color.White)

        val tertiary = m3ToneColor(tertiaryHue, tertiaryChroma, 40f)
        val onTertiary = pickBestOnColor(tertiary, m3ToneColor(tertiaryHue, tertiaryChroma, 10f), Color.White)
        val tertiaryContainer = m3ToneColor(tertiaryHue, (tertiaryChroma * 0.78f).coerceIn(0.12f, 0.65f), 88.5f)
        val onTertiaryContainer = pickBestOnColor(tertiaryContainer, m3ToneColor(tertiaryHue, tertiaryChroma, 14f), Color.White)

        val onSurface = m3ToneColor(baseHue, (surfaceChroma * 0.65f).coerceAtMost(0.24f), 11f)
        val onSurfaceVariant = m3ToneColor(baseHue, (surfaceChroma * 0.85f).coerceAtMost(0.32f), 32f)
        val outline = m3ToneColor(baseHue, (surfaceChroma * 0.90f).coerceAtMost(0.34f), 50f)
        val outlineVariant = m3ToneColor(baseHue, (surfaceChroma * 1.05f).coerceAtMost(0.40f), 81.5f)
        val inverseSurface = m3ToneColor(baseHue, (surfaceChroma * 0.70f).coerceAtMost(0.24f), 17f)
        val inverseOnSurface = m3ToneColor(baseHue, (surfaceChroma * 0.40f).coerceAtMost(0.14f), 95f)
        val inversePrimary = m3ToneColor(baseHue, primaryChroma, 78f)

        return lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = m3ToneColor(baseHue, surfaceChroma * 1.05f, 96.4f),
            onBackground = onSurface,
            surface = m3ToneColor(baseHue, surfaceChroma * 1.05f, 96.4f),
            onSurface = onSurface,
            surfaceVariant = m3ToneColor(baseHue, surfaceChroma * 1.20f, 89.2f),
            onSurfaceVariant = onSurfaceVariant,
            surfaceTint = primary,
            surfaceDim = m3ToneColor(baseHue, surfaceChroma * 1.15f, 88.0f),
            surfaceBright = m3ToneColor(baseHue, surfaceChroma * 0.85f, 98.4f),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = m3ToneColor(baseHue, surfaceChroma * 1.10f, 94.2f),
            surfaceContainer = m3ToneColor(baseHue, surfaceChroma * 1.18f, 91.6f),
            surfaceContainerHigh = m3ToneColor(baseHue, surfaceChroma * 1.25f, 89.0f),
            surfaceContainerHighest = m3ToneColor(baseHue, surfaceChroma * 1.32f, 86.2f),
            outline = outline,
            outlineVariant = outlineVariant,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            inversePrimary = inversePrimary
        )
    }
}

fun resolveAppColorScheme(
    context: android.content.Context,
    darkTheme: Boolean,
    primaryColorOption: AppPrimaryColorOption,
    customPrimaryColorArgb: Long,
    amoledDark: Boolean = false
): ColorScheme {
    if (primaryColorOption == AppPrimaryColorOption.SYSTEM_DYNAMIC &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        return runCatching {
            if (darkTheme) {
                val dynDark = dynamicDarkColorScheme(context)
                if (amoledDark) {
                    dynDark.copy(
                        background = Color(0xFF000000),
                        surface = PaperSurfaceDark,
                        surfaceVariant = WarmSurfaceVariantDark,
                        surfaceContainerLowest = AmoledSurfaceContainerLowest,
                        surfaceContainerLow = AmoledSurfaceContainerLow,
                        surfaceContainer = AmoledSurfaceContainer,
                        surfaceContainerHigh = AmoledSurfaceContainerHigh,
                        surfaceContainerHighest = AmoledSurfaceContainerHighest,
                        surfaceTint = Color.Transparent
                    )
                } else {
                    dynDark
                }
            } else {
                dynamicLightColorScheme(context)
            }
        }.getOrElse {
            buildExpressiveM3ColorScheme(
                seedColor = AppPrimaryColorOption.KIWI_GREEN.lightPrimary,
                darkTheme = darkTheme,
                amoledDark = amoledDark
            )
        }
    }

    val seedColor = when (primaryColorOption) {
        AppPrimaryColorOption.CUSTOM_COLOR -> Color((customPrimaryColorArgb or 0xFF000000L).toInt()).copy(alpha = 1f)
        AppPrimaryColorOption.SYSTEM_DYNAMIC -> AppPrimaryColorOption.KIWI_GREEN.lightPrimary
        else -> primaryColorOption.lightPrimary
    }

    return buildExpressiveM3ColorScheme(
        seedColor = seedColor,
        darkTheme = darkTheme,
        amoledDark = amoledDark
    )
}

@Composable
private fun animateThemeColor(target: Color): Color {
    val animated by androidx.compose.animation.animateColorAsState(
        targetValue = target,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 240),
        label = "m3_theme_color"
    )
    return animated
}

@Composable
private fun rememberAnimatedColorScheme(target: ColorScheme): ColorScheme {
    return target.copy(
        primary = animateThemeColor(target.primary),
        onPrimary = animateThemeColor(target.onPrimary),
        primaryContainer = animateThemeColor(target.primaryContainer),
        onPrimaryContainer = animateThemeColor(target.onPrimaryContainer),
        secondary = animateThemeColor(target.secondary),
        onSecondary = animateThemeColor(target.onSecondary),
        secondaryContainer = animateThemeColor(target.secondaryContainer),
        onSecondaryContainer = animateThemeColor(target.onSecondaryContainer),
        tertiary = animateThemeColor(target.tertiary),
        onTertiary = animateThemeColor(target.onTertiary),
        tertiaryContainer = animateThemeColor(target.tertiaryContainer),
        onTertiaryContainer = animateThemeColor(target.onTertiaryContainer),
        background = animateThemeColor(target.background),
        onBackground = animateThemeColor(target.onBackground),
        surface = animateThemeColor(target.surface),
        onSurface = animateThemeColor(target.onSurface),
        surfaceVariant = animateThemeColor(target.surfaceVariant),
        onSurfaceVariant = animateThemeColor(target.onSurfaceVariant),
        surfaceTint = animateThemeColor(target.surfaceTint),
        surfaceDim = animateThemeColor(target.surfaceDim),
        surfaceBright = animateThemeColor(target.surfaceBright),
        surfaceContainerLowest = animateThemeColor(target.surfaceContainerLowest),
        surfaceContainerLow = animateThemeColor(target.surfaceContainerLow),
        surfaceContainer = animateThemeColor(target.surfaceContainer),
        surfaceContainerHigh = animateThemeColor(target.surfaceContainerHigh),
        surfaceContainerHighest = animateThemeColor(target.surfaceContainerHighest),
        outline = animateThemeColor(target.outline),
        outlineVariant = animateThemeColor(target.outlineVariant),
        inverseSurface = animateThemeColor(target.inverseSurface),
        inverseOnSurface = animateThemeColor(target.inverseOnSurface),
        inversePrimary = animateThemeColor(target.inversePrimary)
    )
}

@Composable
fun OneFamilyTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    darkTheme: Boolean = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    },
    primaryColorOption: AppPrimaryColorOption? = null,
    customPrimaryColorArgb: Long? = null,
    amoledDark: Boolean? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val observedPrimaryOption by LocalAccountSessionManager.primaryColorOption.collectAsStateWithLifecycle()
    val observedCustomArgb by LocalAccountSessionManager.customPrimaryColorArgb.collectAsStateWithLifecycle()
    val observedAmoledDark by LocalAccountSessionManager.amoledDarkEnabled.collectAsStateWithLifecycle()
    val effectivePrimaryOption = primaryColorOption ?: observedPrimaryOption
    val effectiveCustomArgb = customPrimaryColorArgb ?: observedCustomArgb
    val effectiveAmoledDark = amoledDark ?: observedAmoledDark

    androidx.compose.runtime.SideEffect {
        val window = (context as? android.app.Activity)?.window
        if (window != null) {
            val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp.coerceAtLeast(320)
    val screenHeightDp = configuration.screenHeightDp.coerceAtLeast(480)

    val rawWidthScale = screenWidthDp / 390f
    val rawHeightScale = screenHeightDp / 844f
    val fontScale = configuration.fontScale.let { if (it.isFinite() && it > 0f) it else 1f }
    val widthScale = if (rawWidthScale.isFinite() && rawWidthScale > 0f) rawWidthScale.coerceIn(0.82f, 1.30f) else 1f
    val heightScale = if (rawHeightScale.isFinite() && rawHeightScale > 0f) rawHeightScale.coerceIn(0.82f, 1.30f) else 1f

    val appDimens = remember(screenWidthDp, screenHeightDp) {
        val sw = screenWidthDp.dp
        val sh = screenHeightDp.dp
        AppDimens(
            screenWidth = sw,
            screenHeight = sh,
            widthScale = widthScale,
            heightScale = heightScale,
            horizontalPadding = (sw * 0.044f).coerceIn(14.dp, 28.dp),
            cardPadding = (sw * 0.046f).coerceIn(16.dp, 26.dp),
            itemSpacing = (sh * 0.014f).coerceIn(8.dp, 18.dp),
            cardCornerRadius = (sw * 0.060f).coerceIn(20.dp, 30.dp),
            smallCornerRadius = (sw * 0.040f).coerceIn(14.dp, 20.dp),
            rowIconBoxSize = (sw * 0.116f).coerceIn(44.dp, 54.dp),
            rowIconSize = (sw * 0.056f).coerceIn(20.dp, 28.dp),
            pulseRingSize = (sw * 0.225f).coerceIn(76.dp, 116.dp),
            donutChartSize = (sw * 0.32f).coerceIn(106.dp, 164.dp),
            barChartHeight = (sh * 0.18f).coerceIn(128.dp, 196.dp),
            navPillHeight = (sh * 0.058f).coerceAtLeast(48.dp),
            navItemWidth = (sw * 0.155f).coerceAtLeast(52.dp),
            bottomListPadding = (sh * 0.12f).coerceIn(88.dp, 140.dp)
        )
    }

    val responsiveTypography = remember(widthScale, fontScale) {
        runCatching { buildResponsiveTypography(scale = widthScale, fontScale = fontScale) }
            .getOrElse { Typography }
    }

    val targetColorScheme = remember(context, darkTheme, effectivePrimaryOption, effectiveCustomArgb, effectiveAmoledDark) {
        resolveAppColorScheme(
            context = context,
            darkTheme = darkTheme,
            primaryColorOption = effectivePrimaryOption,
            customPrimaryColorArgb = effectiveCustomArgb,
            amoledDark = effectiveAmoledDark
        )
    }
    val animatedColorScheme = rememberAnimatedColorScheme(targetColorScheme)

    CompositionLocalProvider(LocalAppDimens provides appDimens) {
        MaterialTheme(
            colorScheme = animatedColorScheme,
            typography = responsiveTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

