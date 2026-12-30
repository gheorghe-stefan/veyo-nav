package com.veyo.nav.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veyo.nav.domain.model.BadgeCatalog
import com.veyo.nav.domain.model.BadgeId
import com.veyo.nav.domain.model.BadgeUnlockEvent
import com.veyo.nav.domain.model.LogbookMoment
import com.veyo.nav.domain.model.LogbookMomentKind
import com.veyo.nav.domain.model.VehicleType
import kotlinx.coroutines.delay

/**
 * Custom vector badge emblems matching Veyo's dark-glass & neon-crest aesthetic.
 * Every badge has its own geometric crest shape (hexagon, shield, diamond, medallion)
 * and bespoke vector artwork rendered via Compose [Canvas].
 */
@Composable
fun BadgeEmblemCanvas(
    badgeId: BadgeId,
    unlocked: Boolean,
    modifier: Modifier = Modifier,
) {
    val isSecretLocked = badgeId == BadgeId.MIDNIGHT_EXPLORER && !unlocked
    Canvas(modifier = modifier.alpha(if (unlocked) 1f else 0.72f)) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        when {
            isSecretLocked -> drawSecretShield(s)
            badgeId == BadgeId.ALPINE_PASS_CONQUEROR -> drawAlpinePassCrest(s)
            badgeId == BadgeId.MERRY_GO_ROUND -> drawMerryGoRoundCrest(s)
            badgeId == BadgeId.BORDER_HOPPER -> drawBorderHopperCrest(s)
            badgeId == BadgeId.ALPINE_MOLE -> drawAlpineMoleCrest(s)
            badgeId == BadgeId.MICROSTATE_COLLECTOR -> drawMicrostateCrest(s)
            badgeId == BadgeId.TRAINSPOTTER -> drawTrainspotterCrest(s)
            badgeId == BadgeId.CAMPERVAN_NOMAD -> drawCampervanCrest(s)
            badgeId == BadgeId.ALL_WEATHER_CAPTAIN -> drawAllWeatherCrest(s)
            badgeId == BadgeId.ROAD_REBEL -> drawRoadRebelCrest(s)
            badgeId == BadgeId.TRAFFIC_DODGER -> drawTrafficDodgerCrest(s)
            badgeId == BadgeId.ARCTIC_CIRCLE -> drawArcticCircleCrest(s, unlocked)
            badgeId == BadgeId.MIDNIGHT_EXPLORER -> drawMidnightExplorerCrest(s)
        }
    }
}

private fun DrawScope.hexPath(s: Float, inset: Float): Path = Path().apply {
    val cx = s * 0.5f
    val top = inset
    val bot = s - inset
    val left = inset + s * 0.06f
    val right = s - inset - s * 0.06f
    val upperY = s * 0.25f + inset * 0.35f
    val lowerY = s * 0.72f - inset * 0.35f
    moveTo(cx, top)
    lineTo(right, upperY)
    lineTo(right, lowerY)
    lineTo(cx, bot)
    lineTo(left, lowerY)
    lineTo(left, upperY)
    close()
}

private fun DrawScope.shieldPath(s: Float, inset: Float): Path = Path().apply {
    val cx = s * 0.5f
    val l = inset + s * 0.08f
    val r = s - inset - s * 0.08f
    val top = inset + s * 0.02f
    val shoulder = s * 0.20f + inset * 0.3f
    val mid = s * 0.56f
    val bot = s - inset
    moveTo(cx, top)
    lineTo(r, shoulder)
    lineTo(r, mid)
    cubicTo(r, s * 0.80f, cx + s * 0.18f, bot - s * 0.04f, cx, bot)
    cubicTo(cx - s * 0.18f, bot - s * 0.04f, l, s * 0.80f, l, mid)
    lineTo(l, shoulder)
    close()
}

