package com.veyo.nav.domain.model

import java.util.Locale

/**
 * Ultra-compact CSV codec for real-drive GNSS trace recording and JVM/device replay.
 * One row is ~55 bytes (~195 KB/hour at 1 Hz), keeping `drive_*.jsonl` event logs clean
 * while allowing exact replay of noisy tunnel/urban GPS traces.
 */
object DriveTraceCsvCodec {
    const val HEADER = "tsMs,lat,lon,speedMps,bearing,accM,sats,src"

    fun formatRow(position: FusedPosition, satellitesUsed: Int = -1): String {
        val srcCode = when (position.source) {
            PositionSource.GNSS -> "G"
            PositionSource.DEAD_RECKONING -> "D"
            PositionSource.LOST -> "L"
        }
        return String.format(
            Locale.US,
            "%d,%.6f,%.6f,%.2f,%.1f,%.1f,%d,%s",
            position.timestampEpochMs,
            position.location.latitude,
            position.location.longitude,
            position.speedMps,
            position.bearingDegrees,
            position.accuracyMeters,
            satellitesUsed,
            srcCode,
        )
    }

    fun parseRows(csvContent: String): List<FusedPosition> {
        if (csvContent.isBlank()) return emptyList()
        val result = mutableListOf<FusedPosition>()
        csvContent.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("tsMs,")) return@forEach
            val parts = line.split(',')
            if (parts.size < 8) return@forEach
            val tsMs = parts[0].toLongOrNull() ?: return@forEach
            val lat = parts[1].toDoubleOrNull() ?: return@forEach
            val lon = parts[2].toDoubleOrNull() ?: return@forEach
            val speedMps = parts[3].toDoubleOrNull() ?: 0.0
            val bearing = parts[4].toDoubleOrNull() ?: 0.0
            val accM = (parts[5].toDoubleOrNull() ?: 5.0).coerceAtLeast(1.0)
            val src = when (parts[7].trim().uppercase(Locale.US)) {
                "D" -> PositionSource.DEAD_RECKONING
                "L" -> PositionSource.LOST
                else -> PositionSource.GNSS
            }
            val confidence = (1.0 - (accM / 100.0)).coerceIn(0.3, 1.0)
            result += FusedPosition(
                location = GeoPoint(lat.coerceIn(-90.0, 90.0), lon.coerceIn(-180.0, 180.0)),
                speedMps = speedMps.coerceAtLeast(0.0),
                bearingDegrees = bearing,
                accuracyMeters = accM,
                confidence = confidence,
                source = src,
                timestampEpochMs = tsMs,
            )
        }
        return result
    }
}
