package com.twkevinzhang.newshub.extension.runtime

import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.twkevinzhang.extension_api.AuthState
import com.twkevinzhang.extension_api.AuthenticationSession
import com.twkevinzhang.extension_api.SourceNetwork
import com.twkevinzhang.extension_api.SourceNetworkRequest
import com.twkevinzhang.extension_api.SourceNetworkResponse
import com.twkevinzhang.extension_api.SourceRuntime

class BrokerBackedOkHttpTest {
    private val hostCancelled = object : SourceRuntime {
        override val network = object : SourceNetwork {
            override suspend fun execute(request: SourceNetworkRequest): SourceNetworkResponse =
                throw CancellationException("cancelled")
        }
        override val authentication = object : AuthenticationSession {
            override val state = MutableStateFlow(AuthState.SignedOut)
            override fun markExpired() = Unit
        }
    }

    @Test
    fun `host cancellation reaches an async caller as an IOException instead of killing the process`() {
        val done = CountDownLatch(1)
        var failure: IOException? = null
        var escaped: Throwable? = null
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, error -> escaped = error }
        hostCancelled.brokerBackedHttpClient()
            .newCall(Request.Builder().url("https://example.com/").build())
            .enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    failure = e
                    done.countDown()
                }
                override fun onResponse(call: Call, response: Response) = done.countDown()
            })

        try {
            assertTrue("callback never ran", done.await(5, TimeUnit.SECONDS))
            Thread.sleep(200)
            assertTrue(failure != null)
            assertNull("escaped to the OkHttp dispatcher thread: $escaped", escaped)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previous)
        }
    }
}
