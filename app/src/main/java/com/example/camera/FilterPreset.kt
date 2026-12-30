package com.example.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.Color as ComposeColor
import kotlin.math.max
import kotlin.math.min

/**
 * Real-time photographic filters inspired by iOS Camera Photographic Styles & classic film.
 *
 * Every filter defines exact linear transform parameters that feed a single mathematical
 * 4x5 color matrix used verbatim by:
 * 1. The live OpenGL ES 2.0 camera viewfinder shader
 * 2. The full-resolution JPEG capture processor
 * 3. The live Compose filter strip thumbnails
 */
enum class FilterPreset(
    val id: String,
    val displayName: String,
    val shortName: String,
    val saturation: Float = 1f,
    val contrast: Float = 1f,
    val brightness: Float = 0f,
    val rScale: Float = 1f,
    val gScale: Float = 1f,
    val bScale: Float = 1f,
    val rOffset: Float = 0f,
    val gOffset: Float = 0f,
    val bOffset: Float = 0f,
    val lift: Float = 0f,
    val vignette: Float = 0f,
    val glow: Float = 0f,
    val isMonochrome: Boolean = false,
    val swatchStart: ComposeColor,
    val swatchEnd: ComposeColor,
) {
    ORIGINAL(
        id = "original",
        displayName = "Original",
        shortName = "Original",
        swatchStart = ComposeColor(0xFF485563),
        swatchEnd = ComposeColor(0xFF29323C),
    ),
    VIVID(
        id = "vivid",
        displayName = "Vivid",
        shortName = "Vivid",
        saturation = 1.38f,
        contrast = 1.12f,
        brightness = 4f,
        rScale = 1.02f,
        gScale = 1.01f,
        bScale = 1.04f,
        swatchStart = ComposeColor(0xFFFF6B6B),
        swatchEnd = ComposeColor(0xFF4ECDC4),
    ),
    VIVID_WARM(
        id = "vivid_warm",
        displayName = "Vivid Warm",
        shortName = "Warm",
        saturation = 1.32f,
        contrast = 1.10f,
        brightness = 5f,
        rScale = 1.10f,
        gScale = 1.02f,
        bScale = 0.88f,
        rOffset = 7f,
        bOffset = -5f,
        swatchStart = ComposeColor(0xFFFF9A44),
        swatchEnd = ComposeColor(0xFFFC6076),
    ),
    VIVID_COOL(
        id = "vivid_cool",
        displayName = "Vivid Cool",
        shortName = "Cool",
        saturation = 1.28f,
        contrast = 1.12f,
        brightness = 3f,
        rScale = 0.90f,
        gScale = 1.02f,
        bScale = 1.14f,
        bOffset = 8f,
        swatchStart = ComposeColor(0xFF2193B0),
        swatchEnd = ComposeColor(0xFF6DD5ED),
    ),
    DRAMATIC(
        id = "dramatic",
        displayName = "Dramatic",
        shortName = "Dramatic",
        saturation = 0.72f,
        contrast = 1.32f,
        brightness = -12f,
        vignette = 0.36f,
        swatchStart = ComposeColor(0xFF2C3E50),
        swatchEnd = ComposeColor(0xFF4CA1AF),
    ),
    DRAMATIC_WARM(
        id = "dramatic_warm",
        displayName = "Dram. Warm",
        shortName = "D. Warm",
        saturation = 0.78f,
        contrast = 1.30f,
        brightness = -10f,
        rScale = 1.10f,
        gScale = 1.0f,
        bScale = 0.84f,
        rOffset = 6f,
        vignette = 0.34f,
        swatchStart = ComposeColor(0xFF8E4427),
        swatchEnd = ComposeColor(0xFF2C1E1B),
    ),
    DRAMATIC_COOL(
        id = "dramatic_cool",
        displayName = "Dram. Cool",
        shortName = "D. Cool",
        saturation = 0.68f,
        contrast = 1.34f,
        brightness = -12f,
        rScale = 0.86f,
        gScale = 0.98f,
        bScale = 1.14f,
        bOffset = 6f,
        vignette = 0.38f,
        swatchStart = ComposeColor(0xFF1F4068),
        swatchEnd = ComposeColor(0xFF162447),
    ),
    MONO(
        id = "mono",
        displayName = "Mono",
        shortName = "Mono",
        saturation = 0f,
        contrast = 1.12f,
        brightness = 2f,
        isMonochrome = true,
        swatchStart = ComposeColor(0xFF8E9EAB),
        swatchEnd = ComposeColor(0xFF2C3136),
    ),
    SILVERTONE(
        id = "silvertone",
        displayName = "Silvertone",
        shortName = "Silver",
        saturation = 0f,
        contrast = 1.24f,
        brightness = 6f,
        lift = 8f,
        vignette = 0.20f,
        isMonochrome = true,
        swatchStart = ComposeColor(0xFFE0E4E8),
        swatchEnd = ComposeColor(0xFF5A626A),
    ),
    NOIR(
        id = "noir",
        displayName = "Noir",
        shortName = "Noir",
        saturation = 0f,
        contrast = 1.48f,
        brightness = -16f,
        vignette = 0.56f,
        isMonochrome = true,
        swatchStart = ComposeColor(0xFF434343),
        swatchEnd = ComposeColor(0xFF000000),
    ),
    GOLDEN(
        id = "golden",
        displayName = "Golden",
        shortName = "Golden",
        saturation = 1.16f,
        contrast = 1.08f,
        brightness = 6f,
        rScale = 1.12f,
        gScale = 1.03f,
        bScale = 0.80f,
        rOffset = 10f,
        gOffset = 4f,
        lift = 10f,
        glow = 0.22f,
        vignette = 0.14f,
        swatchStart = ComposeColor(0xFFF6D365),
        swatchEnd = ComposeColor(0xFFFDA085),
    ),
    BLOOM(
        id = "bloom",
        displayName = "Bloom",
        shortName = "Bloom",
        saturation = 1.08f,
        contrast = 0.94f,
        brightness = 12f,
        rScale = 1.04f,
        gScale = 1.01f,
        bScale = 1.02f,
        lift = 18f,
        glow = 0.42f,
        swatchStart = ComposeColor(0xFFFFD1DC),
        swatchEnd = ComposeColor(0xFFB5EAD7),
    ),
    FADE(
        id = "fade",
        displayName = "Fade",
        shortName = "Fade",
        saturation = 0.72f,
        contrast = 0.88f,
        brightness = 8f,
        rScale = 1.02f,
        gScale = 1.0f,
        bScale = 0.98f,
        lift = 28f,
        vignette = 0.16f,
        swatchStart = ComposeColor(0xFFA8B8C8),
        swatchEnd = ComposeColor(0xFF5D6D7E),
    ),
    EMERALD(
        id = "emerald",
        displayName = "Emerald",
        shortName = "Emerald",
        saturation = 1.08f,
        contrast = 1.16f,
        brightness = -2f,
        rScale = 0.92f,
        gScale = 1.08f,
        bScale = 0.98f,
        gOffset = 5f,
        bOffset = 2f,
        vignette = 0.22f,
        swatchStart = ComposeColor(0xFF11998E),
        swatchEnd = ComposeColor(0xFF1E3C2F),
    );

    companion object {
        fun fromId(id: String?): FilterPreset =
            entries.firstOrNull { it.id == id } ?: ORIGINAL
    }
}

