package com.ammar.player.domain

import com.ammar.player.domain.model.PlaybackSession

interface PlaybackRepository {
    /** A failure is always an [com.ammar.network.error.AppError]. */
    suspend fun getPlayback(mediaId: String, network: String?, lang: String?): Result<PlaybackSession>
}
