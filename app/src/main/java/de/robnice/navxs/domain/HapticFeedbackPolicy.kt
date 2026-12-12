package de.robnice.navxs.domain

import kotlin.math.roundToInt

/** Device-independent description of one haptic tick. */
sealed interface HapticPattern {
    /** Strength 0 %: nothing is played. */
    data object None : HapticPattern

    /**
     * Click primitive of a vibration composition, [scale] in 0..1. A [tailScale] above 0 appends a
     * second click right after the first one (boost above 100 %).
     */
    data class Primitive(val scale: Float, val tailScale: Float = 0f) : HapticPattern

    /** Single vibration pulse; [amplitude] is 1..255 or [DefaultAmplitude]. */
    data class OneShot(val durationMs: Long, val amplitude: Int) : HapticPattern {
        companion object {
            /** Mirrors VibrationEffect.DEFAULT_AMPLITUDE for vibrators without amplitude control. */
            const val DefaultAmplitude = -1
        }
    }
}

object HapticFeedbackPolicy {
    const val MinStrengthPercent = 0
    const val MaxStrengthPercent = 200
    const val DefaultStrengthPercent = 100
    const val StrengthStepPercent = 10

    /** Strength that the vibrator reaches with its regular click; everything above is boost. */
    private const val NormalStrengthPercent = 100
    private const val AmplitudeDurationMs = 20L
    private const val MaxBoostDurationMs = 60L
    private const val MinFallbackDurationMs = 8L
    private const val NormalFallbackDurationMs = 30L
    private const val MaxFallbackDurationMs = 60L
    private const val MaxAmplitude = 255

    fun sanitizeStrength(percent: Int?): Int {
        val value = percent ?: return DefaultStrengthPercent
        val snapped = (value / StrengthStepPercent.toFloat()).roundToInt() * StrengthStepPercent
        return snapped.coerceIn(MinStrengthPercent, MaxStrengthPercent)
    }

    /**
     * Up to 100 % the best supported pattern is scaled: click primitive, amplitude or (without
     * amplitude control) duration. Above 100 % the vibrator already runs at full amplitude, so the
     * boost lengthens the effect instead. With primitives it stays a click and gets a growing second
     * click, so 110 % is only slightly stronger than 100 %.
     */
    fun pattern(
        strengthPercent: Int,
        primitiveSupported: Boolean,
        amplitudeControl: Boolean
    ): HapticPattern {
        val strength = sanitizeStrength(strengthPercent)
        if (strength <= 0) return HapticPattern.None
        if (strength > NormalStrengthPercent) {
            val boost = (strength - NormalStrengthPercent) /
                (MaxStrengthPercent - NormalStrengthPercent).toFloat()
            return if (primitiveSupported) {
                HapticPattern.Primitive(scale = 1f, tailScale = boost)
            } else if (amplitudeControl) {
                HapticPattern.OneShot(
                    durationMs = interpolate(AmplitudeDurationMs, MaxBoostDurationMs, boost),
                    amplitude = MaxAmplitude
                )
            } else {
                HapticPattern.OneShot(
                    durationMs = interpolate(NormalFallbackDurationMs, MaxFallbackDurationMs, boost),
                    amplitude = HapticPattern.OneShot.DefaultAmplitude
                )
            }
        }
        val fraction = strength / NormalStrengthPercent.toFloat()
        return when {
            primitiveSupported -> HapticPattern.Primitive(scale = fraction)
            amplitudeControl -> HapticPattern.OneShot(
                durationMs = AmplitudeDurationMs,
                amplitude = (MaxAmplitude * fraction).roundToInt().coerceIn(1, MaxAmplitude)
            )
            else -> HapticPattern.OneShot(
                durationMs = interpolate(MinFallbackDurationMs, NormalFallbackDurationMs, fraction),
                amplitude = HapticPattern.OneShot.DefaultAmplitude
            )
        }
    }

    private fun interpolate(from: Long, to: Long, fraction: Float): Long =
        from + ((to - from) * fraction).roundToInt()
}
