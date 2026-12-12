package de.robnice.navxs.overlay

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import de.robnice.navxs.domain.HapticFeedbackPolicy
import de.robnice.navxs.domain.HapticPattern

/** Plays the configured haptic tick on the device vibrator. */
class HapticFeedbackPlayer(context: Context) {
    private val vibrator: Vibrator? = resolveVibrator(context)?.takeIf { it.hasVibrator() }

    private val primitiveSupported: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) == true

    private val amplitudeControl: Boolean = vibrator?.hasAmplitudeControl() == true

    fun play(strengthPercent: Int) {
        val vibrator = vibrator ?: return
        val effect = when (
            val pattern = HapticFeedbackPolicy.pattern(strengthPercent, primitiveSupported, amplitudeControl)
        ) {
            HapticPattern.None -> return
            is HapticPattern.Primitive -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, pattern.scale)
                    .apply {
                        if (pattern.tailScale > 0f) {
                            addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, pattern.tailScale)
                        }
                    }
                    .compose()
            } else {
                return
            }
            is HapticPattern.OneShot -> VibrationEffect.createOneShot(pattern.durationMs, pattern.amplitude)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(
                    effect,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
        }.onFailure { Log.w(TAG, "haptic feedback failed", it) }
    }

    private companion object {
        const val TAG = "HapticFeedbackPlayer"

        fun resolveVibrator(context: Context): Vibrator? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
    }
}
