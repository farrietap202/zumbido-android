package com.zumbido.app.data.network

import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Runs [request] and hands the response to [block], cancelling the underlying socket as soon as
 * the coroutine is cancelled. A blocking `execute()` ignores cancellation, which made every
 * `withTimeoutOrNull` around it wait for OkHttp's own (much longer) timeouts.
 */
suspend fun <T> OkHttpClient.executeCancellable(request: Request, block: (Response) -> T): T =
    withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { cont ->
            val call = newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    cont.resumeWith(runCatching { response.use(block) })
                }
            })
        }
    }

/** Body of a successful response, or null when the request fails for any network reason. */
suspend fun OkHttpClient.fetchText(request: Request): String? = try {
    executeCancellable(request) { resp -> if (resp.isSuccessful) resp.body?.string() else null }
} catch (_: IOException) {
    null
}

/** Like [runCatching], but lets coroutine cancellation through instead of treating it as a failure. */
inline fun <T> runCatchingCancellable(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

/** a1, b1, c1, a2, b2, c2... so no single source monopolizes the start of a list. */
fun <T> List<List<T>>.roundRobin(): List<T> {
    val out = ArrayList<T>(sumOf { it.size })
    for (i in 0 until (maxOfOrNull { it.size } ?: 0)) {
        for (list in this) if (i < list.size) out.add(list[i])
    }
    return out
}
