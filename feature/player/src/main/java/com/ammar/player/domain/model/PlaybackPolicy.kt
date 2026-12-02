package com.ammar.player.domain.model

/** Times are in milliseconds, bitrates in bits per second. A null bitrate means no cap. */
data class PlaybackPolicy(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
    val maxBitrateCellularBps: Long?,
    val maxBitrateWifiBps: Long?,
    val preferredAudioLang: String?,
    val preferredSubtitleLang: String?,
    val allowDownload: Boolean
)
