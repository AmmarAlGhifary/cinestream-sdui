package com.ammar.player.domain

import com.ammar.player.data.PlaybackPolicyDto
import com.ammar.player.domain.model.PlaybackPolicy

/**
 * Turns whatever the server sent into a policy the player accepts: missing values are filled in and
 * impossible ones corrected, so that DefaultLoadControl.Builder never throws on the result.
 */
object PlaybackPolicySanitizer {

    private const val MIN_BUFFER_MS = 15_000
    private const val MAX_BUFFER_MS = 50_000
    private const val BUFFER_FOR_PLAYBACK_MS = 2_000
    private const val BUFFER_AFTER_REBUFFER_MS = 5_000
    private const val MAX_BITRATE_CELLULAR_BPS = 2_500_000L

    private val BUFFER_FOR_PLAYBACK_RANGE_MS = 500..10_000

    fun sanitize(raw: PlaybackPolicyDto?): PlaybackPolicy {
        // The order matters: each value is the lower bound of the next.
        val bufferForPlayback = (raw?.bufferForPlaybackMs ?: BUFFER_FOR_PLAYBACK_MS)
            .coerceIn(BUFFER_FOR_PLAYBACK_RANGE_MS)
        val afterRebuffer = (raw?.bufferForPlaybackAfterRebufferMs ?: BUFFER_AFTER_REBUFFER_MS)
            .coerceAtLeast(bufferForPlayback)
        val minBuffer = (raw?.minBufferMs ?: MIN_BUFFER_MS).coerceAtLeast(afterRebuffer)
        val maxBuffer = (raw?.maxBufferMs ?: MAX_BUFFER_MS).coerceAtLeast(minBuffer)

        return PlaybackPolicy(
            minBufferMs = minBuffer,
            maxBufferMs = maxBuffer,
            bufferForPlaybackMs = bufferForPlayback,
            bufferForPlaybackAfterRebufferMs = afterRebuffer,
            maxBitrateCellularBps = (raw?.maxBitrateCellularBps ?: MAX_BITRATE_CELLULAR_BPS).asCap(),
            maxBitrateWifiBps = raw?.maxBitrateWifiBps?.asCap(),
            preferredAudioLang = raw?.preferredAudioLang?.takeUnless { it.isBlank() },
            preferredSubtitleLang = raw?.preferredSubtitleLang?.takeUnless { it.isBlank() },
            allowDownload = raw?.allowDownload ?: false
        )
    }

    /** A cap of zero or less would allow nothing, so it counts as no cap. */
    private fun Long.asCap(): Long? = takeIf { it > 0 }
}
