package de.robnice.navxs.accessibility

import kotlin.math.abs

/**
 * Detects whether the foreground app runs in a window (split screen, freeform, Samsung pop-up
 * view) instead of fullscreen, based on the interactive application windows the system reports.
 *
 * A small active window alone is not enough: a modal dialog is also small, but then it is the
 * only interactive application window. In windowed modes at least one other application window
 * (the second app or the app/launcher behind) stays interactive next to it:
 * - floating (freeform, pop-up view): a larger window behind overlaps the active one. Pop-up
 *   windows can be nearly fullscreen or moved partly off screen, so their size alone says little.
 * - split screen: the other app sits next to the active one, which is clearly smaller than the
 *   display.
 * - Samsung pop-up view: One UI does not always report the window behind the pop-up, but the
 *   pop-up always has its own caption bar window, spanning its full width at its top edge.
 */
internal object WindowedModeDetector {
    data class AppWindow(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
        val isActive: Boolean
    ) {
        val width: Int get() = right - left
        val height: Int get() = bottom - top
        val area: Long get() = width.toLong() * height.toLong()

        fun contains(other: AppWindow): Boolean =
            other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom

        fun intersects(other: AppWindow): Boolean =
            left < other.right && other.left < right && top < other.bottom && other.top < bottom
    }

    private const val EdgeToleranceRatio = 0.02f
    private const val SplitFullWidthRatio = 0.95f
    private const val SplitFullHeightRatio = 0.75f
    private const val CaptionEdgeTolerancePx = 2
    private const val CaptionMaxHeightRatio = 0.15f

    fun isWindowed(displayWidth: Int, displayHeight: Int, appWindows: List<AppWindow>): Boolean {
        val active = appWindows.firstOrNull { it.isActive } ?: return false
        if (coversDisplay(active, displayWidth, displayHeight)) return false
        if (appWindows.any { it !== active && isCaptionBarOf(it, active) }) return true

        val otherWindows = appWindows.filter { it !== active && !active.contains(it) }
        if (otherWindows.isEmpty()) return false

        val floatsOverLargerWindow = otherWindows.any { it.intersects(active) && it.area > active.area }
        if (floatsOverLargerWindow) return true

        val clearlySmallerThanDisplay = active.width < displayWidth * SplitFullWidthRatio ||
            active.height < displayHeight * SplitFullHeightRatio
        return clearlySmallerThanDisplay
    }

    private fun isCaptionBarOf(candidate: AppWindow, window: AppWindow): Boolean =
        abs(candidate.left - window.left) <= CaptionEdgeTolerancePx &&
            abs(candidate.right - window.right) <= CaptionEdgeTolerancePx &&
            abs(candidate.top - window.top) <= CaptionEdgeTolerancePx &&
            candidate.height in 1 until window.height &&
            candidate.height <= window.height * CaptionMaxHeightRatio

    private fun coversDisplay(window: AppWindow, displayWidth: Int, displayHeight: Int): Boolean {
        val toleranceX = displayWidth * EdgeToleranceRatio
        val toleranceY = displayHeight * EdgeToleranceRatio
        return window.left <= toleranceX &&
            window.top <= toleranceY &&
            window.right >= displayWidth - toleranceX &&
            window.bottom >= displayHeight - toleranceY
    }
}
