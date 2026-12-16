package com.tivipro.data.trakt

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.tivipro.data.repository.DataRepositoryImpl
import com.tivipro.model.Episode
import com.tivipro.model.VodMovie
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TraktSyncTest {

    private lateinit var moshi: Moshi

    @Before
    fun setUp() {
        moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    @Test
    fun testMovieResponseParsing() {
        val json = """
            [
              {
                "plays": 2,
                "last_watched_at": "2024-03-31T20:00:00.000Z",
                "movie": {
                  "title": "Dune",
                  "year": 2021,
                  "ids": {
                    "trakt": 12345,
                    "slug": "dune-2021",
                    "imdb": "tt1160419",
                    "tmdb": 438631
                  }
                }
              }
            ]
        """.trimIndent()

        val type = Types.newParameterizedType(List::class.java, TraktWatchedMovie::class.java)
        val adapter = moshi.adapter<List<TraktWatchedMovie>>(type)
        val result = adapter.fromJson(json)

        assertNotNull(result)
        assertEquals(1, result!!.size)
        val item = result[0]
        assertEquals(2, item.plays)
        assertEquals("Dune", item.movie?.title)
        assertEquals(2021, item.movie?.year)
        assertEquals(438631L, item.movie?.ids?.tmdb)
    }

    @Test
    fun testShowWithSeasonsResponseParsing() {
        val json = """
            [
              {
                "plays": 5,
                "last_watched_at": "2024-03-31T20:00:00.000Z",
                "show": {
                  "title": "Sticks",
                  "year": 2025,
                  "ids": {
                    "trakt": 99999,
                    "tmdb": 250123
                  }
                },
                "seasons": [
                  {
                    "number": 1,
                    "episodes": [
                      {
                        "number": 1,
                        "plays": 1
                      },
                      {
                        "number": 2,
                        "plays": 1
                      }
                    ]
                  }
                ]
              }
            ]
        """.trimIndent()

        val type = Types.newParameterizedType(List::class.java, TraktWatchedShow::class.java)
        val adapter = moshi.adapter<List<TraktWatchedShow>>(type)
        val result = adapter.fromJson(json)

        assertNotNull(result)
        assertEquals(1, result!!.size)
        val showItem = result[0]
        assertEquals("Sticks", showItem.show?.title)
        assertEquals(250123L, showItem.show?.ids?.tmdb)
        assertNotNull(showItem.seasons)
        val seasons = showItem.seasons ?: emptyList()
        assertEquals(1, seasons.size)
        val season1 = seasons[0]
        assertEquals(1, season1.number)
        val episodes = season1.episodes ?: emptyList()
        assertEquals(2, episodes.size)
        assertEquals(1, episodes[0].number)
        assertEquals(2, episodes[1].number)
    }

    @Test
    fun testPagination() = runBlocking {
        val page1List = (1..100).map { i ->
            TraktWatchedMovie(plays = 1, movie = TraktMovie(title = "Movie $i", year = 2020, ids = TraktIds(tmdb = i.toLong())))
        }
        val page2List = (101..125).map { i ->
            TraktWatchedMovie(plays = 1, movie = TraktMovie(title = "Movie $i", year = 2020, ids = TraktIds(tmdb = i.toLong())))
        }

        val fakeRepo = object : TraktRepository() {
            override suspend fun getWatchedMovies(page: Int, limit: Int): TraktResult<List<TraktWatchedMovie>> {
                return when (page) {
                    1 -> TraktResult.Success(page1List)
                    2 -> TraktResult.Success(page2List)
                    else -> TraktResult.Success(emptyList())
                }
            }
        }

        val allMovies = TraktScrobbleHelper.fetchAllWatchedMovies(fakeRepo)
        assertEquals(125, allMovies.size)
        assertEquals("Movie 1", allMovies[0].movie?.title)
        assertEquals("Movie 125", allMovies[124].movie?.title)
    }

    @Test
    fun testIdAndTitleMatchingAndUnmatching() {
        val repository = DataRepositoryImpl()

        val movieWithTmdb = VodMovie(
            id = "local_m1",
            name = "Dune",
            streamUrl = "http://example.com/movie.mp4",
            categoryId = "cat_1",
            tmdbId = 438631L
        )

        val movieWithoutTmdb = VodMovie(
            id = "local_m2",
            name = "ES | Inception (2010) 1080p",
            streamUrl = "http://example.com/movie2.mp4",
            categoryId = "cat_1",
            tmdbId = null
        )

        val episode = Episode(
            id = "local_ep_102",
            title = "Episode 2",
            streamUrl = "http://example.com/ep2.mp4",
            seasonNum = 1,
            episodeNum = 2
        )
        val seriesTmdbId = 250123L
        val seriesTitle = "Sticks"

        assertFalse(repository.isMovieWatched(movieWithTmdb))
        assertFalse(repository.isMovieWatched(movieWithoutTmdb))
        assertFalse(repository.isEpisodeWatched(seriesTmdbId, seriesTitle, episode))

        // 1. Sync from Trakt (Items marked watched on Trakt)
        val traktSet = setOf(
            "movie:438631",
            "movie_title:inception",
            "episode:250123:1:2",
            "episode_title:sticks:1:2"
        )
        repository.updateTraktWatchedSet(traktSet)

        assertTrue("Movie with TMDB ID should appear as watched after Trakt sync", repository.isMovieWatched(movieWithTmdb))
        assertTrue("Movie matched by title should appear as watched after Trakt sync", repository.isMovieWatched(movieWithoutTmdb))
        assertTrue("Episode should appear as watched after Trakt sync", repository.isEpisodeWatched(seriesTmdbId, seriesTitle, episode))

        // 2. Full substitution sync from Trakt (Items unmarked/removed on Trakt)
        val emptyTraktSet = emptySet<String>()
        repository.updateTraktWatchedSet(emptyTraktSet)

        assertFalse("Movie should no longer appear as watched after unmarking on Trakt", repository.isMovieWatched(movieWithTmdb))
        assertFalse("Movie without TMDB ID should no longer appear as watched after unmarking on Trakt", repository.isMovieWatched(movieWithoutTmdb))
        assertFalse("Episode should no longer appear as watched after unmarking on Trakt", repository.isEpisodeWatched(seriesTmdbId, seriesTitle, episode))
    }
}
