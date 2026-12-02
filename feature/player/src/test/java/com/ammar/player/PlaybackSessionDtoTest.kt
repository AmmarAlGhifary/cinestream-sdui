package com.ammar.player

import com.ammar.network.error.AppError
import com.ammar.player.data.PlaybackMarkersDto
import com.ammar.player.data.PlaybackPolicyDto
import com.ammar.player.data.PlaybackSessionDto
import com.ammar.player.data.PlaybackTelemetryDto
import com.ammar.player.data.StreamSourceDto
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.mockwebserver.MockResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sample of playback contract v1, with placeholder addresses. */
private val SAMPLE = """
{
  "schemaVersion": 1,
  "mediaId": "tmdb_550",
  "title": "Fight Club",
  "posterUrl": "https://example.test/poster.jpg",
  "stream": {
    "manifestUrl": "https://example.test/a.m3u8",
    "fallbackManifestUrl": "https://example.test/b.m3u8",
    "protocol": "HLS",
    "isLive": false
  },
  "playbackPolicy": {
    "minBufferMs": 15000, "maxBufferMs": 50000, "bufferForPlaybackMs": 1500,
    "bufferForPlaybackAfterRebufferMs": 5000, "maxBitrateCellularBps": 2500000,
    "maxBitrateWifiBps": null, "preferredAudioLang": "en", "preferredSubtitleLang": null,
    "allowDownload": false
  },
  "markers": { "skipIntroStartMs": 5000, "skipIntroEndMs": 25000, "creditsStartMs": 45000 },
  "telemetry": { "enabled": false, "endpoint": "/api/v1/telemetry/qoe" }
}
""".trimIndent()

private val DECODED_SAMPLE = PlaybackSessionDto(
    schemaVersion = 1,
    mediaId = "tmdb_550",
    title = "Fight Club",
    posterUrl = "https://example.test/poster.jpg",
    stream = StreamSourceDto(
        manifestUrl = "https://example.test/a.m3u8",
        fallbackManifestUrl = "https://example.test/b.m3u8",
        protocol = "HLS",
        isLive = false
    ),
    playbackPolicy = PlaybackPolicyDto(
        minBufferMs = 15_000,
        maxBufferMs = 50_000,
        bufferForPlaybackMs = 1_500,
        bufferForPlaybackAfterRebufferMs = 5_000,
        maxBitrateCellularBps = 2_500_000,
        maxBitrateWifiBps = null,
        preferredAudioLang = "en",
        preferredSubtitleLang = null,
        allowDownload = false
    ),
    markers = PlaybackMarkersDto(skipIntroStartMs = 5_000, skipIntroEndMs = 25_000, creditsStartMs = 45_000),
    telemetry = PlaybackTelemetryDto(enabled = false, endpoint = "/api/v1/telemetry/qoe")
)

class PlaybackSessionDtoTest {

    private fun decode(json: String): PlaybackSessionDto =
        appJson.decodeFromString(PlaybackSessionDto.serializer(), json)

    private val sample = appJson.parseToJsonElement(SAMPLE).jsonObject

    /** The sample with the value at [path] replaced, or removed when [value] is null. */
    private fun JsonObject.with(path: List<String>, value: JsonElement?): JsonObject {
        val key = path.first()
        val replacement = if (path.size == 1) value else getValue(key).jsonObject.with(path.drop(1), value)
        return JsonObject(if (replacement == null) this - key else this + (key to replacement))
    }

    private fun sampleWith(path: String, value: String?): String =
        sample.with(path.split('.'), value?.let(appJson::parseToJsonElement)).toString()

    @Test
    fun `the contract sample decodes in full`() {
        assertEquals(DECODED_SAMPLE, decode(SAMPLE))
    }

    @Test
    fun `fields added later are ignored at every level`() {
        var extended = SAMPLE
        for (parent in listOf("", "stream.", "playbackPolicy.", "markers.", "telemetry.")) {
            val current = appJson.parseToJsonElement(extended).jsonObject
            extended = current.with(
                "${parent}addedLater".split('.'),
                appJson.parseToJsonElement("""{"list":[1,"two",null],"flag":true}""")
            ).toString()
        }

        assertEquals(5, extended.split("addedLater").size - 1)
        assertEquals(DECODED_SAMPLE, decode(extended))
    }

    @Test
    fun `markers may be missing, null or partly there`() {
        assertNull(decode(sampleWith("markers", null)).markers)
        assertNull(decode(sampleWith("markers", "null")).markers)
        assertEquals(PlaybackMarkersDto(), decode(sampleWith("markers", "{}")).markers)
        for (name in listOf("skipIntroStartMs", "skipIntroEndMs", "creditsStartMs")) {
            for (value in listOf(null, "null")) {
                val markers = decode(sampleWith("markers.$name", value)).markers!!
                val times = listOf(markers.skipIntroStartMs, markers.skipIntroEndMs, markers.creditsStartMs)

                assertEquals("$name=$value", 1, times.count { it == null })
            }
        }
    }

    @Test
    fun `the poster may be missing or null`() {
        for (value in listOf(null, "null")) {
            assertEquals(DECODED_SAMPLE.copy(posterUrl = null), decode(sampleWith("posterUrl", value)))
        }
    }

    @Test
    fun `an empty answer and one made of nulls decode to nothing`() {
        val nulls = JsonObject(sample.mapValues { JsonNull }).toString()

        assertEquals(PlaybackSessionDto(), decode("{}"))
        assertEquals(PlaybackSessionDto(), decode(nulls))
    }

    @Test
    fun `missing or null markers and poster still give a session`() {
        for (value in listOf(null, "null")) {
            val withoutBoth = appJson.parseToJsonElement(sampleWith("markers", value)).jsonObject
                .with(listOf("posterUrl"), value?.let(appJson::parseToJsonElement))
            val session = serve(MockResponse().setBody(withoutBoth.toString())).getOrThrow()

            assertNull(session.posterUrl)
            assertNull(session.markers.skipIntroStartMs)
            assertNull(session.markers.skipIntroEndMs)
            assertNull(session.markers.creditsStartMs)
        }
    }

    @Test
    fun `a value of the wrong type is a parse error`() {
        // The control: unchanged, the sample plays. So each failure below comes from its one change.
        assertEquals("Fight Club", serve(MockResponse().setBody(SAMPLE)).getOrThrow().title)
        val changes = listOf(
            "schemaVersion" to "1.5",
            "title" to "{}",
            "posterUrl" to "7",
            "stream" to "[]",
            "stream.manifestUrl" to "[]",
            "stream.isLive" to "\"maybe\"",
            "playbackPolicy" to "\"none\"",
            "playbackPolicy.minBufferMs" to "\"soon\"",
            "playbackPolicy.maxBufferMs" to "3000000000",
            "playbackPolicy.maxBitrateWifiBps" to "{}",
            "markers" to "[]",
            "markers.creditsStartMs" to "true",
            "telemetry.enabled" to "1"
        )

        for ((path, value) in changes) {
            val error = serve(MockResponse().setBody(sampleWith(path, value))).exceptionOrNull()

            assertTrue("$path=$value gave $error", error is AppError.Parse)
            assertTrue("$path=$value gave ${error?.cause}", error?.cause is SerializationException)
        }
    }
}
