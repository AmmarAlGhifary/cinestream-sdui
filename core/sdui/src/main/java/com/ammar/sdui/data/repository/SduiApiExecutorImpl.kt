package com.ammar.sdui.data.repository

import com.ammar.network.source.SduiCallDataSource
import io.github.ammaralghifary.blueprint.actions.ApiCallAction
import io.github.ammaralghifary.blueprint.actions.SduiApiExecutor
import io.github.ammaralghifary.blueprint.actions.SduiApiResponse
import javax.inject.Inject

/** Performs `api_call` on the app's HTTP client, which signs it and adds the schema headers. */
class SduiApiExecutorImpl @Inject constructor(
    private val calls: SduiCallDataSource
) : SduiApiExecutor {

    override suspend fun execute(action: ApiCallAction): SduiApiResponse {
        val answer = calls.call(action.method, action.endpoint, action.body)
        return SduiApiResponse(answer.status, answer.headers, answer.body)
    }
}
