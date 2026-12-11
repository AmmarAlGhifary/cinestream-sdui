package com.ammar.network.source

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

/** Tells the backend that this app renders schema 2 screens, and with which Blueprint. */
internal class SchemaHeadersInterceptor(private val blueprintVersion: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response = chain.proceed(
        chain.request().newBuilder()
            .header("X-SDUI-Schema", "2")
            .header("X-Blueprint-Version", blueprintVersion)
            .build()
    )
}

/** This client, adding the schema headers. First, so the log shows them. */
internal fun OkHttpClient.withSchemaHeaders(blueprintVersion: String): OkHttpClient =
    newBuilder().apply { interceptors().add(0, SchemaHeadersInterceptor(blueprintVersion)) }.build()
