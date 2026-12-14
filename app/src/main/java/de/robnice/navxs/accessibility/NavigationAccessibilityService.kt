package de.robnice.navxs.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import de.robnice.navxs.R
import de.robnice.navxs.data.SettingsRepository
import de.robnice.navxs.data.models.AppOverlayConfiguration
import de.robnice.navxs.data.models.HapticFeedbackSettings
import de.robnice.navxs.data.models.NavButtonType
import de.robnice.navxs.domain.AccessibilitySetupReturnPolicy
import de.robnice.navxs.domain.OverlayConfigurationResolver
import de.robnice.navxs.overlay.OverlayController
import de.robnice.navxs.overlay.OverlayViewport
import de.robnice.navxs.ui.AppForegroundState
import de.robnice.navxs.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

private const val TAG_SETUP_RETURN = "NavXsSetupReturn"

private data class ServiceInputs(
    val settings: de.robnice.navxs.data.models.OverlaySettings,
    val selectedApps: Set<String>,
    val appConfigurations: Map<String, AppOverlayConfiguration>,
    val globalOverlayOptions: GlobalOverlayOptions,
    val appUiInForeground: Boolean
)

private data class GlobalOverlayOptions(
    val burnInProtectionEnabled: Boolean,
    val hapticFeedback: HapticFeedbackSettings
)

class NavigationAccessibilityService : AccessibilityService() {
    private var scope = createServiceScope()
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var overlayController: OverlayController
    private lateinit var foregroundResolver: ForegroundPackageResolver
    private val visibilityStateMachine = OverlayVisibilityStateMachine()

    private var currentForegroundPackage: String? = null
    private var latestSettings = de.robnice.navxs.data.NavDefaults.defaultOverlaySettings()
    private var selectedApps: Set<String> = emptySet()
    private var appConfigurations: Map<String, AppOverlayConfiguration> = emptyMap()
    private var burnInProtectionEnabled: Boolean = false
    private var appUiInForeground: Boolean = false
    private var pendingVisibilityJob: Job? = null
    private var lastPressId: Long? = null
    private var lastPressStartedUptimeMs: Long = 0L
    private var lastActionType: NavButtonType? = null
    private var lastActionUptimeMs: Long = 0L
    private var recentsTrace: RecentsTrace? = null
    private var lastEventPackage: String? = null
    private var lastEventTimestampMs: Long = 0L
    private var serviceConnected = false
    private var overlayUpdates: OverlayUpdateScheduler<WindowSnapshot>? = null
    @Volatile
    private var recentsTraceActive = false
    private var screenStateReceiver: BroadcastReceiver? = null