private fun DrawScope.drawAlpinePassCrest(s: Float) {
    val outer = hexPath(s, s * 0.03f)
    val inner = hexPath(s, s * 0.10f)
    drawPath(
        outer,
        Brush.linearGradient(listOf(Color(0xFFFDE68A), Color(0xFFF59E0B), Color(0xFFB45309))),
    )
    drawPath(outer, Color(0xFFFEF3C7), style = Stroke(width = s * 0.02f))
    drawPath(
        inner,
        Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E3A5F))),
    )
    // Twin Alpine peaks
    val leftPeak = Path().apply {
        moveTo(s * 0.20f, s * 0.72f)
        lineTo(s * 0.43f, s * 0.31f)
        lineTo(s * 0.65f, s * 0.72f)
        close()
    }
    val rightPeak = Path().apply {
        moveTo(s * 0.45f, s * 0.72f)
        lineTo(s * 0.66f, s * 0.36f)
        lineTo(s * 0.84f, s * 0.72f)
        close()
    }
    drawPath(leftPeak, Color(0xFF334155))
    drawPath(rightPeak, Color(0xFF475569))
    // Snow caps
    val leftSnow = Path().apply {
        moveTo(s * 0.35f, s * 0.45f)
        lineTo(s * 0.43f, s * 0.31f)
        lineTo(s * 0.50f, s * 0.44f)
        lineTo(s * 0.44f, s * 0.41f)
        lineTo(s * 0.40f, s * 0.47f)
        close()
    }
    val rightSnow = Path().apply {
        moveTo(s * 0.59f, s * 0.47f)
        lineTo(s * 0.66f, s * 0.36f)
        lineTo(s * 0.73f, s * 0.48f)
        lineTo(s * 0.67f, s * 0.44f)
        close()
    }
    drawPath(leftSnow, Color(0xFFF8FAFC))
    drawPath(rightSnow, Color(0xFFE2E8F0))
    // Winding cyan hairpin road
    val road = Path().apply {
        moveTo(s * 0.30f, s * 0.76f)
        cubicTo(s * 0.58f, s * 0.73f, s * 0.36f, s * 0.62f, s * 0.58f, s * 0.58f)
        cubicTo(s * 0.69f, s * 0.56f, s * 0.50f, s * 0.50f, s * 0.54f, s * 0.47f)
    }
    drawPath(road, Color(0xFF38BDF8), style = Stroke(width = s * 0.036f, cap = StrokeCap.Round))
    drawCircle(Color(0xFFFDE68A), radius = s * 0.032f, center = Offset(s * 0.50f, s * 0.21f))
}

private fun DrawScope.drawMerryGoRoundCrest(s: Float) {
    val c = Offset(s * 0.5f, s * 0.5f)
    drawCircle(
        Brush.linearGradient(listOf(Color(0xFF7DD3FC), Color(0xFF0EA5E9), Color(0xFF0369A1))),
        radius = s * 0.45f,
        center = c,
    )
    drawCircle(Color(0xFFE0F2FE), radius = s * 0.45f, center = c, style = Stroke(width = s * 0.02f))
    drawCircle(Color(0xFF0B1320), radius = s * 0.385f, center = c)
    // 4 approach arms
    val armStroke = s * 0.06f
    drawLine(Color(0xFF334155), Offset(s * 0.5f, s * 0.16f), Offset(s * 0.5f, s * 0.27f), armStroke, StrokeCap.Round)
    drawLine(Color(0xFF334155), Offset(s * 0.5f, s * 0.73f), Offset(s * 0.5f, s * 0.84f), armStroke, StrokeCap.Round)
    drawLine(Color(0xFF334155), Offset(s * 0.16f, s * 0.5f), Offset(s * 0.27f, s * 0.5f), armStroke, StrokeCap.Round)
    drawLine(Color(0xFF334155), Offset(s * 0.73f, s * 0.5f), Offset(s * 0.84f, s * 0.5f), armStroke, StrokeCap.Round)
    // Glowing 360 loop arc
    drawArc(
        color = Color(0xFF38BDF8),
        startAngle = -55f,
        sweepAngle = 310f,
        useCenter = false,
        topLeft = Offset(s * 0.28f, s * 0.28f),
        size = Size(s * 0.44f, s * 0.44f),
        style = Stroke(width = s * 0.065f, cap = StrokeCap.Round),
    )
    // Golden arrowhead
    val arrow = Path().apply {
        moveTo(s * 0.67f, s * 0.32f)
        lineTo(s * 0.78f, s * 0.44f)
        lineTo(s * 0.62f, s * 0.44f)
        close()
    }
    drawPath(arrow, Color(0xFFFDE047))
    // Emerald island
    drawCircle(Color(0xFF10B981), radius = s * 0.105f, center = c)
    drawCircle(Color(0xFF052E16), radius = s * 0.045f, center = c)
}

