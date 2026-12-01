package com.ammar.network.source

import android.util.Log
import com.ammar.network.error.AppError
import com.ammar.network.error.HttpErrorParser
import com.ammar.network.error.toAppError
import kotlinx.serialization.SerializationException
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Response
import kotlin.coroutines.cancellation.CancellationException

private const val TAG = "CineStreamNetwork"

/** Runs a call so that every failure arrives as an [AppError]. Cancellation passes through. */
internal suspend fun <T> apiResult(call: suspend () -> Result<T>): Result<T> =
    try {
        call().recoverCatching { throw it.toAppError() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e.toAppError())
    }

/**
 * [apiResult] for a service method that returns its decoded body, which Retrofit reports by throwing:
 * a non-2xx answer becomes [AppError.Http] and an unreadable or missing body [AppError.Parse].
 */
suspend fun <T> decodedApiResult(call: suspend () -> T): Result<T> =
    apiResult {
        try {
            Result.success(call())
        } catch (e: HttpException) {
            val error = e.response()?.let { HttpErrorParser.parse(it).also(::logHttpError) }
            Result.failure(error ?: AppError.Http(e.code()))
        } catch (e: SerializationException) {
            Result.failure(AppError.Parse(e))
        } catch (e: KotlinNullPointerException) {
            // What Retrofit throws for a success without a body.
            Result.failure(AppError.Parse(e))
        }
    }

/** The text of a 2xx answer, empty for one without a body. */
internal fun Response<ResponseBody>.bodyOrError(): Result<String> =
    if (isSuccessful) Result.success(body()?.string().orEmpty())
    else Result.failure(HttpErrorParser.parse(this).also(::logHttpError))

/** Server-written titles and messages stay out of the log. */
internal fun logHttpError(error: AppError.Http) {
    Log.w(TAG, "HTTP ${error.status} code=${error.serverCode} request_id=${error.requestId}")
}
