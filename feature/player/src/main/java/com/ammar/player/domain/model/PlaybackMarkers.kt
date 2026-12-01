package com.ammar.player.domain.model

data class PlaybackMarkers(
    val skipIntroStartMs: Long?,
    val skipIntroEndMs: Long?,
    val creditsStartMs: Long?
)