private fun DrawScope.drawBorderHopperCrest(s: Float) {
    val outer = shieldPath(s, s * 0.03f)
    val inner = shieldPath(s, s * 0.10f)
    drawPath(outer, Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFF94A3B8), Color(0xFF475569))))
    drawPath(outer, Color(0xFFF8FAFC), style = Stroke(width = s * 0.018f))
    drawPath(inner, Color(0xFF0F2937))
    // Three interlocking European border medallions (CH / EU / AT)
    drawCircle(Color(0xFFDC2626), radius = s * 0.115f, center = Offset(s * 0.34f, s * 0.44f))
    drawCircle(Color.White, radius = s * 0.115f, center = Offset(s * 0.34f, s * 0.44f), style = Stroke(s * 0.018f))
    drawLine(Color.White, Offset(s * 0.34f, s * 0.38f), Offset(s * 0.34f, s * 0.50f), s * 0.032f)
    drawLine(Color.White, Offset(s * 0.28f, s * 0.44f), Offset(s * 0.40f, s * 0.44f), s * 0.032f)

    drawCircle(Color(0xFF1D4ED8), radius = s * 0.115f, center = Offset(s * 0.50f, s * 0.36f))
    drawCircle(Color.White, radius = s * 0.115f, center = Offset(s * 0.50f, s * 0.36f), style = Stroke(s * 0.018f))
    drawCircle(Color(0xFFFACC15), radius = s * 0.045f, center = Offset(s * 0.50f, s * 0.36f))

    drawCircle(Color(0xFFDC2626), radius = s * 0.115f, center = Offset(s * 0.66f, s * 0.44f))
    drawRect(Color.White, topLeft = Offset(s * 0.555f, s * 0.41f), size = Size(s * 0.21f, s * 0.06f))
    drawCircle(Color.White, radius = s * 0.115f, center = Offset(s * 0.66f, s * 0.44f), style = Stroke(s * 0.018f))

    // Crossing emerald highway arc
    val arcPath = Path().apply {
        moveTo(s * 0.27f, s * 0.70f)
        quadraticTo(s * 0.50f, s * 0.57f, s * 0.73f, s * 0.70f)
    }
    drawPath(arcPath, Color(0xFF34D399), style = Stroke(width = s * 0.042f, cap = StrokeCap.Round))
}

private fun DrawScope.drawAlpineMoleCrest(s: Float) {
    drawRoundRect(
        Brush.linearGradient(listOf(Color(0xFFC4B5FD), Color(0xFF7C3AED), Color(0xFF4C1D95))),
        topLeft = Offset(s * 0.08f, s * 0.08f),
        size = Size(s * 0.84f, s * 0.84f),
        cornerRadius = CornerRadius(s * 0.22f, s * 0.22f),
    )
    drawRoundRect(
        Color(0xFF111827),
        topLeft = Offset(s * 0.14f, s * 0.14f),
        size = Size(s * 0.72f, s * 0.72f),
        cornerRadius = CornerRadius(s * 0.17f, s * 0.17f),
    )
    // Tunnel arch
    val outerArch = Path().apply {
        moveTo(s * 0.24f, s * 0.76f)
        lineTo(s * 0.24f, s * 0.48f)
        arcTo(Rect(s * 0.24f, s * 0.24f, s * 0.76f, s * 0.72f), 180f, 180f, false)
        lineTo(s * 0.76f, s * 0.76f)
        close()
    }
    drawPath(outerArch, Color(0xFF1E293B))
    drawPath(outerArch, Color(0xFFA78BFA), style = Stroke(width = s * 0.028f))
    val innerArch = Path().apply {
        moveTo(s * 0.33f, s * 0.76f)
        lineTo(s * 0.33f, s * 0.50f)
        arcTo(Rect(s * 0.33f, s * 0.33f, s * 0.67f, s * 0.67f), 180f, 180f, false)
        lineTo(s * 0.67f, s * 0.76f)
        close()
    }
    drawPath(innerArch, Color(0xFF020617))
    // Headlights
    val beamL = Path().apply {
        moveTo(s * 0.42f, s * 0.69f); lineTo(s * 0.35f, s * 0.51f); lineTo(s * 0.47f, s * 0.51f); close()
    }
    val beamR = Path().apply {
        moveTo(s * 0.58f, s * 0.69f); lineTo(s * 0.53f, s * 0.51f); lineTo(s * 0.65f, s * 0.51f); close()
    }
    drawPath(beamL, Color(0xFFFDE047).copy(alpha = 0.58f))
    drawPath(beamR, Color(0xFFFDE047).copy(alpha = 0.58f))
    drawRoundRect(
        Color(0xFF38BDF8),
        topLeft = Offset(s * 0.38f, s * 0.66f),
        size = Size(s * 0.24f, s * 0.085f),
        cornerRadius = CornerRadius(s * 0.03f, s * 0.03f),
    )
}

