package com.ammar.player

import com.ammar.network.error.AppError
import com.ammar.player.data.PlaybackApi
import com.ammar.player.data.PlaybackRepositoryImpl
import com.ammar.player.data.PlaybackSessionDto
import com.ammar.player.data.StreamSourceDto
import com.ammar.player.domain.model.PlaybackSession
import com.ammar.player.domain.model.StreamProtocol
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit

private const val PRIMARY = "https://example.test/a.m3u8"
private const val FALLBACK = "https://example.test/b.m3u8"
private val json = Json { ignoreUnknownKeys = true }

class PlaybackRepositoryImplTest {

    private fun load(dto: PlaybackSessionDto): Result<PlaybackSession> {
        val api = object : PlaybackApi {
            override suspend fun getPlayback(mediaId: String, network: String?, lang: String?) = dto
        }
        return runBlocking { PlaybackRepositoryImpl(api).getPlayback("550", null, null) }
    }

    private fun stream(
        manifest: String? = PRIMARY,
        fallback: String? = null,
        protocol: String? = null
    ) = load(PlaybackSessionDto(stream = StreamSourceDto(manifest, fallback, protocol))).getOrThrow().stream

    @Test
    fun `a manifest that is missing, blank or not https cannot be played`() {
        val answers = listOf(PlaybackSessionDto()) +
            listOf(null, "", "  ", "http://example.test/a.m3u8", "/a.m3u8", "https:a.m3u8", "https://", "file:///a.m3u8")
                .map { PlaybackSessionDto(stream = StreamSourceDto(manifestUrl = it, fallbackManifestUrl = FALLBACK)) }

        for (answer in answers) {
            assertTrue("$answer", load(answer).exceptionOrNull() is AppError.Parse)
        }
    }

    @Test
    fun `only a different https address is kept as the fallback`() {
        assertEquals(FALLBACK, stream(fallback = FALLBACK).fallbackManifestUrl)
        for (unusable in listOf(null, "", "http://example.test/b.m3u8", PRIMARY, " $PRIMARY ")) {
            val stream = stream(fallback = unusable)
            assertNull(unusable, stream.fallbackManifestUrl)
            assertNull(unusable, stream.fallbackProtocol)
        }
    }

    @Test
    fun `a named protocol wins in any case`() {
        assertEquals(StreamProtocol.DASH, stream(protocol = "dash").protocol)
        assertEquals(StreamProtocol.HLS, stream("https://example.test/a.mpd", protocol = "Hls").protocol)
    }

    @Test
    fun `a missing or unknown protocol is read from the path`() {
        for (protocol in listOf(null, "", "SMOOTH")) {
            assertEquals(StreamProtocol.DASH, stream("https://example.test/a.MPD?t=1", protocol = protocol).protocol)
            assertEquals(StreamProtocol.HLS, stream("https://example.test/a?name=b.mpd", protocol = protocol).protocol)
        }
    }

    @Test
    fun `a DASH primary keeps an HLS fallback`() {
        val stream = stream("https://example.test/a.mpd", fallback = FALLBACK, protocol = "DASH")

        assertEquals(StreamProtocol.DASH, stream.protocol)
        assertEquals(StreamProtocol.HLS, stream.fallbackProtocol)
    }

    @Test
    fun `the fallback protocol comes from its own path`() {
        val stream = stream(fallback = "https://example.test/b.mpd", protocol = "HLS")

        assertEquals(StreamProtocol.DASH, stream.fallbackProtocol)
    }

    @Test
    fun `a missing or blank title gets the default`() {
        for (title in listOf(null, "", "   ")) {
            val answer = PlaybackSessionDto(title = title, stream = StreamSourceDto(PRIMARY))
            assertEquals("CineStream Feature", load(answer).getOrThrow().title)
        }
    }

    @Test
    fun `an answer with only a manifest gets safe values`() {
        val session = load(
            PlaybackSessionDto(posterUrl = "http://example.test/p.jpg", stream = StreamSourceDto(PRIMARY))
        ).getOrThrow()

        assertEquals("550", session.mediaId)
        assertNull(session.posterUrl)
        assertFalse(session.stream.isLive)
        assertFalse(session.policy.allowDownload)
        assertFalse(session.telemetry.enabled)
    }

    private fun serve(response: MockResponse): Result<PlaybackSession> = MockWebServer().use { server ->
        server.enqueue(response)
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(PlaybackApi::class.java)
        val result = runBlocking { PlaybackRepositoryImpl(api).getPlayback("550", "wifi", "id") }
        assertEquals("/api/v1/playback/550?network=wifi&lang=id", server.takeRequest().path)
        result
    }

    @Test
    fun `a backend error keeps its code`() {
        val error = serve(
            MockResponse().setResponseCode(503).setBody("""{"error":{"code":"MAINTENANCE","retryable":true}}""")
        ).exceptionOrNull() as AppError.Http

        assertEquals(503, error.status)
        assertEquals("MAINTENANCE", error.serverCode)
    }

    @Test
    fun `an unreadable answer is a parse error`() {
        val answers = listOf(
            MockResponse().setBody(""),
            MockResponse().setBody("<html>"),
            MockResponse().setBody("""{"stream":"nowhere"}"""),
            MockResponse().setResponseCode(204)
        )
        for (answer in answers) {
            assertTrue(serve(answer).exceptionOrNull() is AppError.Parse)
        }
    }
}
