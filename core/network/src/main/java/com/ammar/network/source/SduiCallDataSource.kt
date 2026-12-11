package com.ammar.network.source

import kotlinx.serialization.json.JsonObject

/** An answer as the server sent it, whatever its status. */
class ServerAnswer(val status: Int, val headers: Map<String, List<String>>, val body: String)

/** The request behind a Blueprint `api_call`, which may only reach our own backend's API paths. */
interface SduiCallDataSource {
    /** Throws when there is no answer: a refused endpoint or method, or a failed connection. */
    suspend fun call(method: String, endpoint: String, body: JsonObject?): ServerAnswer
}
