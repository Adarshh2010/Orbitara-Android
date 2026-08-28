package com.orbitara.astrology.ui.main

import com.orbitara.astrology.data.DeepLinkTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MainDestinationTest {
    @Test
    fun `persistent navigation has exactly the approved five destinations`() {
        assertEquals(
            listOf("Home", "Ask", "Journal", "Explore", "Profile"),
            MainDestination.entries.map { it.name },
        )
    }

    @Test
    fun `deep links map through the destination model`() {
        MainDestination.entries.forEach { destination ->
            assertEquals(destination, MainDestination.fromDeepLink(destination.deepLinkTab))
        }
        assertNull(MainDestination.fromDeepLink(DeepLinkTab.Tarot))
    }

    @Test
    fun `back retraces unique destination history`() {
        val state = MainNavigationState()
            .navigate(MainDestination.Explore)
            .navigate(MainDestination.Ask)
            .navigate(MainDestination.Explore)

        assertEquals(MainDestination.Explore, state.selected)
        assertEquals(listOf(MainDestination.Home, MainDestination.Ask), state.history)
        assertEquals(MainDestination.Ask, state.back()?.selected)
        assertEquals(MainDestination.Home, state.back()?.back()?.selected)
    }

    @Test
    fun `invalid restored destinations safely fall back to home`() {
        val restored = MainNavigationState.restore(
            selectedName = "RemovedLegacyTab",
            historyNames = listOf("Explore", "AlsoRemoved", "Explore"),
        )

        assertEquals(MainDestination.Home, restored.selected)
        assertEquals(listOf(MainDestination.Explore), restored.history)
    }
}
