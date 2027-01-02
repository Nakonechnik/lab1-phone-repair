package com.example.phonerepair.data

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException
import javax.inject.Inject

class NetworkTestInterceptor @Inject constructor(
    private val testMode: TestModeStore
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        return when (testMode.current()) {
            NetworkTestMode.NORMAL -> chain.proceed(request)
            NetworkTestMode.OFFLINE -> throw IOException("Нет сети")
            NetworkTestMode.SLOW -> {
                repeat(20) {
                    if (chain.call().isCanceled()) throw IOException("Отменено")
                    Thread.sleep(100)
                }
                chain.proceed(request)
            }
            NetworkTestMode.SERVER_ERROR -> Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(503)
                .message("Service Unavailable")
                .body("".toResponseBody("text/plain".toMediaType()))
                .build()
        }
    }
}
