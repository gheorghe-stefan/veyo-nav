package com.veyo.nav.domain

import com.veyo.nav.domain.model.BorderCrossingLayout
import com.veyo.nav.domain.model.BorderCrossingOrientation
import com.veyo.nav.domain.model.BorderFlagPlacement
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BorderCrossingOrientationTest {

    @Test
    fun routeBarAlwaysAlignsTopBottomWithEnteringCountryOnTop() {
        val placement = BorderCrossingOrientation.forRouteBar(fromCountryCode = "ch", toCountryCode = "at")
        assertEquals(
            BorderFlagPlacement(BorderCrossingLayout.TOP_BOTTOM, "AT", "CH"),
            placement,
        )
    }

    @Test
    fun mapHeadingUpDrivingIntoBorderAlignsTopBottomWithEnteringOnTop() {
        val placement = BorderCrossingOrientation.forMap(
            fromCountryCode = "CH",
            toCountryCode = "AT",
            crossingBearingDegrees = 92.0,
            cameraBearingDegrees = 90.0,
        )
        assertEquals(
            BorderFlagPlacement(BorderCrossingLayout.TOP_BOTTOM, "AT", "CH"),
            placement,
        )
    }

    @Test
    fun mapNorthUpEastboundCrossingAlignsLeftRightWithLeavingLeftAndEnteringRight() {
        val placement = BorderCrossingOrientation.forMap(
            fromCountryCode = "CH",
            toCountryCode = "AT",
            crossingBearingDegrees = 90.0,
            cameraBearingDegrees = 0.0,
        )
        assertEquals(
            BorderFlagPlacement(BorderCrossingLayout.LEFT_RIGHT, "CH", "AT"),
            placement,
        )
    }

    @Test
    fun mapNorthUpWestboundCrossingAlignsLeftRightWithEnteringLeftAndLeavingRight() {
        val placement = BorderCrossingOrientation.forMap(
            fromCountryCode = "CH",
            toCountryCode = "AT",
            crossingBearingDegrees = 270.0,
            cameraBearingDegrees = 0.0,
        )
        assertEquals(
            BorderFlagPlacement(BorderCrossingLayout.LEFT_RIGHT, "AT", "CH"),
            placement,
        )
    }

    @Test
    fun mapNorthUpSouthboundCrossingAlignsTopBottomWithLeavingTopAndEnteringBottom() {
        val placement = BorderCrossingOrientation.forMap(
            fromCountryCode = "DE",
            toCountryCode = "CH",
            crossingBearingDegrees = 180.0,
            cameraBearingDegrees = 0.0,
        )
        assertEquals(
            BorderFlagPlacement(BorderCrossingLayout.TOP_BOTTOM, "DE", "CH"),
            placement,
        )
    }

    @Test
    fun handlesAngleWrapAroundAcrossNorthAndNegativeBearings() {
        val placement = BorderCrossingOrientation.forMap(
            fromCountryCode = "AT",
            toCountryCode = "DE",
            crossingBearingDegrees = 350.0,
            cameraBearingDegrees = 10.0,
        )
        assertEquals(
            BorderFlagPlacement(BorderCrossingLayout.TOP_BOTTOM, "DE", "AT"),
            placement,
        )
    }
}
