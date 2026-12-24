package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class VehicleProfileTest {

    @Test
    fun `creates valid car and camper profiles`() {
        val car = VehicleProfile.defaultCar()
        val camper = VehicleProfile.defaultCamper()

        assertEquals(VehicleType.CAR, car.type)
        assertEquals(VehicleType.CAMPER, camper.type)
        assertEquals(6.2, camper.lengthMeters)
        assertEquals(2.5, camper.heightMeters)
        assertEquals(3_500.0, camper.weightKg)
    }

    @ParameterizedTest
    @ValueSource(doubles = [0.0, -0.1, -2.5, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY])
    fun `rejects non-positive or non-finite height`(invalidHeight: Double) {
        assertThrows(IllegalArgumentException::class.java) {
            VehicleProfile(
                type = VehicleType.CAMPER,
                heightMeters = invalidHeight,
                widthMeters = 2.3,
                lengthMeters = 6.2,
                weightKg = 3_500.0,
            )
        }
    }

    @ParameterizedTest
    @ValueSource(doubles = [0.0, -1.8, Double.NaN, Double.POSITIVE_INFINITY])
    fun `rejects non-positive or non-finite width`(invalidWidth: Double) {
        assertThrows(IllegalArgumentException::class.java) {
            VehicleProfile(
                type = VehicleType.CAR,
                heightMeters = 1.5,
                widthMeters = invalidWidth,
                lengthMeters = 4.5,
                weightKg = 1_800.0,
            )
        }
    }

    @ParameterizedTest
    @ValueSource(doubles = [0.0, -6.2, Double.NaN, Double.POSITIVE_INFINITY])
    fun `rejects non-positive or non-finite length`(invalidLength: Double) {
        assertThrows(IllegalArgumentException::class.java) {
            VehicleProfile(
                type = VehicleType.CAMPER,
                heightMeters = 2.5,
                widthMeters = 2.3,
                lengthMeters = invalidLength,
                weightKg = 3_500.0,
            )
        }
    }

    @ParameterizedTest
    @ValueSource(doubles = [0.0, -3_500.0, Double.NaN, Double.POSITIVE_INFINITY])
    fun `rejects non-positive or non-finite weight`(invalidWeight: Double) {
        assertThrows(IllegalArgumentException::class.java) {
            VehicleProfile(
                type = VehicleType.CAMPER,
                heightMeters = 2.5,
                widthMeters = 2.3,
                lengthMeters = 6.2,
                weightKg = invalidWeight,
            )
        }
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -10])
    fun `rejects non-positive maxSpeedKmh when specified`(invalidSpeed: Int) {
        assertThrows(IllegalArgumentException::class.java) {
            VehicleProfile(
                type = VehicleType.CAMPER,
                heightMeters = 2.5,
                widthMeters = 2.3,
                lengthMeters = 6.2,
                weightKg = 3_500.0,
                maxSpeedKmh = invalidSpeed,
            )
        }
    }
}