object FilterMath {

    /**
     * Builds the exact 4x5 Android ColorMatrix array for [preset] blended with Original
     * according to [intensity] in [0f, 1f]. Offset values (indices 4, 9, 14) are in 0..255 scale.
     */
    fun buildColorMatrix(
        preset: FilterPreset,
        intensity: Float,
        isPortraitBoost: Boolean = false,
    ): FloatArray {
        val t = intensity.coerceIn(0f, 1f)
        val portraitSat = if (isPortraitBoost) 1.06f else 1f
        val portraitWarm = if (isPortraitBoost) 4f else 0f

        if (preset == FilterPreset.ORIGINAL && !isPortraitBoost) {
            return identityMatrix()
        }

        val sat = lerp(1f, preset.saturation, t) * portraitSat
        val contrast = lerp(1f, preset.contrast, t)
        val brightness = lerp(0f, preset.brightness, t)
        val rScale = lerp(1f, preset.rScale, t)
        val gScale = lerp(1f, preset.gScale, t)
        val bScale = lerp(1f, preset.bScale, t)
        val rOffset = lerp(0f, preset.rOffset, t) + portraitWarm
        val gOffset = lerp(0f, preset.gOffset, t) + (portraitWarm * 0.4f)
        val bOffset = lerp(0f, preset.bOffset, t) - (portraitWarm * 0.25f)
        val lift = lerp(0f, preset.lift, t)

        // 1. Saturation matrix (ITU-R BT.709 luminance weights)
        val satMatrix = ColorMatrix().apply { setSaturation(sat) }

        // 2. Contrast + white balance scale + brightness + shadow lift
        val cShift = (-0.5f * contrast + 0.5f) * 255f
        val scaleContrast = ColorMatrix(
            floatArrayOf(
                contrast * rScale, 0f, 0f, 0f, cShift + brightness + rOffset + lift,
                0f, contrast * gScale, 0f, 0f, cShift + brightness + gOffset + lift,
                0f, 0f, contrast * bScale, 0f, cShift + brightness + bOffset + lift,
                0f, 0f, 0f, 1f, 0f,
            )
        )

        // Combine: apply saturation first, then tone/balance
        scaleContrast.preConcat(satMatrix)
        return scaleContrast.array.copyOf()
    }

