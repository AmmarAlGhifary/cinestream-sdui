package com.ammar.player.domain

import com.ammar.player.data.PlaybackPolicyDto
import com.ammar.player.domain.model.PlaybackPolicy

/** Fills in null and missing values only; CS-SEC-DEVELOPER adds the invariant clamping next. */
object PlaybackPolicySanitizer {

    private const val MIN_BUFFER_MS = 15_000
    private const val MAX_BUFFER_MS = 50_000
    private const val BUFFER_FOR_PLAYBACK_MS = 2_000
    private const val BUFFER_AFTER_REBUFFER_MS = 5_000
    private const val MAX_BITRATE_CELLULAR_BPS = 2_500_000L

    fun sanitize(raw: PlaybackPolicyDto?): PlaybackPolicy = PlaybackPolicy(
        minBufferMs = raw?.minBufferMs ?: MIN_BUFFER_MS,
        maxBufferMs = raw?.maxBufferMs ?: MAX_BUFFER_MS,
        bufferForPlaybackMs = raw?.bufferForPlaybackMs ?: BUFFER_FOR_PLAYBACK_MS,
        bufferForPlaybackAfterRebufferMs = raw?.bufferForPlaybackAfterRebufferMs ?: BUFFER_AFTER_REBUFFER_MS,
        maxBitrateCellularBps = raw?.maxBitrateCellularBps ?: MAX_BITRATE_CELLULAR_BPS,
        maxBitrateWifiBps = raw?.maxBitrateWifiBps,
        preferredAudioLang = raw?.preferredAudioLang,
        preferredSubtitleLang = raw?.preferredSubtitleLang,
        allowDownload = raw?.allowDownload ?: false
    )
}
