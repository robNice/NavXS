package de.robnice.navxs.accessibility

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OverlayUpdateSchedulerTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(mainDispatcher)
    private val queryDispatcher = StandardTestDispatcher(testScope.testScheduler, name = "query")

    private var queryCount = 0
    private var onQuery: () -> Unit = {}
    private val applied = mutableListOf<Int>()

    private val scheduler = OverlayUpdateScheduler(
        scope = testScope,
        queryDispatcher = queryDispatcher,
        throttleMs = 40L,
        query = {
            queryCount++
            onQuery()
            queryCount
        },
        apply = { applied += it }
    )

    private fun inTestScope(block: TestScope.() -> Unit) {
        testScope.block()
    }

    @Test
    fun burstOfRequestsIsCoalescedIntoSingleEvaluation() = inTestScope {
        repeat(10) { scheduler.request() }

        advanceUntilIdle()

        assertThat(queryCount).isEqualTo(1)
        assertThat(applied).containsExactly(1)
    }

    @Test
    fun evaluationWaitsForThrottleDelay() = inTestScope {
        scheduler.request()

        advanceTimeBy(39L)
        runCurrent()
        assertThat(queryCount).isEqualTo(0)

        advanceTimeBy(1L)
        runCurrent()
        assertThat(applied).containsExactly(1)
    }

    @Test
    fun requestWhileWaitingDoesNotTriggerSecondEvaluation() = inTestScope {
        scheduler.request()
        advanceTimeBy(20L)
        scheduler.request()

        advanceUntilIdle()

        assertThat(queryCount).isEqualTo(1)
    }

    @Test
    fun requestDuringQueryTriggersFollowUpEvaluationWithFreshState() = inTestScope {
        onQuery = {
            if (queryCount == 1) scheduler.request()
        }
        scheduler.request()

        advanceUntilIdle()

        assertThat(queryCount).isEqualTo(2)
        assertThat(applied).containsExactly(1, 2).inOrder()
    }

    @Test
    fun continuousRequestsDoNotStarveEvaluation() = inTestScope {
        repeat(20) {
            scheduler.request()
            advanceTimeBy(10L)
            runCurrent()
        }

        assertThat(applied).isNotEmpty()
    }

    @Test
    fun cancelDropsPendingEvaluation() = inTestScope {
        scheduler.request()
        advanceTimeBy(20L)

        scheduler.cancel()
        advanceUntilIdle()

        assertThat(queryCount).isEqualTo(0)
        assertThat(applied).isEmpty()
    }

    @Test
    fun requestAfterCancelSchedulesNewEvaluation() = inTestScope {
        scheduler.request()
        scheduler.cancel()

        scheduler.request()
        advanceUntilIdle()

        assertThat(applied).containsExactly(1)
    }
}