private fun DrawScope.drawMicrostateCrest(s: Float) {
    val outer = Path().apply {
        moveTo(s * 0.5f, s * 0.04f)
        lineTo(s * 0.96f, s * 0.5f)
        lineTo(s * 0.5f, s * 0.96f)
        lineTo(s * 0.04f, s * 0.5f)
        close()
    }
    val inner = Path().apply {
        moveTo(s * 0.5f, s * 0.12f)
        lineTo(s * 0.88f, s * 0.5f)
        lineTo(s * 0.5f, s * 0.88f)
        lineTo(s * 0.12f, s * 0.5f)
        close()
    }
    drawPath(outer, Color(0xFF0EA5E9))
    drawPath(outer, Color(0xFFBAE6FD), style = Stroke(width = s * 0.022f))
    drawPath(inner, Color(0xFF0F172A))
    // Golden crown
    val crown = Path().apply {
        moveTo(s * 0.30f, s * 0.57f)
        lineTo(s * 0.34f, s * 0.38f)
        lineTo(s * 0.43f, s * 0.47f)
        lineTo(s * 0.50f, s * 0.33f)
        lineTo(s * 0.57f, s * 0.47f)
        lineTo(s * 0.66f, s * 0.38f)
        lineTo(s * 0.70f, s * 0.57f)
        close()
    }
    drawPath(crown, Color(0xFFFBBF24))
    drawRoundRect(
        Color(0xFFF59E0B),
        topLeft = Offset(s * 0.30f, s * 0.59f),
        size = Size(s * 0.40f, s * 0.065f),
        cornerRadius = CornerRadius(s * 0.025f, s * 0.025f),
    )
}

private fun DrawScope.drawTrainspotterCrest(s: Float) {
    val c = Offset(s * 0.5f, s * 0.5f)
    drawCircle(Color(0xFF10B981), radius = s * 0.45f, center = c)
    drawCircle(Color(0xFFD1FAE5), radius = s * 0.45f, center = c, style = Stroke(s * 0.02f))
    drawCircle(Color(0xFF0B1F1C), radius = s * 0.385f, center = c)
    // Catenary wire
    drawLine(Color(0xFFFDE047), Offset(s * 0.22f, s * 0.29f), Offset(s * 0.78f, s * 0.29f), s * 0.022f, StrokeCap.Round)
    drawLine(Color(0xFFFDE047), Offset(s * 0.50f, s * 0.29f), Offset(s * 0.44f, s * 0.42f), s * 0.022f)
    drawLine(Color(0xFFFDE047), Offset(s * 0.50f, s * 0.29f), Offset(s * 0.56f, s * 0.42f), s * 0.022f)
    // Car on flatbed
    val car = Path().apply {
        moveTo(s * 0.30f, s * 0.62f)
        lineTo(s * 0.35f, s * 0.46f)
        lineTo(s * 0.65f, s * 0.46f)
        lineTo(s * 0.72f, s * 0.62f)
        close()
    }
    drawPath(car, Color(0xFF38BDF8))
    drawCircle(Color(0xFF0F172A), radius = s * 0.045f, center = Offset(s * 0.38f, s * 0.62f))
    drawCircle(Color(0xFF0F172A), radius = s * 0.045f, center = Offset(s * 0.62f, s * 0.62f))
    // Flatbed + rail
    drawRoundRect(Color(0xFF94A3B8), topLeft = Offset(s * 0.20f, s * 0.65f), size = Size(s * 0.60f, s * 0.06f), cornerRadius = CornerRadius(s * 0.02f))
    drawCircle(Color(0xFFCBD5E1), radius = s * 0.04f, center = Offset(s * 0.32f, s * 0.74f))
    drawCircle(Color(0xFFCBD5E1), radius = s * 0.04f, center = Offset(s * 0.68f, s * 0.74f))
    drawLine(Color(0xFF34D399), Offset(s * 0.18f, s * 0.79f), Offset(s * 0.82f, s * 0.79f), s * 0.028f, StrokeCap.Round)
}

