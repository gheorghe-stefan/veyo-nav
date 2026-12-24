package com.veyo.nav.domain.model

import kotlin.math.pow

/**
 * Pure Kotlin polyline decoder supporting both Valhalla precision-6 and standard precision-5 shapes.
 */
object PolylineDecoder {
    fun decode(encoded: String, precision: Int = 6): List<GeoPoint> {
        if (encoded.isEmpty()) return emptyList()
        require(precision in 1..7) { "precision must be in 1..7, was $precision" }

        val factor = 10.0.pow(precision)
        val result = ArrayList<GeoPoint>()
        var index = 0
        var lat = 0L
        var lon = 0L
        val length = encoded.length

        while (index < length) {
            var shift = 0
            var acc = 0L
            var byteVal: Int
            do {
                if (index >= length) return result
                byteVal = encoded[index++].code - 63
                acc = acc or ((byteVal and 0x1F).toLong() shl shift)
                shift += 5
            } while (byteVal >= 0x20)
            val dLat = if ((acc and 1L) != 0L) (acc shr 1).inv() else (acc shr 1)
            lat += dLat

            shift = 0
            acc = 0L
            do {
                if (index >= length) return result
                byteVal = encoded[index++].code - 63
                acc = acc or ((byteVal and 0x1F).toLong() shl shift)
                shift += 5
            } while (byteVal >= 0x20)
            val dLon = if ((acc and 1L) != 0L) (acc shr 1).inv() else (acc shr 1)
            lon += dLon

            val decodedLat = (lat / factor).coerceIn(-90.0, 90.0)
            val decodedLon = (lon / factor).coerceIn(-180.0, 180.0)
            result += GeoPoint(decodedLat, decodedLon)
        }
        return result
    }
}