    private fun returnToAppAfterSetupIfRequested() {
        if (!AccessibilitySetupReturnPolicy.shared.consumeShouldReturnToApp()) return
        val intent = Intent(this, MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
        runCatching { startActivity(intent) }
            .onFailure { Log.w(TAG_SETUP_RETURN, "Could not return to app after setup", it) }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        scope.cancel()
        scope = createServiceScope()
        serviceConnected = true
        settingsRepository = SettingsRepository.create(this)
        overlayController = OverlayController(this, ::performAction)
        foregroundResolver = ForegroundPackageResolver(packageName, IgnoredForegroundPackages)
        overlayUpdates?.cancel()
        overlayUpdates = OverlayUpdateScheduler(
            scope = scope,
            queryDispatcher = IO,
            throttleMs = OverlayUpdateThrottleMs,
            query = ::queryWindowSnapshot,
            apply = ::applyOverlayUpdate
        )
        registerScreenStateReceiver()
        returnToAppAfterSetupIfRequested()
        scope.launch {
            combine(
                settingsRepository.settingsFlow,
                settingsRepository.selectedAppsFlow,
                settingsRepository.appConfigurationsFlow,
                combine(
                    settingsRepository.burnInProtectionEnabledFlow,
                    settingsRepository.hapticFeedbackFlow,
                    ::GlobalOverlayOptions
                ),
                AppForegroundState.isInForeground
            ) { settings, apps, configurations, globalOptions, isInForeground ->
                ServiceInputs(settings, apps, configurations, globalOptions, isInForeground)
            }.collect { inputs ->
                latestSettings = inputs.settings
                selectedApps = inputs.selectedApps
                appConfigurations = inputs.appConfigurations
                burnInProtectionEnabled = inputs.globalOverlayOptions.burnInProtectionEnabled
                appUiInForeground = inputs.appUiInForeground
                overlayController.setBurnInProtectionEnabled(burnInProtectionEnabled)
                overlayController.setHapticFeedback(inputs.globalOverlayOptions.hapticFeedback)
                updateOverlay()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val eventType = event?.eventType ?: return
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            return
        }
        val nextPackage = event.packageName?.toString()
        // Querying the root window is a blocking IPC: only do it for our own package events.
        val rootPackage by lazy(LazyThreadSafetyMode.NONE) { rootInActiveWindow?.packageName?.toString() }
        if (!nextPackage.isNullOrBlank() &&
            nextPackage !in IgnoredForegroundPackages &&
            !shouldIgnoreOwnPackageEvent(nextPackage, rootPackage)
        ) {
            lastEventPackage = nextPackage
            lastEventTimestampMs = SystemClock.uptimeMillis()
            currentForegroundPackage = foregroundResolver.onAccessibilityPackage(
                packageName = nextPackage,
                appUiInForeground = appUiInForeground,
                nowMs = lastEventTimestampMs
            )
            Log.d(
                TAG,
                "foregroundPackage=$currentForegroundPackage eventType=$eventType pressId=$lastPressId sincePressMs=${elapsedSinceLastPress()}"
            )
        } else if (!nextPackage.isNullOrBlank()) {
            Log.d(
                TAG,
                "ignoredForegroundPackage=$nextPackage eventType=$eventType appUiInForeground=$appUiInForeground pressId=$lastPressId sincePressMs=${elapsedSinceLastPress()}"
            )
            if (shouldIgnoreOwnPackageEvent(nextPackage, rootPackage)) {
                return
            }
        }
        logRecentsTraceEvent(
            stage = "a11yEvent",
            detail = "eventType=$eventType nextPackage=$nextPackage currentForeground=$currentForegroundPackage appUiInForeground=$appUiInForeground"
        )
        updateOverlay()
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        disconnectService()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnectService()
        super.onDestroy()
    }

    private fun registerScreenStateReceiver() {
        if (screenStateReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_ON -> overlayController.setScreenInteractive(true)
                    Intent.ACTION_SCREEN_OFF -> overlayController.setScreenInteractive(false)
                }
            }
        }
        registerReceiver(
            receiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
        )
        screenStateReceiver = receiver
    }

    private fun disconnectService() {
        serviceConnected = false
        screenStateReceiver?.let { receiver ->
            runCatching { unregisterReceiver(receiver) }
        }
        screenStateReceiver = null
        pendingVisibilityJob?.cancel()
        pendingVisibilityJob = null
        overlayUpdates?.cancel()
        scope.cancel()
        if (::overlayController.isInitialized) {
            overlayController.hide()
        }
    }

    private fun updateOverlay() {
        if (!serviceConnected) {
            Log.d(TAG, "updateOverlay skipped: service disconnected")
            return
        }
        overlayUpdates?.request()
    }

    /** Runs on a background thread: every call here is a blocking IPC into the system. */
    private fun queryWindowSnapshot(): WindowSnapshot {
        val rootPackage = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
        val appWindows = runCatching {
            val bounds = Rect()
            windows
                .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
                .map { window ->
                    window.getBoundsInScreen(bounds)
                    WindowedModeDetector.AppWindow(
                        left = bounds.left,
                        top = bounds.top,
                        right = bounds.right,
                        bottom = bounds.bottom,
                        isActive = window.isActive
                    )
                }
        }.onFailure { error ->
            Log.d(TAG, "queryWindowSnapshot windowsError=${error::class.java.simpleName}")
        }.getOrDefault(emptyList())
        val recentsTraceWindows = if (recentsTraceActive) describeWindowsForTrace() else null
        return WindowSnapshot(rootPackage, appWindows, recentsTraceWindows)
    }

