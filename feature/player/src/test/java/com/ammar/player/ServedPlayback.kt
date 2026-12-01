package com.ammar.player

import com.ammar.network.di.NetworkModule
import com.ammar.player.data.PlaybackApi
import com.ammar.player.data.PlaybackRepositoryImpl
import com.ammar.player.domain.model.PlaybackSession
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import retrofit2.Retrofit

/** The Json the app's Retrofit decodes with. */
internal val appJson = NetworkModule.provideJsonParser()

/** What the repository makes of [response], served over HTTP and decoded as in the app. */
internal fun serve(response: MockResponse): Result<PlaybackSession> = MockWebServer().use { server ->
    server.enqueue(response)
    val api = Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(appJson.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(PlaybackApi::class.java)
    val result = runBlocking { PlaybackRepositoryImpl(api).getPlayback("550", "wifi", "id") }
    assertEquals("/api/v1/playback/550?network=wifi&lang=id", server.takeRequest().path)
    result
}
