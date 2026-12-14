package de.robnice.navxs.accessibility

import com.google.common.truth.Truth.assertThat
import de.robnice.navxs.accessibility.WindowedModeDetector.AppWindow
import org.junit.Test

class WindowedModeDetectorTest {
    private val displayWidth = 1080
    private val displayHeight = 2400

    private fun isWindowed(vararg windows: AppWindow) =
        WindowedModeDetector.isWindowed(displayWidth, displayHeight, windows.toList())

    @Test
    fun fullscreenAppIsNotWindowed() {
        assertThat(isWindowed(AppWindow(0, 0, 1080, 2400, isActive = true))).isFalse()
    }

    @Test
    fun noActiveAppWindowIsNotWindowed() {
        assertThat(isWindowed(AppWindow(0, 0, 1080, 2400, isActive = false))).isFalse()
        assertThat(isWindowed()).isFalse()
    }

    @Test
    fun dialogOverFullscreenAppIsNotWindowed() {
        // A modal dialog is the only interactive application window; the activity behind it is not listed.
        assertThat(isWindowed(AppWindow(60, 412, 1020, 1987, isActive = true))).isFalse()
    }

    @Test
    fun freeformWindowOverLauncherIsWindowed() {
        assertThat(
            isWindowed(
                AppWindow(282, 660, 942, 1740, isActive = true),
                AppWindow(0, 0, 1080, 2400, isActive = false)
            )
        ).isTrue()
    }

    @Test
    fun portraitSplitScreenIsWindowed() {
        assertThat(
            isWindowed(
                AppWindow(0, 0, 1080, 1180, isActive = true),
                AppWindow(0, 1220, 1080, 2400, isActive = false)
            )
        ).isTrue()
    }

    @Test
    fun landscapeSplitScreenIsWindowed() {
        val windowed = WindowedModeDetector.isWindowed(
            displayWidth = 2400,
            displayHeight = 1080,
            appWindows = listOf(
                AppWindow(0, 0, 1180, 1080, isActive = true),
                AppWindow(1220, 0, 2400, 1080, isActive = false)
            )
        )

        assertThat(windowed).isTrue()
    }

    @Test
    fun fullscreenAppWithSecondaryWindowIsNotWindowed() {
        assertThat(
            isWindowed(
                AppWindow(0, 0, 1080, 2400, isActive = true),
                AppWindow(0, 0, 1080, 2400, isActive = false)
            )
        ).isFalse()
    }

    @Test
    fun nonModalPopupInsideActiveWindowDoesNotCountAsOtherApp() {
        assertThat(
            isWindowed(
                AppWindow(60, 412, 1020, 1987, isActive = true),
                AppWindow(100, 500, 900, 900, isActive = false)
            )
        ).isFalse()
    }

    // Real window lists from a Galaxy S22 (display 1080 x 2316).

    @Test
    fun samsungPopUpViewNearlyFullscreenIsWindowed() {
        val windowed = WindowedModeDetector.isWindowed(
            displayWidth = 1080,
            displayHeight = 2316,
            appWindows = listOf(
                AppWindow(53, 75, 1100, 188, isActive = false), // pop-up caption bar
                AppWindow(53, 75, 1100, 2131, isActive = true), // pop-up
                AppWindow(0, 0, 1080, 2316, isActive = false) // app behind
            )
        )

        assertThat(windowed).isTrue()
    }

    @Test
    fun samsungPopUpViewMovedPartlyOffscreenIsWindowed() {
        val windowed = WindowedModeDetector.isWindowed(
            displayWidth = 1080,
            displayHeight = 2316,
            appWindows = listOf(
                AppWindow(-74, 495, 973, 608, isActive = false),
                AppWindow(-73, 495, 973, 2551, isActive = true),
                AppWindow(0, 0, 1080, 2316, isActive = false)
            )
        )

        assertThat(windowed).isTrue()
    }

    @Test
    fun activeFullscreenAppWithInactivePopUpInFrontIsNotWindowed() {
        val windowed = WindowedModeDetector.isWindowed(
            displayWidth = 1080,
            displayHeight = 2316,
            appWindows = listOf(
                AppWindow(311, 96, 1269, 2104, isActive = false),
                AppWindow(0, 0, 1080, 2316, isActive = true)
            )
        )

        assertThat(windowed).isFalse()
    }

    @Test
    fun activeLegacyAppWithoutStatusBarAreaAndInactivePopUpIsNotWindowed() {
        val windowed = WindowedModeDetector.isWindowed(
            displayWidth = 1080,
            displayHeight = 2316,
            appWindows = listOf(
                AppWindow(311, 96, 1000, 1500, isActive = false),
                AppWindow(0, 72, 1080, 2232, isActive = true)
            )
        )

        assertThat(windowed).isFalse()
    }

    @Test
    fun samsungSplitScreenIsWindowed() {
        val windowed = WindowedModeDetector.isWindowed(
            displayWidth = 1080,
            displayHeight = 2316,
            appWindows = listOf(
                AppWindow(406, 75, 673, 145, isActive = false), // handle
                AppWindow(0, 0, 1080, 1117, isActive = true),
                AppWindow(406, 1154, 673, 1224, isActive = false), // handle
                AppWindow(0, 1140, 1080, 2316, isActive = false)
            )
        )

        assertThat(windowed).isTrue()
    }

    @Test
    fun almostFullscreenActiveWindowAloneIsNotWindowed() {
        val windowed = WindowedModeDetector.isWindowed(
            displayWidth = 1080,
            displayHeight = 2316,
            appWindows = listOf(AppWindow(0, 14, 1076, 2320, isActive = true))
        )

        assertThat(windowed).isFalse()
    }

    @Test
    fun samsungPopUpViewWithoutWindowBehindIsWindowedByItsCaptionBar() {
        // One UI does not always report the window behind the pop-up; the caption bar is always there.
        val windowed = WindowedModeDetector.isWindowed(
            displayWidth = 1080,
            displayHeight = 2316,
            appWindows = listOf(
                AppWindow(40, 75, 1062, 188, isActive = false),
                AppWindow(40, 75, 1062, 2181, isActive = true)
            )
        )

        assertThat(windowed).isTrue()
    }

    @Test
    fun windowAtTopOfFullWidthDialogIsNoCaptionBarWhenActiveCoversDisplay() {
        val windowed = WindowedModeDetector.isWindowed(
            displayWidth = 1080,
            displayHeight = 2316,
            appWindows = listOf(
                AppWindow(0, 0, 1080, 113, isActive = false),
                AppWindow(0, 0, 1080, 2316, isActive = true)
            )
        )

        assertThat(windowed).isFalse()
    }

    @Test
    fun smallWindowInsideDialogThatDoesNotSpanItsWidthIsNoCaptionBar() {
        val windowed = WindowedModeDetector.isWindowed(
            displayWidth = 1080,
            displayHeight = 2316,
            appWindows = listOf(
                AppWindow(60, 412, 600, 520, isActive = false),
                AppWindow(60, 412, 1020, 1987, isActive = true)
            )
        )

        assertThat(windowed).isFalse()
    }
}
