package com.veyo.nav.data.routing

import com.veyo.nav.data.network.NetworkTrafficCategory
import com.veyo.nav.data.network.NetworkTrafficTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Raw JSON transport shared between online HTTP Valhalla and on-device native `valhalla-mobile`
 * so costing, per-country vignette avoidance, alternatives, dynamic corridor enrichment, and OSM
 * speed limit parsing stay 100% unified across online and offline routing.
 */
interface ValhallaTransport {
    val isOffline: Boolean

    suspend fun route(requestJson: String): String

    suspend fun traceAttributes(requestJson: String): String
}

/**
 * Online HTTP [ValhallaTransport] targeting a Valhalla server (defaults to FOSSGIS Europe).
 */
class HttpValhallaTransport(
    private val endpointUrl: String = ValhallaOnlineRoutingEngine.DEFAULT_VALHALLA_ENDPOINT,
    private val traceEndpointUrl: String = ValhallaOnlineRoutingEngine.DEFAULT_VALHALLA_TRACE_ENDPOINT,
    private val connectTimeoutMs: Int = 6_000,
    private val readTimeoutMs: Int = 25_000,
) : ValhallaTransport {

    override val isOffline: Boolean = false

    override suspend fun route(requestJson: String): String =
        withContext(Dispatchers.IO) {
            postJson(endpointUrl, requestJson)
        }

    override suspend fun traceAttributes(requestJson: String): String =
        withContext(Dispatchers.IO) {
            postJson(traceEndpointUrl, requestJson)
        }

    private fun postJson(url: String, payload: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "VeyoNav/0.9.5")
        }

        return try {
            val reqBytes = payload.toByteArray(Charsets.UTF_8).size.toLong()
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val err = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                NetworkTrafficTracker.recordHttpExchange(
                    category = NetworkTrafficCategory.OTHER,
                    urlString = url,
                    requestBodyBytes = reqBytes,
                    responseBodyBytes = err.toByteArray(Charsets.UTF_8).size.toLong(),
                )
                throw IllegalStateException("Valhalla HTTP $code: ${err.take(200)}")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            NetworkTrafficTracker.recordHttpExchange(
                category = NetworkTrafficCategory.OTHER,
                urlString = url,
                requestBodyBytes = reqBytes,
                responseBodyBytes = body.toByteArray(Charsets.UTF_8).size.toLong(),
            )
            body
        } finally {
            connection.disconnect()
        }
    }
}
