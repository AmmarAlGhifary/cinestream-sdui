package com.ammar.player.data

import com.ammar.network.error.AppError
import com.ammar.network.source.decodedApiResult
import com.ammar.player.domain.PlaybackPolicySanitizer
import com.ammar.player.domain.PlaybackRepository
import com.ammar.player.domain.model.PlaybackMarkers
import com.ammar.player.domain.model.PlaybackSession
import com.ammar.player.domain.model.PlaybackTelemetry
import com.ammar.player.domain.model.StreamProtocol
import com.ammar.player.domain.model.StreamSource
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import javax.inject.Inject

private const val DEFAULT_TITLE = "CineStream Feature"

class PlaybackRepositoryImpl @Inject constructor(
    private val api: PlaybackApi
) : PlaybackRepository {

    override suspend fun getPlayback(mediaId: String, network: String?, lang: String?): Result<PlaybackSession> =
        decodedApiResult { api.getPlayback(mediaId, network, lang).toSession(requestedId = mediaId) }

    /** Throws [AppError.Parse] when there is nothing to play. */
    private fun PlaybackSessionDto.toSession(requestedId: String) = PlaybackSession(
        mediaId = mediaId?.takeUnless { it.isBlank() } ?: requestedId,
        title = title?.takeUnless { it.isBlank() } ?: DEFAULT_TITLE,
        posterUrl = posterUrl.httpsOrNull(),
        stream = stream?.toSource() ?: throw AppError.Parse(),
        policy = PlaybackPolicySanitizer.sanitize(playbackPolicy),
        markers = PlaybackMarkers(
            skipIntroStartMs = markers?.skipIntroStartMs,
            skipIntroEndMs = markers?.skipIntroEndMs,
            creditsStartMs = markers?.creditsStartMs
        ),
        telemetry = PlaybackTelemetry(
            enabled = telemetry?.enabled ?: false,
            endpoint = telemetry?.endpoint?.takeUnless { it.isBlank() }
        )
    )

    private fun StreamSourceDto.toSource(): StreamSource? {
        val manifest = manifestUrl.httpsOrNull() ?: return null
        val fallback = fallbackManifestUrl.httpsOrNull()?.takeUnless { it == manifest }
        return StreamSource(
            manifestUrl = manifest,
            fallbackManifestUrl = fallback,
            protocol = StreamProtocol.entries.firstOrNull { it.name.equals(protocol, ignoreCase = true) }
                ?: protocolOf(manifest),
            // The named protocol is about the primary address, so the fallback's comes from its own path.
            fallbackProtocol = fallback?.let { protocolOf(it) },
            isLive = isLive ?: false
        )
    }

    private fun protocolOf(url: String): StreamProtocol {
        val isDash = url.toHttpUrlOrNull()?.encodedPath?.endsWith(".mpd", ignoreCase = true) == true
        return if (isDash) StreamProtocol.DASH else StreamProtocol.HLS
    }

    /** The address, if it is a complete https one. The player gets it as the server wrote it. */
    private fun String?.httpsOrNull(): String? =
        this?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) && it.toHttpUrlOrNull() != null }
}
