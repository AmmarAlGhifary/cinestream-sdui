package com.ammar.player.domain.model

data class PlaybackSession(
    val mediaId: String,
    val title: String,
    val posterUrl: String?,
    val stream: StreamSource,
    val policy: PlaybackPolicy,
    val markers: PlaybackMarkers,
    val telemetry: PlaybackTelemetry
)
