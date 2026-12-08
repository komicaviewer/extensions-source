package com.twkevinzhang.newshub.extension.runtime

import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import com.twkevinzhang.extension_api.SourceNetworkRequest
import com.twkevinzhang.extension_api.SourceRuntime
import com.twkevinzhang.extension_api.NetworkOperations

/**
 * Keeps existing request builders and parsers while removing their ambient network authority.
 * The terminal interceptor never calls the OkHttp transport; every request crosses the
 * source-scoped Host broker supplied to the isolated Service session.
 */
fun SourceRuntime.brokerBackedHttpClient(operation: String = NetworkOperations.SOURCE_READ): OkHttpClient =
    OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request()
            // OkHttp only reports IOException to the caller; anything else (notably the
            // CancellationException a Host-cancelled request arrives as) is rethrown on the
            // dispatcher thread and kills the isolated process.
            val response = try {
                runBlocking {
                    network.execute(
                        SourceNetworkRequest(
                            operation = operation,
                            method = request.method,
                            url = request.url.toString(),
                            headers = request.headers.toMultimap().mapValues { (_, values) ->
                                values.joinToString(",")
                            },
                            body = request.body?.let { body ->
                                okio.Buffer().use { buffer ->
                                    body.writeTo(buffer)
                                    buffer.readByteArray()
                                }
                            },
                        ),
                    )
                }
            } catch (error: IOException) {
                throw error
            } catch (error: Exception) {
                throw IOException("Brokered request failed", error)
            }
            val headers = okhttp3.Headers.Builder().apply {
                response.headers.forEach { (name, value) -> add(name, value) }
            }.build()
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(response.code)
                .message("Brokered response")
                .headers(headers)
                .body(
                    response.body.toResponseBody(
                        headers["Content-Type"]?.toMediaTypeOrNull(),
                    ),
                )
                .build()
        }
        .build()
