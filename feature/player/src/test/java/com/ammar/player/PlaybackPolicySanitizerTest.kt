package com.ammar.player

import androidx.media3.exoplayer.DefaultLoadControl
import com.ammar.player.data.PlaybackPolicyDto
import com.ammar.player.domain.PlaybackPolicySanitizer.sanitize
import com.ammar.player.domain.model.PlaybackPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class PlaybackPolicySanitizerTest {

    /** The real check: Media3 throws on durations that contradict each other. */
    private fun loadControl(policy: PlaybackPolicy) = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            policy.minBufferMs,
            policy.maxBufferMs,
            policy.bufferForPlaybackMs,
            policy.bufferForPlaybackAfterRebufferMs
        )
        .build()

    private fun PlaybackPolicy.durations() =
        listOf(minBufferMs, maxBufferMs, bufferForPlaybackMs, bufferForPlaybackAfterRebufferMs)

    @Test
    fun `the builder rejects the bad policy as sent`() {
        assertThrows(IllegalArgumentException::class.java) {
            DefaultLoadControl.Builder().setBufferDurationsMs(-100, 50, 2_000, 5_000)
        }
    }

    @Test
    fun `the bad policy is raised to values the builder accepts`() {
        val policy = sanitize(PlaybackPolicyDto(minBufferMs = -100, maxBufferMs = 50))

        assertEquals(listOf(5_000, 5_000, 2_000, 5_000), policy.durations())
        loadControl(policy)
    }

    @Test
    fun `each duration is the lower bound of the next`() {
        val raised = sanitize(PlaybackPolicyDto(1, 2, 60_000, 3))
        val low = sanitize(PlaybackPolicyDto(bufferForPlaybackMs = -1))

        assertEquals(listOf(10_000, 10_000, 10_000, 10_000), raised.durations())
        assertEquals(500, low.bufferForPlaybackMs)
    }

    @Test
    fun `no combination of extreme or missing durations makes the builder throw`() {
        val values = listOf(
            null, Int.MIN_VALUE, -100, -1, 0, 1, 499, 500, 2_000, 5_000,
            10_000, 10_001, 15_000, 50_000, Int.MAX_VALUE
        )
        for (min in values) for (max in values) for (start in values) for (rebuffer in values) {
            loadControl(sanitize(PlaybackPolicyDto(min, max, start, rebuffer)))
        }
    }

    @Test
    fun `a bitrate cap of zero or less means no cap`() {
        val policy = sanitize(PlaybackPolicyDto(maxBitrateCellularBps = 0, maxBitrateWifiBps = -1))

        assertNull(policy.maxBitrateCellularBps)
        assertNull(policy.maxBitrateWifiBps)
    }

    @Test
    fun `blank languages are dropped and download is off by default`() {
        val policy = sanitize(PlaybackPolicyDto(preferredAudioLang = " ", preferredSubtitleLang = ""))

        assertNull(policy.preferredAudioLang)
        assertNull(policy.preferredSubtitleLang)
        assertFalse(policy.allowDownload)
    }
}
