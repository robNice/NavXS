package de.robnice.navxs.accessibility

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Coalesces overlay update requests and runs the blocking window query off the caller's thread.
 *
 * Querying `rootInActiveWindow` / `windows` is a synchronous IPC that can block for seconds when
 * the foreground app is busy. Doing that on the main thread for every accessibility event caused
 * "Input dispatching timed out" ANRs. Requests are throttled: at most one evaluation per
 * [throttleMs], always querying state that is newer than the last request. [scope] must be
 * single-threaded (main); [apply] runs there.
 */
internal class OverlayUpdateScheduler<T>(
    private val scope: CoroutineScope,
    private val queryDispatcher: CoroutineDispatcher,
    private val throttleMs: Long,
    private val query: () -> T,
    private val apply: (T) -> Unit
) {
    private var job: Job? = null
    private var querying = false
    private var rerunRequested = false

    fun request() {
        if (job?.isActive == true) {
            if (querying) rerunRequested = true
            return
        }
        job = scope.launch {
            do {
                rerunRequested = false
                delay(throttleMs)
                querying = true
                val result = try {
                    withContext(queryDispatcher) { query() }
                } finally {
                    querying = false
                }
                apply(result)
            } while (rerunRequested)
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        querying = false
        rerunRequested = false
    }
}
