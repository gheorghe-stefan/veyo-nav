package com.veyo.nav.domain.model

enum class VehicleType {
    CAR,
    CAMPER,
}

enum class FerryPreference {
    ALLOW,
    AVOID,
    PREFER,
}

/**
 * Physical dimensions and routing constraints for a paved-road vehicle.
 * All physical dimensions and weight must be strictly positive finite values.
 */
data class VehicleProfile(
    val type: VehicleType,
    val heightMeters: Double,
    val widthMeters: Double,
    val lengthMeters: Double,
    val weightKg: Double,
    val maxSpeedKmh: Int? = null,
    val ferryPreference: FerryPreference = FerryPreference.ALLOW,
    val displayName: String = "",
    val vehicleColor: String = "",
    val licensePlate: String = "",
    val countryTollOverrides: Map<String, TollHandling> = emptyMap(),
) {
    init {
        require(heightMeters.isFinite() && heightMeters > 0.0) {
            "heightMeters must be positive, was $heightMeters"
        }
        require(widthMeters.isFinite() && widthMeters > 0.0) {
            "widthMeters must be positive, was $widthMeters"
        }
        require(lengthMeters.isFinite() && lengthMeters > 0.0) {
            "lengthMeters must be positive, was $lengthMeters"
        }
        require(weightKg.isFinite() && weightKg > 0.0) {
            "weightKg must be positive, was $weightKg"
        }
        if (maxSpeedKmh != null) {
            require(maxSpeedKmh > 0) {
                "maxSpeedKmh must be positive when specified, was $maxSpeedKmh"
            }
        }
    }

    companion object {
        fun defaultCar(): VehicleProfile = VehicleProfile(
            type = VehicleType.CAR,
            heightMeters = 1.5,
            widthMeters = 1.85,
            lengthMeters = 4.5,
            weightKg = 1_800.0,
        )

        fun defaultCamper(): VehicleProfile = VehicleProfile(
            type = VehicleType.CAMPER,
            heightMeters = 2.5,
            widthMeters = 2.05,
            lengthMeters = 6.2,
            weightKg = 3_500.0,
            maxSpeedKmh = 110,
        )
    }
}
