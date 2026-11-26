package com.example

import com.example.model.MediaUrlParser
import com.example.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaUrlParserTest {

    @Test
    fun extractYouTubeId_handlesStandardShortAndBareIds() {
        assertEquals("aqz-KE-bpKQ", MediaUrlParser.extractYouTubeId("https://www.youtube.com/watch?v=aqz-KE-bpKQ"))
        assertEquals("jfKfPfyJRdk", MediaUrlParser.extractYouTubeId("https://youtu.be/jfKfPfyJRdk"))
        assertEquals("dQw4w9WgXcQ", MediaUrlParser.extractYouTubeId("https://youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("aqz-KE-bpKQ", MediaUrlParser.extractYouTubeId("aqz-KE-bpKQ"))
        assertNull(MediaUrlParser.extractYouTubeId("https://example.com/article"))
    }

    @Test
    fun inferSourceType_detectsYoutubeVideoAndWeb() {
        assertEquals(SourceType.YOUTUBE, MediaUrlParser.inferSourceType("https://youtu.be/aqz-KE-bpKQ"))
        assertEquals(SourceType.VIDEO, MediaUrlParser.inferSourceType("https://cdn.example.com/movie.mp4"))
        assertEquals(SourceType.WEB, MediaUrlParser.inferSourceType("https://en.wikipedia.org"))
    }

    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("00:00", MediaUrlParser.formatDuration(0L))
        assertEquals("01:05", MediaUrlParser.formatDuration(65_000L))
        assertEquals("1:01:05", MediaUrlParser.formatDuration(3_665_000L))
    }

    @Test
    fun extractInviteCode_handlesCodesAndInviteLinks() {
        assertEquals("STG49K", MediaUrlParser.extractInviteCode("stg49k"))
        assertEquals("STG49K", MediaUrlParser.extractInviteCode("https://watchtogether.app/join/stg49k"))
        assertEquals("AB12CD", MediaUrlParser.extractInviteCode("watchtogether://join/ab12cd"))
        assertEquals("ROOM99", MediaUrlParser.extractInviteCode("https://watchtogether.app/?room=room99"))
        assertNull(MediaUrlParser.extractInviteCode("ab"))
        assertNull(MediaUrlParser.extractInviteCode("   "))
    }

    @Test
    fun normalizeWebUrl_handlesDomainsAndSearchQueries() {
        assertEquals("https://tubitv.com", MediaUrlParser.normalizeWebUrl("tubitv.com"))
        assertEquals("http://example.com/movie", MediaUrlParser.normalizeWebUrl("http://example.com/movie"))
        assertEquals(
            "https://www.google.com/search?q=free+movies+online",
            MediaUrlParser.normalizeWebUrl("free movies online")
        )
    }
}
