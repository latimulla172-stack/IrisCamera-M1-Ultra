package com.iriscamera.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import android.os.Build

enum class IrisAccent(val title: String, val color: Color) {
    GOLD("Antique Gold", Color(0xFFC7A568)),
    RED("Classic Red", Color(0xFFB94A4A)),
    BURGUNDY("Burgundy", Color(0xFF873D55))
}

/** Persisted visual choices for the IRIS Camera interface. */
data class IrisPalette(
    val accent: Color,
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val text: Color,
    val muted: Color,
    val outline: Color,
    val isDark: Boolean
) {
    val accentSoft: Color get() = accent.copy(alpha = if (isDark) 0.17f else 0.12f)

    companion object {
        fun create(accent: IrisAccent, dark: Boolean): IrisPalette =
            if (dark) IrisPalette(
                accent.color,
                Color(0xFF080808),
                Color(0xFF111111),
                Color(0xFF1A1A1A),
                Color(0xFFF4F1EB),
                Color(0xFF9D9A94),
                Color(0xFF30302E),
                true
            ) else IrisPalette(
                accent.color,
                Color(0xFFF5F3EF),
                Color(0xFFFFFFFF),
                Color(0xFFECE9E2),
                Color(0xFF171613),
                Color(0xFF77736B),
                Color(0xFFD9D4CA),
                false
            )
    }
}

val IrisCardRadius = 22.dp


/** Shared Liquid Glass 2.0 design tokens; effects always retain a legible fallback. */
object IrisGlassTokens {
    const val RESTING_DOCK_HEIGHT_DP = 52
    const val DOCK_HORIZONTAL_PADDING_DP = 16
    const val COMPACT_CAPSULE_WIDTH_DP = 176
    const val EXPANSION_HOLD_MILLIS = 160
    const val RELEASE_COMMIT_DEBOUNCE_MILLIS = 120
    const val ACTIVE_AMBER_ARGB = 0xFFFFD60A.toInt()
    const val GLASS_TINT_ARGB = 0xCC171717.toInt()
    const val GLASS_STROKE_ARGB = 0x55FFFFFF.toInt()

    /** AGSL RuntimeShader is available from Android 13; older devices use frosted surfaces. */
    val renderingMode: IrisGlassRenderingMode
        get() = if (Build.VERSION.SDK_INT >= 33) IrisGlassRenderingMode.AGSL else IrisGlassRenderingMode.FROSTED_FALLBACK

    /** Small reusable distortion shader; UI must still provide a non-shader fallback. */
    const val AGSL_LIQUID_GLASS_SHADER = """
        uniform shader content;
        uniform float2 resolution;
        uniform float time;
        half4 main(float2 coord) {
            float2 uv = coord / resolution;
            float2 centered = uv - 0.5;
            float ripple = sin(length(centered) * 18.0 - time * 0.7) * 0.0018;
            float2 warped = coord + normalize(centered + 0.0001) * ripple * resolution;
            return content.eval(warped);
        }
    """
}

enum class IrisGlassRenderingMode { AGSL, FROSTED_FALLBACK }
