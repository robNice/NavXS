package de.robnice.navxs.data

import android.content.res.Resources
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.drawable.toBitmap
import kotlin.math.roundToInt

/**
 * Some apps ship icons with huge intrinsic sizes (e.g. 6528 x 6528 px). Rendering such an icon
 * at its intrinsic size exceeds the canvas bitmap limit and crashes with
 * "Canvas: trying to draw too large bitmap", so every icon is rasterized to a bounded size.
 */
internal fun normalizeAppIcon(resources: Resources, drawable: Drawable, maximumPx: Int): Drawable {
    val (width, height) = calculateAppIconSize(
        intrinsicWidth = drawable.intrinsicWidth,
        intrinsicHeight = drawable.intrinsicHeight,
        maximumPx = maximumPx
    )
    return BitmapDrawable(resources, drawable.toBitmap(width, height))
}

internal fun calculateAppIconSize(
    intrinsicWidth: Int,
    intrinsicHeight: Int,
    maximumPx: Int
): Pair<Int, Int> {
    if (intrinsicWidth <= 0 || intrinsicHeight <= 0) {
        return maximumPx to maximumPx
    }
    val scale = minOf(
        1.0,
        maximumPx.toDouble() / intrinsicWidth,
        maximumPx.toDouble() / intrinsicHeight
    )
    return (intrinsicWidth * scale).roundToInt().coerceAtLeast(1) to
        (intrinsicHeight * scale).roundToInt().coerceAtLeast(1)
}