    private fun applyOverlayUpdate(snapshot: WindowSnapshot) {
        if (!serviceConnected) {
            Log.d(TAG, "applyOverlayUpdate skipped: service disconnected")
            return
        }
        pendingVisibilityJob?.cancel()
        pendingVisibilityJob = null

        val rootPackage = snapshot.rootPackage
        val resolvedForegroundPackage = resolveForegroundPackage(rootPackage)
        val nowMs = SystemClock.uptimeMillis()
        val decision = visibilityStateMachine.evaluate(
            OverlayVisibilityStateMachine.Snapshot(
                accessibilityEnabled = true,
                selectedApps = selectedApps,
                ownPackageName = packageName,
                appUiInForeground = appUiInForeground,
                resolvedForegroundPackage = resolvedForegroundPackage,
                rootPackage = rootPackage,
                eventPackage = lastEventPackage,
                eventTimestampMs = lastEventTimestampMs.takeIf { it > 0L },
                nowMs = nowMs
            )
        )
        val trackedPackage = decision.trackedPackage ?: resolvedForegroundPackage ?: rootPackage
        val baseShouldShow = decision.overlayVisible
        val isWindowed = baseShouldShow && isForegroundAppWindowed(snapshot.appWindows)
        val shouldShow = baseShouldShow && !isWindowed

        Log.d(
            TAG,
            "updateOverlay state=${decision.state} package=$trackedPackage resolved=$resolvedForegroundPackage rootPackage=$rootPackage eventPackage=$lastEventPackage selected=${selectedApps.contains(trackedPackage)} appUiInForeground=$appUiInForeground shouldShow=$shouldShow baseShouldShow=$baseShouldShow isWindowed=$isWindowed reevaluateAfterMs=${decision.reevaluateAfterMs} pressId=$lastPressId sincePressMs=${elapsedSinceLastPress()}"
        )
        logRecentsTraceEvent(
            stage = "updateOverlay",
            detail = "state=${decision.state} rootPackage=$rootPackage foregroundPackage=$trackedPackage shouldShow=$shouldShow selected=${selectedApps.contains(trackedPackage)}"
        )
        snapshot.recentsTraceWindows?.let { logRecentsTraceWindows("updateOverlay", it) }

        if (shouldShow) {
            overlayController.show(
                OverlayConfigurationResolver.resolve(
                    defaultSettings = latestSettings,
                    packageName = trackedPackage,
                    appConfigurations = appConfigurations
                )
            )
        } else {
            overlayController.hide()
        }

        decision.reevaluateAfterMs?.takeIf { it > 0L }?.let { delayMs ->
            Log.d(TAG, "updateOverlay scheduleReevaluate delayMs=$delayMs state=${decision.state}")
            pendingVisibilityJob = scope.launch {
                delay(delayMs)
                pendingVisibilityJob = null
                updateOverlay()
            }
        }
    }

