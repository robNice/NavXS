package de.robnice.navxs.data.models

import de.robnice.navxs.domain.HapticFeedbackPolicy

/** Global haptic feedback for the overlay buttons, shared by every selected app. */
data class HapticFeedbackSettings(
    val enabled: Boolean = false,
    val strengthPercent: Int = HapticFeedbackPolicy.DefaultStrengthPercent
)
