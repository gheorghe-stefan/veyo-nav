package com.veyo.nav.domain.model

/**
 * Downloadable regional offline pack metadata (map vector tiles + future Valhalla/POI data).
 */
data class RegionPack(
    val id: String,
    val name: String,
    val subtitle: String,
    val countryCodes: List<String>,
    val bounds: BoundingBox,
    val estimatedSizeMb: Long,
    val minZoom: Double = 4.0,
    val maxZoom: Double = 13.0,
    val group: String = "Europe",
) {
    init {
        require(id.isNotBlank()) { "RegionPack id must not be blank" }
        require(name.isNotBlank()) { "RegionPack name must not be blank" }
        require(estimatedSizeMb > 0L) { "estimatedSizeMb must be positive, was $estimatedSizeMb" }
        require(minZoom >= 0.0 && maxZoom >= minZoom) {
            "Invalid zoom range [$minZoom, $maxZoom]"
        }
    }
}

sealed interface PackDownloadState {
    data object NotInstalled : PackDownloadState

    data class Downloading(val progressPercent: Int) : PackDownloadState {
        init {
            require(progressPercent in 0..100) {
                "progressPercent must be in 0..100, was $progressPercent"
            }
        }
    }

    data class Paused(val progressPercent: Int) : PackDownloadState {
        init {
            require(progressPercent in 0..100) {
                "progressPercent must be in 0..100, was $progressPercent"
            }
        }
    }

    data class Installed(
        val sizeBytes: Long,
        val updatedAtEpochMs: Long,
    ) : PackDownloadState

    data class Failed(val reason: String) : PackDownloadState
}

data class RegionPackStatus(
    val pack: RegionPack,
    val state: PackDownloadState,
)