    private fun performAction(type: NavButtonType, pressId: Long) {
        lastPressId = pressId
        lastPressStartedUptimeMs = SystemClock.uptimeMillis()
        lastActionType = type
        lastActionUptimeMs = lastPressStartedUptimeMs
        Log.d(TAG, "performActionStart pressId=$pressId type=$type foregroundPackage=$currentForegroundPackage")
        if (type == NavButtonType.RECENTS) {
            recentsTrace = RecentsTrace(
                pressId = pressId,
                originPackage = currentForegroundPackage,
                startedUptimeMs = lastPressStartedUptimeMs
            )
            recentsTraceActive = true
            logRecentsTraceEvent(
                stage = "performActionStart",
                detail = "originPackage=$currentForegroundPackage"
            )
        }
        val action = when (type) {
            NavButtonType.BACK -> GLOBAL_ACTION_BACK
            NavButtonType.HOME -> GLOBAL_ACTION_HOME
            NavButtonType.RECENTS -> GLOBAL_ACTION_RECENTS
        }
        val success = performGlobalAction(action)
        Log.d(TAG, "performActionResult pressId=$pressId type=$type success=$success durationMs=${elapsedSinceLastPress()}")
        if (type == NavButtonType.RECENTS) {
            logRecentsTraceEvent(
                stage = "performActionResult",
                detail = "success=$success durationMs=${elapsedSinceLastPress()}"
            )
        }
        if (!success) {
            android.widget.Toast.makeText(this, R.string.error_action_failed, android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        if (type == NavButtonType.RECENTS || type == NavButtonType.HOME) {
            scope.launch {
                delay(ActionResyncDelayMs)
                Log.d(
                    TAG,
                    "postActionResync pressId=$pressId type=$type sincePressMs=${elapsedSinceLastPress()}"
                )
                if (type == NavButtonType.RECENTS) {
                    logRecentsTraceEvent(stage = "postActionResync", detail = "")
                }
                updateOverlay()
            }
        }
    }

    private fun resolveForegroundPackage(rootPackage: String?): String? {
        val resolved = foregroundResolver.resolveFromRoot(
            rootPackage = rootPackage,
            appUiInForeground = appUiInForeground,
            nowMs = SystemClock.uptimeMillis()
        )
        if (resolved != currentForegroundPackage) {
            currentForegroundPackage = resolved
            Log.d(TAG, "resolvedForegroundPackage=$resolved rootPackage=$rootPackage")
            logRecentsTraceEvent(
                stage = "resolveForegroundPackage",
                detail = "rootPackage=$rootPackage resolved=$resolved"
            )
        }
        return resolved
    }

    private fun shouldIgnoreOwnPackageEvent(
        eventPackage: String,
        rootPackage: String?
    ): Boolean {
        if (eventPackage != packageName) return false
        if (!appUiInForeground) return true
        return rootPackage != packageName
    }

    private fun elapsedSinceLastPress(): Long? {
        if (lastPressStartedUptimeMs == 0L) return null
        return SystemClock.uptimeMillis() - lastPressStartedUptimeMs
    }

    private fun logRecentsTraceEvent(stage: String, detail: String) {
        val trace = recentsTrace ?: return
        val elapsedMs = SystemClock.uptimeMillis() - trace.startedUptimeMs
        if (elapsedMs > RecentsTraceWindowMs) {
            recentsTrace = null
            recentsTraceActive = false
            return
        }
        Log.d(
            TAG,
            "recentsTrace pressId=${trace.pressId} origin=${trace.originPackage} elapsedMs=$elapsedMs stage=$stage $detail"
        )
    }

    private fun logRecentsTraceWindows(stage: String, windowsSummary: String) {
        val trace = recentsTrace ?: return
        val elapsedMs = SystemClock.uptimeMillis() - trace.startedUptimeMs
        if (elapsedMs > RecentsTraceWindowMs) return
        Log.d(
            TAG,
            "recentsTrace pressId=${trace.pressId} origin=${trace.originPackage} elapsedMs=$elapsedMs stage=$stage windows $windowsSummary"
        )
    }

    /** Diagnostic only, runs on the background query thread while a recents trace is active. */
    private fun describeWindowsForTrace(): String {
        val root = runCatching { rootInActiveWindow }.getOrNull()
        val rootSummary = "root=${root?.packageName}/${root?.className}"
        val windowsSummary = runCatching {
            windows
                .take(4)
                .joinToString(" | ") { window ->
                    describeWindow(window)
                }
        }.getOrElse { error ->
            "windowsError=${error::class.java.simpleName}"
        }
        return "$rootSummary $windowsSummary"
    }

    private fun describeWindow(window: AccessibilityWindowInfo): String {
        val root = window.root
        return buildString {
            append("type=")
            append(window.type)
            append(",focused=")
            append(window.isFocused)
            append(",active=")
            append(window.isActive)
            append(",pkg=")
            append(root?.packageName)
            append(",cls=")
            append(root?.className)
        }
    }

    private fun isForegroundAppWindowed(appWindows: List<WindowedModeDetector.AppWindow>): Boolean {
        val displayMetrics = OverlayViewport.metrics(this)
        val displayWidth = displayMetrics.widthPixels
        val displayHeight = displayMetrics.heightPixels
        val isWindowed = WindowedModeDetector.isWindowed(displayWidth, displayHeight, appWindows)
        Log.d(TAG, "isForegroundAppWindowed=$isWindowed appWindows=$appWindows display=${displayWidth}x${displayHeight}")
        return isWindowed
    }

    private class WindowSnapshot(
        val rootPackage: String?,
        val appWindows: List<WindowedModeDetector.AppWindow>,
        val recentsTraceWindows: String?
    )

    private data class RecentsTrace(
        val pressId: Long,
        val originPackage: String?,
        val startedUptimeMs: Long
    )

    private companion object {
        const val TAG = "NavXsA11yService"
        const val ActionResyncDelayMs = 700L
        const val OverlayUpdateThrottleMs = 32L
        const val RecentsTraceWindowMs = 2_500L
        val IgnoredForegroundPackages = setOf(
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.android.inputmethod.latin"
        )
    }
}

private fun createServiceScope(): CoroutineScope =
    CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
