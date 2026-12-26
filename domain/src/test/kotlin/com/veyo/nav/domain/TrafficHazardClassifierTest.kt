package com.veyo.nav.domain

import com.veyo.nav.domain.model.TrafficHazardClassifier
import com.veyo.nav.domain.model.TrafficHazardKind
import com.veyo.nav.domain.model.TrafficSeverity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TrafficHazardClassifierTest {

    @Test
    fun classifiesExplicitTomTomIconCategoriesWithSemanticColors() {
        val roadClosed = TrafficHazardClassifier.classify(iconCategory = 8, severity = TrafficSeverity.CLOSED)
        assertEquals(TrafficHazardKind.ROAD_CLOSED, roadClosed)
        assertEquals("#F87171", roadClosed.accentHex)

        val laneClosed = TrafficHazardClassifier.classify(iconCategory = 7, severity = TrafficSeverity.MODERATE)
        assertEquals(TrafficHazardKind.LANE_CLOSED, laneClosed)
        assertEquals("#FB923C", laneClosed.accentHex)

        val roadworks = TrafficHazardClassifier.classify(iconCategory = 9, severity = TrafficSeverity.MODERATE)
        assertEquals(TrafficHazardKind.ROADWORKS, roadworks)
        assertEquals("#FB923C", roadworks.accentHex)

        val accident = TrafficHazardClassifier.classify(iconCategory = 1, severity = TrafficSeverity.SEVERE)
        assertEquals(TrafficHazardKind.ACCIDENT, accident)
        assertEquals("#F87171", accident.accentHex)

        val ice = TrafficHazardClassifier.classify(iconCategory = 5, severity = TrafficSeverity.SEVERE)
        assertEquals(TrafficHazardKind.ICE_SNOW, ice)
        assertEquals("#38BDF8", ice.accentHex)

        val rain = TrafficHazardClassifier.classify(iconCategory = 4, severity = TrafficSeverity.MODERATE)
        assertEquals(TrafficHazardKind.RAIN_FLOOD, rain)
        assertEquals("#38BDF8", rain.accentHex)

        val flood = TrafficHazardClassifier.classify(iconCategory = 11, severity = TrafficSeverity.SEVERE)
        assertEquals(TrafficHazardKind.RAIN_FLOOD, flood)
        assertEquals("#38BDF8", flood.accentHex)

        val fog = TrafficHazardClassifier.classify(iconCategory = 2, severity = TrafficSeverity.MODERATE)
        assertEquals(TrafficHazardKind.FOG, fog)
        assertEquals("#CBD5E1", fog.accentHex)

        val wind = TrafficHazardClassifier.classify(iconCategory = 10, severity = TrafficSeverity.MODERATE)
        assertEquals(TrafficHazardKind.WIND, wind)
        assertEquals("#7DD3FC", wind.accentHex)

        val heavyJam = TrafficHazardClassifier.classify(iconCategory = 6, severity = TrafficSeverity.SEVERE)
        assertEquals(TrafficHazardKind.HEAVY_TRAFFIC, heavyJam)
        assertEquals("#F87171", heavyJam.accentHex)

        val moderateJam = TrafficHazardClassifier.classify(iconCategory = 6, severity = TrafficSeverity.MODERATE)
        assertEquals(TrafficHazardKind.MODERATE_TRAFFIC, moderateJam)
        assertEquals("#FB923C", moderateJam.accentHex)

        val lightJam = TrafficHazardClassifier.classify(iconCategory = 6, severity = TrafficSeverity.LOW)
        assertEquals(TrafficHazardKind.LIGHT_TRAFFIC, lightJam)
        assertEquals("#FACC15", lightJam.accentHex)

        assertEquals(
            TrafficHazardKind.DANGEROUS_CONDITIONS,
            TrafficHazardClassifier.classify(iconCategory = 3, severity = TrafficSeverity.MODERATE),
        )
        assertEquals(
            TrafficHazardKind.DANGEROUS_CONDITIONS,
            TrafficHazardClassifier.classify(iconCategory = 14, severity = TrafficSeverity.LOW),
        )
    }

    @Test
    fun fallsBackToTextClassificationWhenIconCategoryIsMissing() {
        assertEquals(
            TrafficHazardKind.LANE_CLOSED,
            TrafficHazardClassifier.classify(
                iconCategory = null,
                severity = TrafficSeverity.MODERATE,
                categoryLabel = "Lane Closed",
                description = "A13 Lane closed near Landquart",
            ),
        )
        assertEquals(
            TrafficHazardKind.ICE_SNOW,
            TrafficHazardClassifier.classify(
                iconCategory = null,
                severity = TrafficSeverity.MODERATE,
                description = "Snowy road conditions over pass",
            ),
        )
        assertEquals(
            TrafficHazardKind.ROADWORKS,
            TrafficHazardClassifier.classify(
                iconCategory = null,
                severity = TrafficSeverity.MODERATE,
                description = "Roadworks ahead",
            ),
        )
        assertEquals(
            TrafficHazardKind.ROAD_CLOSED,
            TrafficHazardClassifier.classify(
                iconCategory = null,
                severity = TrafficSeverity.CLOSED,
                description = "Road blocked ahead",
            ),
        )
        assertEquals(
            TrafficHazardKind.FOG,
            TrafficHazardClassifier.classify(
                iconCategory = null,
                severity = TrafficSeverity.MODERATE,
                description = "Dense fog and low visibility",
            ),
        )
        assertEquals(
            TrafficHazardKind.WIND,
            TrafficHazardClassifier.classify(
                iconCategory = null,
                severity = TrafficSeverity.MODERATE,
                description = "Strong wind gusts",
            ),
        )
        assertEquals(
            TrafficHazardKind.ACCIDENT,
            TrafficHazardClassifier.classify(
                iconCategory = null,
                severity = TrafficSeverity.SEVERE,
                description = "Accident clearing",
            ),
        )
    }
}
