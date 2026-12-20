package com.tivipro

import com.tivipro.data.network.SearchNormalization
import com.tivipro.data.network.TmdbHelper.TmdbActorCredit
import com.tivipro.data.network.TmdbHelper.TmdbActorSearchResult
import com.tivipro.data.repository.DataRepositoryImpl
import com.tivipro.model.CastMember
import com.tivipro.model.VodMovie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ActorSearchTest {

    private lateinit var repository: DataRepositoryImpl

    @Before
    fun setUp() {
        repository = DataRepositoryImpl.createForTest()
    }

    @Test
    fun testNormalizationAccentsAndWordOrder() {
        val target = "Penélope Cruz"
        val normTarget = SearchNormalization.normalizeText(target)
        assertEquals("penelope cruz", normTarget)

        val query1 = "penelope cruz"
        val normQuery1 = SearchNormalization.normalizeText(query1)
        assertTrue(SearchNormalization.matchesWordAgnostic(normTarget, normQuery1))

        val query2 = "cruz penelope"
        val normQuery2 = SearchNormalization.normalizeText(query2)
        assertTrue(SearchNormalization.matchesWordAgnostic(normTarget, normQuery2))

        val query3 = "penelope"
        val normQuery3 = SearchNormalization.normalizeText(query3)
        assertTrue(SearchNormalization.matchesWordAgnostic(normTarget, normQuery3))

        val query4 = "brad pitt"
        val normQuery4 = SearchNormalization.normalizeText(query4)
        assertFalse(SearchNormalization.matchesWordAgnostic(normTarget, normQuery4))
    }

    @Test
    fun testLocalCastMatch() {
        val movies = listOf(
            VodMovie(id = "mov_1", name = "Volver", cast = listOf(CastMember(name = "Penélope Cruz", role = "Raimunda"))),
            VodMovie(id = "mov_2", name = "Inception", cast = listOf(CastMember(name = "Leonardo DiCaprio", role = "Cobb")))
        )

        val results = SearchNormalization.filterAndMatchMovies(
            allMovies = movies,
            query = "penelope cruz",
            actorResults = emptyList(),
            persistentIndex = emptyMap()
        )

        assertEquals(1, results.size)
        assertEquals("mov_1", results[0].movie.id)
        assertFalse("Should match by cast, not title", results[0].isTitleMatch)
        assertEquals("Penélope Cruz", results[0].matchedActorName)
    }

    @Test
    fun testPairingByTmdbId() {
        val movies = listOf(
            VodMovie(id = "mov_100", name = "Pelicula A", tmdbId = 27205L),
            VodMovie(id = "mov_101", name = "Pelicula B", tmdbId = 99999L)
        )

        val actorResults = listOf(
            TmdbActorSearchResult(
                actorName = "Leonardo DiCaprio",
                movieCredits = listOf(
                    TmdbActorCredit(tmdbId = 27205L, title = "Inception", releaseYear = "2010", isMovie = true)
                )
            )
        )

        val results = SearchNormalization.filterAndMatchMovies(
            allMovies = movies,
            query = "Leonardo DiCaprio",
            actorResults = actorResults,
            persistentIndex = emptyMap(),
            repository = repository
        )

        assertEquals(1, results.size)
        assertEquals("mov_100", results[0].movie.id)
        assertEquals("Leonardo DiCaprio", results[0].matchedActorName)

        // Verify persisted into persistent cast index
        val castIndex = repository.getPersistentCastIndex()
        assertTrue(castIndex.containsKey("mov_100"))
        assertTrue(castIndex["mov_100"]?.contains("leonardo dicaprio") == true)
    }

    @Test
    fun testPairingByTitleAndYearWhenTmdbIdIsMissing() {
        val movies = listOf(
            VodMovie(id = "mov_200", name = "Naufrago (2000) 1080p Castellano", tmdbId = null, releaseDate = "2000-12-22"),
            VodMovie(id = "mov_201", name = "Avatar (2009)", tmdbId = null, releaseDate = "2009-12-18")
        )

        val actorResults = listOf(
            TmdbActorSearchResult(
                actorName = "Tom Hanks",
                movieCredits = listOf(
                    TmdbActorCredit(tmdbId = 8358L, title = "Náufrago", releaseYear = "2000", isMovie = true)
                )
            )
        )

        val results = SearchNormalization.filterAndMatchMovies(
            allMovies = movies,
            query = "Tom Hanks",
            actorResults = actorResults,
            persistentIndex = emptyMap(),
            repository = repository
        )

        assertEquals(1, results.size)
        assertEquals("mov_200", results[0].movie.id)
        assertEquals("Tom Hanks", results[0].matchedActorName)
    }

    @Test
    fun testTitleMatchesAppearBeforeActorMatches() {
        val movies = listOf(
            VodMovie(id = "mov_actor", name = "Madres Paralelas", cast = listOf(CastMember(name = "Penélope Cruz"))),
            VodMovie(id = "mov_title", name = "Penélope", cast = emptyList())
        )

        val results = SearchNormalization.filterAndMatchMovies(
            allMovies = movies,
            query = "Penelope",
            actorResults = emptyList(),
            persistentIndex = emptyMap()
        )

        assertEquals(2, results.size)
        // First must be Title Match ("Penélope")
        assertEquals("mov_title", results[0].movie.id)
        assertTrue(results[0].isTitleMatch)
        assertNull(results[0].matchedActorName)

        // Second must be Actor Match ("Madres Paralelas")
        assertEquals("mov_actor", results[1].movie.id)
        assertFalse(results[1].isTitleMatch)
        assertEquals("Penélope Cruz", results[1].matchedActorName)
    }

    @Test
    fun testNetworkFailureDoesNotBreakTitleAndLocalCastSearch() {
        val movies = listOf(
            VodMovie(id = "mov_1", name = "Misión Imposible", cast = emptyList()),
            VodMovie(id = "mov_2", name = "Top Gun", cast = listOf(CastMember(name = "Tom Cruise")))
        )

        // Simulating empty/failed TMDB response (e.g. network failure)
        val actorResults = emptyList<TmdbActorSearchResult>()

        val resultsTitle = SearchNormalization.filterAndMatchMovies(
            allMovies = movies,
            query = "Misión",
            actorResults = actorResults,
            persistentIndex = emptyMap()
        )
        assertEquals(1, resultsTitle.size)
        assertEquals("mov_1", resultsTitle[0].movie.id)

        val resultsCast = SearchNormalization.filterAndMatchMovies(
            allMovies = movies,
            query = "Tom Cruise",
            actorResults = actorResults,
            persistentIndex = emptyMap()
        )
        assertEquals(1, resultsCast.size)
        assertEquals("mov_2", resultsCast[0].movie.id)
    }
}