private fun DrawScope.drawCampervanCrest(s: Float) {
    val outer = hexPath(s, s * 0.03f)
    val inner = hexPath(s, s * 0.10f)
    drawPath(outer, Brush.linearGradient(listOf(Color(0xFFFCD34D), Color(0xFFEA580C), Color(0xFF9A3412))))
    drawPath(outer, Color(0xFFFFEDD5), style = Stroke(s * 0.02f))
    drawPath(inner, Color(0xFF171726))
    // Stars
    drawCircle(Color(0xFFFDE68A), radius = s * 0.02f, center = Offset(s * 0.34f, s * 0.29f))
    drawCircle(Color(0xFFFDE68A), radius = s * 0.024f, center = Offset(s * 0.65f, s * 0.26f))
    // Campervan silhouette
    val van = Path().apply {
        moveTo(s * 0.24f, s * 0.64f)
        lineTo(s * 0.24f, s * 0.42f)
        lineTo(s * 0.62f, s * 0.42f)
        lineTo(s * 0.75f, s * 0.54f)
        lineTo(s * 0.75f, s * 0.64f)
        close()
    }
    drawPath(van, Color(0xFFF8FAFC))
    drawRect(Color(0xFF38BDF8), topLeft = Offset(s * 0.29f, s * 0.46f), size = Size(s * 0.16f, s * 0.09f))
    drawRect(Color(0xFF38BDF8), topLeft = Offset(s * 0.49f, s * 0.46f), size = Size(s * 0.16f, s * 0.09f))
    drawRect(Color(0xFFF97316), topLeft = Offset(s * 0.24f, s * 0.57f), size = Size(s * 0.51f, s * 0.035f))
    drawCircle(Color(0xFF0F172A), radius = s * 0.06f, center = Offset(s * 0.36f, s * 0.65f))
    drawCircle(Color(0xFFE2E8F0), radius = s * 0.06f, center = Offset(s * 0.36f, s * 0.65f), style = Stroke(s * 0.02f))
    drawCircle(Color(0xFF0F172A), radius = s * 0.06f, center = Offset(s * 0.64f, s * 0.65f))
    drawCircle(Color(0xFFE2E8F0), radius = s * 0.06f, center = Offset(s * 0.64f, s * 0.65f), style = Stroke(s * 0.02f))
}

private fun DrawScope.drawAllWeatherCrest(s: Float) {
    val c = Offset(s * 0.5f, s * 0.5f)
    drawCircle(Color(0xFF3B82F6), radius = s * 0.45f, center = c)
    drawCircle(Color(0xFFDBEAFE), radius = s * 0.45f, center = c, style = Stroke(s * 0.02f))
    drawCircle(Color(0xFF0C192C), radius = s * 0.385f, center = c)
    // Cloud
    drawCircle(Color(0xFFCBD5E1), radius = s * 0.11f, center = Offset(s * 0.39f, s * 0.45f))
    drawCircle(Color(0xFFCBD5E1), radius = s * 0.14f, center = Offset(s * 0.52f, s * 0.40f))
    drawCircle(Color(0xFFCBD5E1), radius = s * 0.10f, center = Offset(s * 0.64f, s * 0.46f))
    drawRoundRect(Color(0xFFCBD5E1), topLeft = Offset(s * 0.30f, s * 0.44f), size = Size(s * 0.42f, s * 0.11f), cornerRadius = CornerRadius(s * 0.05f))
    // Raindrops
    drawLine(Color(0xFF38BDF8), Offset(s * 0.38f, s * 0.60f), Offset(s * 0.34f, s * 0.71f), s * 0.036f, StrokeCap.Round)
    drawLine(Color(0xFF38BDF8), Offset(s * 0.51f, s * 0.60f), Offset(s * 0.47f, s * 0.71f), s * 0.036f, StrokeCap.Round)
    drawLine(Color(0xFF38BDF8), Offset(s * 0.64f, s * 0.60f), Offset(s * 0.60f, s * 0.71f), s * 0.036f, StrokeCap.Round)
    drawLine(Color(0xFF94A3B8), Offset(s * 0.26f, s * 0.78f), Offset(s * 0.74f, s * 0.78f), s * 0.025f, StrokeCap.Round)
}

