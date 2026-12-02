package com.ammar.player.data

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface PlaybackApi {

    @GET("api/v1/playback/{mediaId}")
    suspend fun getPlayback(
        @Path("mediaId") mediaId: String,
        @Query("network") network: String? = null,
        @Query("lang") lang: String? = null
    ): PlaybackSessionDto
}
