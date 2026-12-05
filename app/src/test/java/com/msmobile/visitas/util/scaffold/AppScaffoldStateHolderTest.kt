package com.msmobile.visitas.util.scaffold

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class AppScaffoldStateHolderTest {
    // Navigation 3 content keys; the holder treats them as opaque.
    private val detail = "VisitDetail(householderId=1)"
    private val list = "VisitList"
    private val detailChrome = AppScaffoldState.UiState(subtitle = "detail")
    private val listChrome = AppScaffoldState.UiState(subtitle = "list")

    @Test
    fun `stateFor returns the same state for the same entry`() {
        // Arrange
        val holder = AppScaffoldStateHolder()

        // Act
        val first = holder.stateFor(detail)
        val second = holder.stateFor(detail)

        // Assert
        assertSame(first, second)
    }

    @Test
    fun `each entry publishes to its own state`() {
        // Arrange
        val holder = AppScaffoldStateHolder()

        // Act
        holder.stateFor(detail).uiState = detailChrome
        holder.stateFor(list).uiState = listChrome

        // Assert
        assertEquals(detailChrome, holder.stateFor(detail).uiState)
        assertEquals(listChrome, holder.stateFor(list).uiState)
    }

    @Test
    fun `an entry keeps its chrome until it is removed`() {
        // Arrange
        val holder = AppScaffoldStateHolder()
        holder.stateFor(detail).uiState = detailChrome

        // Act
        holder.remove(list)

        // Assert
        assertEquals(detailChrome, holder.stateFor(detail).uiState)
    }

    @Test
    fun `an entry pushed again after it was removed gets a fresh state`() {
        // Arrange
        val holder = AppScaffoldStateHolder()
        val removed = holder.stateFor(detail)
        removed.uiState = detailChrome

        // Act
        holder.remove(detail)
        val reopened = holder.stateFor(detail)

        // Assert
        assertNotSame(removed, reopened)
        assertEquals(AppScaffoldState.UiState(), reopened.uiState)
    }

    @Test
    fun `holders of different back stacks do not share an entry's state`() {
        // Arrange
        val visitsTab = AppScaffoldStateHolder()
        val conversationsTab = AppScaffoldStateHolder()
        visitsTab.stateFor(detail).uiState = detailChrome

        // Act
        conversationsTab.remove(detail)

        // Assert
        assertNotSame(visitsTab.stateFor(detail), conversationsTab.stateFor(detail))
        assertEquals(detailChrome, visitsTab.stateFor(detail).uiState)
    }
}