private fun DrawScope.drawRoadRebelCrest(s: Float) {
    val outer = hexPath(s, s * 0.03f)
    val inner = hexPath(s, s * 0.10f)
    drawPath(outer, Color(0xFFF43F5E))
    drawPath(outer, Color(0xFFFFE4E6), style = Stroke(s * 0.02f))
    drawPath(inner, Color(0xFF1B1020))
    // Forked rebel route
    drawLine(Color(0xFFFB7185), Offset(s * 0.50f, s * 0.78f), Offset(s * 0.50f, s * 0.52f), s * 0.055f, StrokeCap.Round)
    drawLine(Color(0xFFFB7185), Offset(s * 0.50f, s * 0.52f), Offset(s * 0.33f, s * 0.36f), s * 0.055f, StrokeCap.Round)
    drawLine(Color(0xFF38BDF8), Offset(s * 0.50f, s * 0.52f), Offset(s * 0.67f, s * 0.36f), s * 0.055f, StrokeCap.Round)
    val leftHead = Path().apply { moveTo(s * 0.27f, s * 0.30f); lineTo(s * 0.41f, s * 0.32f); lineTo(s * 0.31f, s * 0.43f); close() }
    val rightHead = Path().apply { moveTo(s * 0.73f, s * 0.30f); lineTo(s * 0.59f, s * 0.32f); lineTo(s * 0.69f, s * 0.43f); close() }
    drawPath(leftHead, Color(0xFFFDA4AF))
    drawPath(rightHead, Color(0xFF38BDF8))
    drawCircle(Color(0xFFFDE047), radius = s * 0.055f, center = Offset(s * 0.50f, s * 0.52f))
}

private fun DrawScope.drawTrafficDodgerCrest(s: Float) {
    val c = Offset(s * 0.5f, s * 0.5f)
    drawCircle(Color(0xFF64748B), radius = s * 0.45f, center = c)
    drawCircle(Color(0xFFE2E8F0), radius = s * 0.45f, center = c, style = Stroke(s * 0.02f))
    drawCircle(Color(0xFF0F172A), radius = s * 0.385f, center = c)
    // Red dashed traffic jam
    drawLine(
        Color(0xFFEF4444),
        Offset(s * 0.33f, s * 0.74f),
        Offset(s * 0.33f, s * 0.29f),
        s * 0.06f,
        StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(s * 0.08f, s * 0.05f)),
    )
    // Emerald bypass curve
    val bypass = Path().apply {
        moveTo(s * 0.33f, s * 0.74f)
        cubicTo(s * 0.66f, s * 0.68f, s * 0.66f, s * 0.38f, s * 0.46f, s * 0.29f)
    }
    drawPath(bypass, Color(0xFF10B981), style = Stroke(s * 0.055f, cap = StrokeCap.Round))
    val tip = Path().apply { moveTo(s * 0.38f, s * 0.24f); lineTo(s * 0.53f, s * 0.25f); lineTo(s * 0.45f, s * 0.37f); close() }
    drawPath(tip, Color(0xFF34D399))
}

private fun DrawScope.drawArcticCircleCrest(s: Float, unlocked: Boolean) {
    val c = Offset(s * 0.5f, s * 0.5f)
    drawCircle(if (unlocked) Color(0xFF14B8A6) else Color(0xFF334155), radius = s * 0.45f, center = c)
    drawCircle(
        if (unlocked) Color(0xFFCCFBF1) else Color(0xFF64748B),
        radius = s * 0.45f,
        center = c,
        style = Stroke(
            s * 0.02f,
            pathEffect = if (unlocked) null else PathEffect.dashPathEffect(floatArrayOf(s * 0.06f, s * 0.04f)),
        ),
    )
    drawCircle(Color(0xFF0F172A), radius = s * 0.385f, center = c)
    // Aurora waves
    val w1 = Path().apply {
        moveTo(s * 0.20f, s * 0.48f)
        cubicTo(s * 0.35f, s * 0.26f, s * 0.56f, s * 0.52f, s * 0.80f, s * 0.36f)
    }
    val w2 = Path().apply {
        moveTo(s * 0.24f, s * 0.59f)
        cubicTo(s * 0.42f, s * 0.42f, s * 0.60f, s * 0.62f, s * 0.78f, s * 0.50f)
    }
    drawPath(w1, Color(0xFF2DD4BF), style = Stroke(s * 0.045f, cap = StrokeCap.Round))
    drawPath(w2, Color(0xFF818CF8), style = Stroke(s * 0.036f, cap = StrokeCap.Round))
    // Polar star
    drawCircle(Color(0xFFF8FAFC), radius = s * 0.035f, center = Offset(s * 0.50f, s * 0.26f))
    // Arctic latitude line
    drawLine(Color(0xFF38BDF8), Offset(s * 0.26f, s * 0.72f), Offset(s * 0.74f, s * 0.72f), s * 0.022f, StrokeCap.Round)
}

