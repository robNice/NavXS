package de.robnice.navxs.data

import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.ShapeDrawable
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppIconNormalizerTest {
    private val resources = ApplicationProvider.getApplicationContext<android.content.Context>().resources

    @Test
    fun targetSizeDownscalesHugeSquareIcon() {
        assertThat(calculateAppIconSize(6528, 6528, maximumPx = 144)).isEqualTo(144 to 144)
    }

    @Test
    fun targetSizeKeepsAspectRatioOfNonSquareIcon() {
        assertThat(calculateAppIconSize(4000, 2000, maximumPx = 144)).isEqualTo(144 to 72)
    }

    @Test
    fun targetSizeDoesNotUpscaleSmallIcon() {
        assertThat(calculateAppIconSize(96, 96, maximumPx = 144)).isEqualTo(96 to 96)
    }

    @Test
    fun targetSizeFallsBackToMaximumForDrawablesWithoutIntrinsicSize() {
        assertThat(calculateAppIconSize(-1, -1, maximumPx = 144)).isEqualTo(144 to 144)
    }

    @Test
    fun normalizeReplacesHugeIconWithBoundedBitmap() {
        val huge = ShapeDrawable().apply {
            intrinsicWidth = 6528
            intrinsicHeight = 6528
        }

        val normalized = normalizeAppIcon(resources, huge, maximumPx = 144)

        assertThat(normalized).isInstanceOf(BitmapDrawable::class.java)
        val bitmap = (normalized as BitmapDrawable).bitmap
        assertThat(bitmap.width).isEqualTo(144)
        assertThat(bitmap.height).isEqualTo(144)
    }

    @Test
    fun normalizeRendersDrawableWithoutIntrinsicSizeAtMaximum() {
        val normalized = normalizeAppIcon(resources, ColorDrawable(0xFF00FF00.toInt()), maximumPx = 144)

        val bitmap = (normalized as BitmapDrawable).bitmap
        assertThat(bitmap.width).isEqualTo(144)
        assertThat(bitmap.height).isEqualTo(144)
    }
}
