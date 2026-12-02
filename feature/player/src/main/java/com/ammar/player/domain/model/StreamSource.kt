package com.ammar.player.domain.model

data class StreamSource(
    val manifestUrl: String,
    val fallbackManifestUrl: String?,
    /** Describes [manifestUrl] only. */
    val protocol: StreamProtocol,
    /** Describes [fallbackManifestUrl]. Null when there is no fallback. */
    val fallbackProtocol: StreamProtocol?,
    val isLive: Boolean
)

enum class StreamProtocol { HLS, DASH }