private fun DrawScope.drawMidnightExplorerCrest(s: Float) {
    val outer = shieldPath(s, s * 0.03f)
    val inner = shieldPath(s, s * 0.10f)
    drawPath(outer, Brush.linearGradient(listOf(Color(0xFF818CF8), Color(0xFF4F46E5), Color(0xFF1E1B4B))))
    drawPath(outer, Color(0xFFE0E7FF), style = Stroke(s * 0.02f))
    drawPath(inner, Color(0xFF0B1026))
    // Crescent moon
    drawCircle(Color(0xFFFDE68A), radius = s * 0.14f, center = Offset(s * 0.48f, s * 0.42f))
    drawCircle(Color(0xFF0B1026), radius = s * 0.12f, center = Offset(s * 0.55f, s * 0.38f))
    drawCircle(Color(0xFFFDE68A), radius = s * 0.022f, center = Offset(s * 0.67f, s * 0.36f))
    drawCircle(Color(0xFFBAE6FD), radius = s * 0.018f, center = Offset(s * 0.32f, s * 0.34f))
    // Starry road perspective
    drawLine(Color(0xFF38BDF8), Offset(s * 0.32f, s * 0.77f), Offset(s * 0.47f, s * 0.60f), s * 0.03f, StrokeCap.Round)
    drawLine(Color(0xFF38BDF8), Offset(s * 0.68f, s * 0.77f), Offset(s * 0.53f, s * 0.60f), s * 0.03f, StrokeCap.Round)
}