    /**
     * Converts an Android 4x5 row-major matrix (0..255 offsets) into OpenGL ES 2.0 column-major
     * mat4 (3x3 linear transform + alpha) and vec4 normalized offset (0..1 range).
     */
    fun toGlUniforms(colorMatrix: FloatArray): Pair<FloatArray, FloatArray> {
        val mat4 = floatArrayOf(
            colorMatrix[0], colorMatrix[5], colorMatrix[10], 0f,
            colorMatrix[1], colorMatrix[6], colorMatrix[11], 0f,
            colorMatrix[2], colorMatrix[7], colorMatrix[12], 0f,
            0f, 0f, 0f, 1f,
        )
        val offset = floatArrayOf(
            colorMatrix[4] / 255f,
            colorMatrix[9] / 255f,
            colorMatrix[14] / 255f,
            0f,
        )
        return mat4 to offset
    }

    fun vignetteStrength(preset: FilterPreset, intensity: Float, isPortraitMode: Boolean): Float {
        val base = preset.vignette * intensity.coerceIn(0f, 1f)
        return if (isPortraitMode) max(base, 0.28f) else base
    }

    fun glowStrength(preset: FilterPreset, intensity: Float): Float =
        preset.glow * intensity.coerceIn(0f, 1f)

    /**
     * Applies the exact same filter math, vignette, and bloom glow directly to a full-resolution
     * captured Bitmap before writing to MediaStore.
     */
    fun applyToBitmap(
        source: Bitmap,
        preset: FilterPreset,
        intensity: Float,
        isPortraitMode: Boolean = false,
    ): Bitmap {
        val w = source.width
        val h = source.height
        val matrix = buildColorMatrix(preset, intensity, isPortraitBoost = isPortraitMode)
        val vignette = vignetteStrength(preset, intensity, isPortraitMode)
        val glow = glowStrength(preset, intensity)

        if (preset == FilterPreset.ORIGINAL && vignette <= 0.01f && glow <= 0.01f && !isPortraitMode) {
            return source
        }

        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(matrix))
        }
        canvas.drawBitmap(source, 0f, 0f, paint)

        // Subtle warm/soft highlight bloom overlay matching the GL shader
        if (glow > 0.01f) {
            val glowAlpha = (min(1f, glow) * 42f).toInt().coerceIn(0, 64)
            val glowColor = if (preset == FilterPreset.GOLDEN) {
                Color.argb(glowAlpha, 255, 224, 168)
            } else {
                Color.argb(glowAlpha, 255, 245, 238)
            }
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * 0.5f,
                    h * 0.45f,
                    max(w, h) * 0.72f,
                    glowColor,
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glowPaint)
        }

        // Exact matching radial edge vignette
        if (vignette > 0.01f) {
            val edgeAlpha = (min(0.85f, vignette) * 210f).toInt().coerceIn(0, 210)
            val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * 0.5f,
                    h * 0.5f,
                    max(w, h) * 0.68f,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.TRANSPARENT,
                        Color.argb((edgeAlpha * 0.42f).toInt(), 0, 0, 0),
                        Color.argb(edgeAlpha, 0, 0, 0),
                    ),
                    floatArrayOf(0f, 0.45f, 0.76f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), vignettePaint)
        }

        return output
    }

    private fun identityMatrix(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
