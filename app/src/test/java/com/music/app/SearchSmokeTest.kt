package com.music.app

import com.music.innertube.YouTube
import com.music.innertube.models.YouTubeLocale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class SearchSmokeTest {
    @Test
    fun searchWorks() = runBlocking {
        YouTube.locale = YouTubeLocale(
            gl = Locale.getDefault().country.takeIf { it.isNotBlank() } ?: "US",
            hl = Locale.getDefault().language.takeIf { it.isNotBlank() } ?: "en",
        )
        val visitor = YouTube.refreshVisitorData()
        println("visitor success=${visitor.isSuccess} ${visitor.exceptionOrNull()?.message}")
        val result = YouTube.searchSummary("believer imagine dragons")
        println("search success=${result.isSuccess} failure=${result.exceptionOrNull()}")
        result.getOrNull()?.summaries?.forEach {
            println("${it.title}: ${it.items.size}")
        }
        assertTrue("search failed: ${result.exceptionOrNull()}", result.isSuccess)
    }
}
