package de.robnice.navxs.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HapticFeedbackPolicyTest {
    @Test
    fun missingStrengthFallsBackToDefault() {
        assertThat(HapticFeedbackPolicy.sanitizeStrength(null))
            .isEqualTo(HapticFeedbackPolicy.DefaultStrengthPercent)
    }

    @Test
    fun strengthRangeIsZeroToTwoHundredPercent() {
        assertThat(HapticFeedbackPolicy.MinStrengthPercent).isEqualTo(0)
        assertThat(HapticFeedbackPolicy.MaxStrengthPercent).isEqualTo(200)
    }

    @Test
    fun strengthIsClampedToSupportedRange() {
        assertThat(HapticFeedbackPolicy.sanitizeStrength(0)).isEqualTo(0)
        assertThat(HapticFeedbackPolicy.sanitizeStrength(-40)).isEqualTo(0)
        assertThat(HapticFeedbackPolicy.sanitizeStrength(250)).isEqualTo(200)
        assertThat(HapticFeedbackPolicy.sanitizeStrength(150)).isEqualTo(150)
    }

    @Test
    fun zeroStrengthProducesNoVibration() {
        assertThat(HapticFeedbackPolicy.pattern(0, primitiveSupported = true, amplitudeControl = true))
            .isEqualTo(HapticPattern.None)
        assertThat(HapticFeedbackPolicy.pattern(0, primitiveSupported = false, amplitudeControl = false))
            .isEqualTo(HapticPattern.None)
    }

    @Test
    fun boostAboveHundredPercentUsesFullAmplitudeAndLongerPulse() {
        val full = HapticFeedbackPolicy.pattern(100, primitiveSupported = false, amplitudeControl = true)
        val boosted = HapticFeedbackPolicy.pattern(150, primitiveSupported = false, amplitudeControl = true)
        val max = HapticFeedbackPolicy.pattern(200, primitiveSupported = false, amplitudeControl = true)

        full as HapticPattern.OneShot
        boosted as HapticPattern.OneShot
        max as HapticPattern.OneShot
        assertThat(boosted.amplitude).isEqualTo(255)
        assertThat(max.amplitude).isEqualTo(255)
        assertThat(boosted.durationMs).isGreaterThan(full.durationMs)
        assertThat(max.durationMs).isGreaterThan(boosted.durationMs)
    }

    @Test
    fun boostWithPrimitivesKeepsTheClickAndAddsAGrowingTail() {
        val full = HapticFeedbackPolicy.pattern(100, primitiveSupported = true, amplitudeControl = true)
        val slight = HapticFeedbackPolicy.pattern(110, primitiveSupported = true, amplitudeControl = true)
        val half = HapticFeedbackPolicy.pattern(150, primitiveSupported = true, amplitudeControl = true)
        val max = HapticFeedbackPolicy.pattern(200, primitiveSupported = true, amplitudeControl = true)

        assertThat(full).isEqualTo(HapticPattern.Primitive(scale = 1f))
        slight as HapticPattern.Primitive
        half as HapticPattern.Primitive
        max as HapticPattern.Primitive
        assertThat(slight.scale).isEqualTo(1f)
        assertThat(slight.tailScale).isWithin(0.001f).of(0.1f)
        assertThat(half.tailScale).isWithin(0.001f).of(0.5f)
        assertThat(max.tailScale).isWithin(0.001f).of(1f)
    }

    @Test
    fun boostWithoutAmplitudeControlContinuesToGrowDuration() {
        val full = HapticFeedbackPolicy.pattern(100, primitiveSupported = false, amplitudeControl = false)
        val max = HapticFeedbackPolicy.pattern(200, primitiveSupported = false, amplitudeControl = false)

        full as HapticPattern.OneShot
        max as HapticPattern.OneShot
        assertThat(max.amplitude).isEqualTo(HapticPattern.OneShot.DefaultAmplitude)
        assertThat(max.durationMs).isGreaterThan(full.durationMs)
    }

    @Test
    fun strengthSnapsToTenPercentSteps() {
        assertThat(HapticFeedbackPolicy.sanitizeStrength(44)).isEqualTo(40)
        assertThat(HapticFeedbackPolicy.sanitizeStrength(45)).isEqualTo(50)
        assertThat(HapticFeedbackPolicy.sanitizeStrength(100)).isEqualTo(100)
    }

    @Test
    fun primitiveIsPreferredAndScalesWithStrength() {
        val light = HapticFeedbackPolicy.pattern(20, primitiveSupported = true, amplitudeControl = true)
        val strong = HapticFeedbackPolicy.pattern(100, primitiveSupported = true, amplitudeControl = true)

        assertThat(light).isEqualTo(HapticPattern.Primitive(scale = 0.2f))
        assertThat(strong).isEqualTo(HapticPattern.Primitive(scale = 1f))
    }

    @Test
    fun amplitudeControlScalesAmplitudeWithFixedDuration() {
        val light = HapticFeedbackPolicy.pattern(10, primitiveSupported = false, amplitudeControl = true)
        val strong = HapticFeedbackPolicy.pattern(100, primitiveSupported = false, amplitudeControl = true)

        light as HapticPattern.OneShot
        strong as HapticPattern.OneShot
        assertThat(light.durationMs).isEqualTo(strong.durationMs)
        assertThat(light.amplitude).isLessThan(strong.amplitude)
        assertThat(strong.amplitude).isEqualTo(255)
        assertThat(light.amplitude).isAtLeast(1)
    }

    @Test
    fun withoutAmplitudeControlDurationScalesWithDefaultAmplitude() {
        val light = HapticFeedbackPolicy.pattern(10, primitiveSupported = false, amplitudeControl = false)
        val strong = HapticFeedbackPolicy.pattern(100, primitiveSupported = false, amplitudeControl = false)

        light as HapticPattern.OneShot
        strong as HapticPattern.OneShot
        assertThat(light.amplitude).isEqualTo(HapticPattern.OneShot.DefaultAmplitude)
        assertThat(strong.amplitude).isEqualTo(HapticPattern.OneShot.DefaultAmplitude)
        assertThat(light.durationMs).isLessThan(strong.durationMs)
    }

    @Test
    fun invalidStrengthIsSanitizedBeforeMapping() {
        val clamped = HapticFeedbackPolicy.pattern(500, primitiveSupported = true, amplitudeControl = true)
        val max = HapticFeedbackPolicy.pattern(200, primitiveSupported = true, amplitudeControl = true)

        assertThat(clamped).isEqualTo(max)
    }
}
