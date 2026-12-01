package com.ammar.player.domain.model

// The tracks a viewer can choose from. They come from the manifest, not from the backend.

data class VideoTrackOption(
    val id: String,
    val label: String,
    val width: Int?,
    val height: Int?,
    val bitrateBps: Long?
)

data class AudioTrackOption(
    val id: String,
    val label: String,
    val language: String?
)

data class SubtitleTrackOption(
    val id: String,
    val label: String,
    val language: String?
)
