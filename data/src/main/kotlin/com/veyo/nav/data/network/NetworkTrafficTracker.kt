package com.veyo.nav.data.network

import java.util.concurrent.atomic.AtomicLong

enum class NetworkTrafficCategory {
    TRAFFIC,
    MAP,
    OTHER,
}

data class NetworkTrafficSnapshot(
    val trafficTxBytes: Long = 0L,
    val trafficRxBytes: Long = 0L,
    val otherTxBytes: Long = 0L,
    val otherRxBytes: Long = 0L,
)

/**
 * Thread-safe process-wide accumulator for outgoing (TX) and incoming (RX) network bytes
 * categorized by purpose (Traffic data vs. Other: routing, POIs, elevation, weather, schedules).
 * Map tile traffic is derived in Android diagnostics by reconciling kernel UID TrafficStats
 * against these explicitly tracked buckets.
 */
object NetworkTrafficTracker {
    private const val ESTIMATED_REQ_HEADER_BYTES = 220L
    private const val ESTIMATED_RESP_HEADER_BYTES = 260L

    private val trafficTx = AtomicLong(0L)
    private val trafficRx = AtomicLong(0L)
    private val otherTx = AtomicLong(0L)
    private val otherRx = AtomicLong(0L)

    fun recordHttpExchange(
        category: NetworkTrafficCategory,
        urlString: String,
        requestBodyBytes: Long = 0L,
        responseBodyBytes: Long = 0L,
    ) {
        val tx = (urlString.length.toLong() + ESTIMATED_REQ_HEADER_BYTES + requestBodyBytes.coerceAtLeast(0L))
        val rx = if (responseBodyBytes > 0L) {
            responseBodyBytes + ESTIMATED_RESP_HEADER_BYTES
        } else {
            ESTIMATED_RESP_HEADER_BYTES
        }
        when (category) {
            NetworkTrafficCategory.TRAFFIC -> {
                trafficTx.addAndGet(tx)
                trafficRx.addAndGet(rx)
            }
            NetworkTrafficCategory.OTHER, NetworkTrafficCategory.MAP -> {
                otherTx.addAndGet(tx)
                otherRx.addAndGet(rx)
            }
        }
    }

    fun snapshot(): NetworkTrafficSnapshot = NetworkTrafficSnapshot(
        trafficTxBytes = trafficTx.get(),
        trafficRxBytes = trafficRx.get(),
        otherTxBytes = otherTx.get(),
        otherRxBytes = otherRx.get(),
    )

    fun reset() {
        trafficTx.set(0L)
        trafficRx.set(0L)
        otherTx.set(0L)
        otherRx.set(0L)
    }
}
