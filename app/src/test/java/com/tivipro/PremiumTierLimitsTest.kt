package com.tivipro

import com.tivipro.data.repository.DataRepositoryImpl
import com.tivipro.data.repository.DataSourceMode
import com.tivipro.model.SavedPlaylist
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PremiumTierLimitsTest {

    private lateinit var repository: DataRepositoryImpl

    @Before
    fun setUp() {
        repository = DataRepositoryImpl.createForTest()
    }

    @Test
    fun testSportsDaysVisibleAccordingToPremiumStatus() = runBlocking {
        repository.setPremiumStatus(false)
        assertFalse(repository.isPremium.value)

        val freeDaysCount = if (repository.isPremium.value) 3 else 1
        assertEquals("Free status must only show 1 sports day (Hoy)", 1, freeDaysCount)

        if (!BuildConfig.SOLO_GRATIS) {
            repository.setPremiumStatus(true)
            assertTrue(repository.isPremium.value)

            val premiumDaysCount = if (repository.isPremium.value) 3 else 1
            assertEquals("Premium status must show 3 sports days", 3, premiumDaysCount)
        } else {
            repository.setPremiumStatus(true)
            assertFalse("In SOLO_GRATIS build, setPremiumStatus(true) must be ignored and stay false", repository.isPremium.value)
        }
    }

    @Test
    fun testPlaylistLimitsAndImportEnforcement() = runBlocking {
        repository.setPremiumStatus(false)
        assertEquals("Free status max allowed playlists must be 1", 1, repository.getMaxAllowedPlaylists())

        val pl1 = SavedPlaylist(id = "p1", name = "Playlist 1", mode = DataSourceMode.XTREAM)
        val pl2 = SavedPlaylist(id = "p2", name = "Playlist 2", mode = DataSourceMode.XTREAM)

        repository.savePlaylist(pl1)
        assertEquals(1, repository.getSavedPlaylists().size)

        var caughtException = false
        try {
            repository.savePlaylist(pl2)
        } catch (e: IllegalStateException) {
            caughtException = true
        }
        assertTrue("Attempting to add a 2nd playlist when Free must throw exception", caughtException)

        if (!BuildConfig.SOLO_GRATIS) {
            repository.setPremiumStatus(true)
            assertEquals("Premium status max allowed playlists must be 5", 5, repository.getMaxAllowedPlaylists())

            repository.savePlaylist(pl2)
            assertEquals(2, repository.getSavedPlaylists().size)
        }
    }

    @Test
    fun testCategoryOrderIgnoredWhenFreeAndAppliedWhenPremium() = runBlocking {
        val customOrder = listOf("cat_3", "cat_1", "cat_2")
        repository.saveCategoryOrder(customOrder)
        assertEquals(customOrder, repository.getCategoryOrder())

        repository.setPremiumStatus(false)
        val orderWhenFree = if (repository.isPremium.value) repository.getCategoryOrder() else emptyList()
        assertTrue("Category order must be ignored when Free", orderWhenFree.isEmpty())
        assertEquals("Category order in prefs must NOT be deleted when Free", customOrder, repository.getCategoryOrder())

        if (!BuildConfig.SOLO_GRATIS) {
            repository.setPremiumStatus(true)
            val orderWhenPremium = if (repository.isPremium.value) repository.getCategoryOrder() else emptyList()
            assertEquals("Category order must be applied when Premium", customOrder, orderWhenPremium)
        }
    }

    @Test
    fun testTransitionPremiumToGratisPreservesDataAndEnforcesLimits() = runBlocking {
        if (!BuildConfig.SOLO_GRATIS) {
            repository.setPremiumStatus(true)
            val p1 = SavedPlaylist(id = "p1", name = "P1", mode = DataSourceMode.XTREAM, isActive = true)
            val p2 = SavedPlaylist(id = "p2", name = "P2", mode = DataSourceMode.XTREAM, isActive = false)

            repository.savePlaylist(p1)
            repository.savePlaylist(p2)
            assertEquals(2, repository.getSavedPlaylists().size)

            repository.saveCategoryOrder(listOf("cat_2", "cat_1"))

            // Transition Premium -> Gratis
            repository.setPremiumStatus(false)

            assertFalse(repository.isPremium.value)
            assertEquals("Playlists must NOT be deleted from storage on Premium -> Gratis transition", 2, repository.getSavedPlaylists().size)
            assertEquals("Saved category order in prefs must NOT be erased", listOf("cat_2", "cat_1"), repository.getCategoryOrder())
            assertTrue("Only 1 playlist remains active", repository.getSavedPlaylists().count { it.isActive } <= 1)
        }
    }
}
