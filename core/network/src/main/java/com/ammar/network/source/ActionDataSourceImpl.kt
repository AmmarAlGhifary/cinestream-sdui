package com.ammar.network.source

import com.ammar.network.error.AppError
import com.ammar.network.error.HttpErrorParser
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.JsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resumeWithException

internal class ActionDataSourceImpl(
    client: OkHttpClient,
    private val baseUrl: HttpUrl
) : ActionDataSource, SduiCallDataSource {

    private val client = client.withoutRedirects()

    override suspend fun send(method: String, endpoint: String, body: JsonObject?): Result<String> = apiResult {
        exchange(request(method, endpoint, body)) { response ->
            if (response.isSuccessful) Result.success(response.body?.string().orEmpty())
            else Result.failure(
                HttpErrorParser.parse(response.code, response.headers, response.body).also(::logHttpError)
            )
        }
    }

    override suspend fun call(method: String, endpoint: String, body: JsonObject?): ServerAnswer =
        exchange(request(method, endpoint, body)) { response ->
            ServerAnswer(response.code, response.headers.toMultimap(), response.body?.string().orEmpty())
        }

    /** The endpoint comes from the server. It may only name an API path on our own backend. */
    private fun request(method: String, endpoint: String, body: JsonObject?): Request {
        val verb = method.uppercase()
        val url = baseUrl.resolve(endpoint)?.takeIf { it.isSameOrigin(baseUrl) && it.isActionEndpoint() }
        if (url == null || verb !in METHODS) throw AppError.InvalidRequest()
        val payload = if (verb == "GET") null else body?.toString().orEmpty().toRequestBody(JSON)
        return Request.Builder().url(url).method(verb, payload).build()
    }

    private suspend fun <T> exchange(
        request: Request,
        read: (Response) -> T
    ): T = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                continuation.resumeWith(runCatching { response.use(read) })
            }
        })
    }

    private companion object {
        val JSON = "application/json".toMediaType()
        val METHODS = setOf("GET", "POST", "PUT", "PATCH", "DELETE")
    }
}
