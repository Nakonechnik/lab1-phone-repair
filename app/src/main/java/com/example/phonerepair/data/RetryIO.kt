package com.example.phonerepair.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import retrofit2.HttpException
import java.io.IOException
import kotlin.coroutines.coroutineContext
import kotlin.time.Duration.Companion.milliseconds

suspend fun <T> retryIO(
    times: Int = 3,
    initialDelay: Long = 500,
    block: suspend () -> T
): T {
    var pause = initialDelay
    repeat(times - 1) {
        try {
            return block()
        } catch (e: IOException) {
            if (!coroutineContext.isActive) throw e
        } catch (e: HttpException) {
            if (e.code() < 500) throw e
        }
        delay(pause.milliseconds)
        pause *= 2
    }
    return block()
}
