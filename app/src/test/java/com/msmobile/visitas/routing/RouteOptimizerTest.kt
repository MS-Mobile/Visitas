package com.msmobile.visitas.routing

import com.msmobile.visitas.util.DispatcherProvider
import com.msmobile.visitas.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RouteOptimizerTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `optimizeVisitRoute returns empty list when there are no visits`() = runTest {
        val optimizer = createOptimizer()

        val result = optimizer.optimizeVisitRoute(START, emptyList())

        assertTrue(result.isEmpty())
    }

    @Test
    fun `optimizeVisitRoute always walks to the nearest unvisited stop next`() = runTest {
        val optimizer = createOptimizer()
        // Index 0 is farthest from the start, index 2 is closest, index 1 sits between them
        val far = -28.6800 to -49.3700
        val middle = -28.6900 to -49.3700
        val near = -28.7000 to -49.3700

        val result = optimizer.optimizeVisitRoute(START, listOf(far, middle, near))

        assertEquals(listOf(2, 1, 0), result.map { it.originalIndex })
        assertEquals(listOf(0, 1, 2), result.map { it.optimizedOrder })
        assertEquals(near, result.first().latitude to result.first().longitude)
    }

    private fun createOptimizer(): RouteOptimizer {
        return RouteOptimizer(DispatcherProvider(UnconfinedTestDispatcher(), UnconfinedTestDispatcher()))
    }

    private companion object {
        val START = -28.7100 to -49.3700
    }
}