private fun DrawScope.drawSecretShield(s: Float) {
    val outer = shieldPath(s, s * 0.04f)
    drawPath(outer, Color(0xFF1E293B))
    drawPath(
        outer,
        Color(0xFF475569),
        style = Stroke(s * 0.024f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(s * 0.06f, s * 0.04f))),
    )
    // Question mark glyph
    val qArc = Path().apply {
        moveTo(s * 0.39f, s * 0.40f)
        cubicTo(s * 0.39f, s * 0.27f, s * 0.62f, s * 0.27f, s * 0.62f, s * 0.40f)
        cubicTo(s * 0.62f, s * 0.48f, s * 0.50f, s * 0.50f, s * 0.50f, s * 0.59f)
    }
    drawPath(qArc, Color(0xFF64748B), style = Stroke(s * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(Color(0xFF64748B), radius = s * 0.042f, center = Offset(s * 0.50f, s * 0.71f))
}

/**
 * In-drive Badge Unlock HUD sequence:
 * - Phase 1 (0–1.8 s): Full-screen translucent crest celebration with radial glow & location stamp.
 * - Phase 2 (1.8–6.8 s): Shrinks smoothly to a badge-only icon pill docked on the right side
 *   with a live 5-second countdown ring and an `✕` close button.
 * - Clicking the minimized badge pill opens Settings → Badges highlighting that badge immediately.
 */
@Composable
fun BadgeUnlockHudOverlay(
    event: BadgeUnlockEvent?,
    earnCount: Int,
    onDismiss: () -> Unit,
    onOpenBadge: (BadgeId) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (event == null) return
    val def = remember(event.badgeId) { BadgeCatalog.definition(event.badgeId) }
    var isMinimized by remember(event.id) { mutableStateOf(false) }
    val ringProgress = remember(event.id) { Animatable(1f) }
    val fullScale = remember(event.id) { Animatable(0.62f) }

    LaunchedEffect(event.id) {
        isMinimized = false
        fullScale.snapTo(0.62f)
        fullScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        )
        delay(1_600L)
        isMinimized = true
        ringProgress.snapTo(1f)
        ringProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 5_000, easing = LinearEasing),
        )
        onDismiss()
    }

    val glowColor = when (event.badgeId) {
        BadgeId.ALPINE_PASS_CONQUEROR, BadgeId.CAMPERVAN_NOMAD -> Color(0xFFF59E0B)
        BadgeId.MERRY_GO_ROUND, BadgeId.MICROSTATE_COLLECTOR -> Color(0xFF38BDF8)
        BadgeId.BORDER_HOPPER, BadgeId.TRAINSPOTTER, BadgeId.TRAFFIC_DODGER -> Color(0xFF10B981)
        BadgeId.ALPINE_MOLE, BadgeId.MIDNIGHT_EXPLORER -> Color(0xFF8B5CF6)
        BadgeId.ROAD_REBEL -> Color(0xFFF43F5E)
        BadgeId.ALL_WEATHER_CAPTAIN, BadgeId.ARCTIC_CIRCLE -> Color(0xFF0EA5E9)
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Phase 1: Full-screen translucent celebration overlay
        AnimatedVisibility(
            visible = !isMinimized,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(280)) + scaleOut(tween(280), targetScale = 0.45f),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF020617).copy(alpha = 0.72f))
                    .clickable { isMinimized = true },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .padding(horizontal = 24.dp)
                        .graphicsLayer {
                            scaleX = fullScale.value
                            scaleY = fullScale.value
                        },
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = glowColor.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, glowColor.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = if (earnCount > 1) "BADGE EARNED ×$earnCount" else "NEW BADGE UNLOCKED",
                            color = Color(0xFFFEF3C7),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.size(156.dp)) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(glowColor.copy(alpha = 0.48f), Color.Transparent),
                                ),
                            )
                        }
                        BadgeEmblemCanvas(
                            badgeId = event.badgeId,
                            unlocked = true,
                            modifier = Modifier.size(120.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = def.title,
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = event.detail.ifBlank { def.description },
                        color = Color(0xFFE2E8F0),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF0F172A).copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                    ) {
                        val vehicleLabel = if (event.vehicleType == VehicleType.CAMPER) "Campervan" else "Daily Car"
                        Text(
                            text = "$vehicleLabel • ${event.placeLabel}",
                            color = Color(0xFF7DD3FC),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }

        // Phase 2: Minimized floating badge-only icon pill beside Route Bar with 5s ring & X
        AnimatedVisibility(
            visible = isMinimized,
            enter = fadeIn(tween(220)) + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy), initialScale = 0.65f),
            exit = fadeOut(tween(240)) + scaleOut(tween(240), targetScale = 0.7f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 74.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF0F172A).copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, Color(0xFF475569)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss badge",
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Box(contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF0F172A).copy(alpha = 0.94f),
                        border = BorderStroke(1.5.dp, glowColor.copy(alpha = 0.65f)),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .size(66.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenBadge(event.badgeId) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                                drawArc(
                                    color = Color.White.copy(alpha = 0.14f),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                                )
                                drawArc(
                                    color = glowColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * ringProgress.value,
                                    useCenter = false,
                                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }
                            BadgeEmblemCanvas(
                                badgeId = event.badgeId,
                                unlocked = true,
                                modifier = Modifier.size(44.dp),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF10B981),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 0.dp),
                    ) {
                        Text(
                            text = if (earnCount > 1) "×$earnCount" else "NEW",
                            color = Color(0xFF052E16),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Featherweight, non-blocking floating micro-pill for repeat badge earns & live logbook moments
 * (e.g., `Borders crossed +1 • CH → AT`, `Mountain pass +1`, `Roundabouts: 10`, `Traffic saved +12 min`).
 * Appears smoothly and auto-vanishes after ~2.8 seconds without ever blocking map touches.
 */
@Composable
fun LogbookMomentPillOverlay(
    moment: LogbookMoment?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (moment == null) return
    var visible by remember(moment.id) { mutableStateOf(false) }

    LaunchedEffect(moment.id) {
        visible = true
        delay(2_800L)
        visible = false
        delay(220L)
        onDismiss()
    }

    val accent = when (moment.kind) {
        LogbookMomentKind.BORDER_CROSSED,
        LogbookMomentKind.NEW_REGION,
        LogbookMomentKind.TRAFFIC_SAVED,
        LogbookMomentKind.FERRY_OR_CAR_TRAIN -> Color(0xFF10B981)
        LogbookMomentKind.MOUNTAIN_PASS,
        LogbookMomentKind.NEW_ELEVATION_RECORD -> Color(0xFFF59E0B)
        LogbookMomentKind.ROUNDABOUT_MILESTONE,
        LogbookMomentKind.LONG_TUNNEL -> Color(0xFF38BDF8)
        LogbookMomentKind.REPEAT_BADGE -> Color(0xFFA78BFA)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 74.dp, end = 74.dp),
        contentAlignment = Alignment.TopEnd,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.88f),
            exit = fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.92f),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF0F172A).copy(alpha = 0.90f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Column {
                        Text(
                            text = moment.title,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        moment.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                            Text(
                                text = sub,
                                color = Color(0xFFCBD5E1),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
