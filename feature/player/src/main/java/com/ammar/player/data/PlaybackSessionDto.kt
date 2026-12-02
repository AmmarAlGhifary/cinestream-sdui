package com.ammar.player.data

import kotlinx.serialization.Serializable

// The playback answer as sent. Every field is nullable and defaults to null: with
// coerceInputValues, any other default would silently replace a null the server sent. The safe
// values are chosen by the repository and PlaybackPolicySanitizer.

@Serializable
data class PlaybackSessionDto(
    val schemaVersion: Int? = null,
    val mediaId: String? = null,
    val title: String? = null,
    val posterUrl: String? = null,
    val stream: StreamSourceDto? = null,
    val playbackPolicy: PlaybackPolicyDto? = null,
    val markers: PlaybackMarkersDto? = null,
    val telemetry: PlaybackTelemetryDto? = null
)

@Serializable
data class StreamSourceDto(
    val manifestUrl: String? = null,
    val fallbackManifestUrl: String? = null,
    val protocol: String? = null,
    val isLive: Boolean? = null
)

@Serializable
data class PlaybackPolicyDto(
    val minBufferMs: Int? = null,
    val maxBufferMs: Int? = null,
    val bufferForPlaybackMs: Int? = null,
    val bufferForPlaybackAfterRebufferMs: Int? = null,
    val maxBitrateCellularBps: Long? = null,
    val maxBitrateWifiBps: Long? = null,
    val preferredAudioLang: String? = null,
    val preferredSubtitleLang: String? = null,
    val allowDownload: Boolean? = null
)

@Serializable
data class PlaybackMarkersDto(
    val skipIntroStartMs: Long? = null,
    val skipIntroEndMs: Long? = null,
    val creditsStartMs: Long? = null
)

@Serializable
data class PlaybackTelemetryDto(
    val enabled: Boolean? = null,
    val endpoint: String? = null
)
