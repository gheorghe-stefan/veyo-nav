package com.veyo.nav.ui

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color
import android.graphics.CornerPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.veyo.nav.domain.model.BorderFlagPlacement
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.BorderCrossingLayout
import com.veyo.nav.domain.model.BorderCrossingOrientation
import com.veyo.nav.domain.model.CorridorTimelineItem
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.TrafficHazardKind
import org.maplibre.android.maps.Style

/**
 * Sculpted smooth rounded glowing 3D arrow cursor matching the approved HUD Proposal B concept.
 * Renders a Gaussian radial cyan glow (or metallic gray with embossed `?` during DR/No-GPS),
 * soft ground drop shadow, beveled 3D underside skirt, dual-faceted cyan gradient top face,
 * subtle center crest, and crisp glowing white-ice rounded rim.
 */
internal fun createAmberWaypointPinBitmap(): Bitmap {
    val size = 128
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val headCy = size * 0.39f
    val r = size * 0.27f
    val tipY = size * 0.88f
    val amber = Color.parseColor("#F59E0B")
    val cream = Color.parseColor("#FEF3C7")

    // Outer neon amber glow
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.RadialGradient(
            cx,
            headCy,
            size * 0.44f,
            intArrayOf(Color.argb(120, 245, 158, 11), Color.argb(30, 245, 158, 11), Color.TRANSPARENT),
            floatArrayOf(0f, 0.65f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
    }
    canvas.drawCircle(cx, headCy, size * 0.44f, glowPaint)

    val pinPath = android.graphics.Path().apply {
        moveTo(cx, tipY)
        cubicTo(cx - r * 0.45f, headCy + r * 1.15f, cx - r, headCy + r * 0.52f, cx - r, headCy)
        arcTo(cx - r, headCy - r, cx + r, headCy + r, 180f, 180f, false)
        cubicTo(cx + r, headCy + r * 0.52f, cx + r * 0.45f, headCy + r * 1.15f, cx, tipY)
        close()
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(232, 21, 36, 58)
    }
    canvas.drawPath(pinPath, fillPaint)
    val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(64, 245, 158, 11)
    }
    canvas.drawPath(pinPath, tintPaint)
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7f
        strokeJoin = Paint.Join.ROUND
        color = amber
    }
    canvas.drawPath(pinPath, strokePaint)

    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = cream
    }
    canvas.drawCircle(cx, headCy, r * 0.34f, dotPaint)
    return bmp
}

internal fun createGlowingCarCursorBitmap(isLostOrDr: Boolean): Bitmap {
    val size = 224
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val cy = 104f
    val cornerFx = CornerPathEffect(14f)

    // Layer 1: Outer radial neon glow halo
    val glowColors = if (isLostOrDr) {
        intArrayOf(
            Color.argb(115, 148, 163, 184),
            Color.argb(40, 100, 116, 139),
            Color.TRANSPARENT,
        )
    } else {
        intArrayOf(
            Color.argb(160, 56, 189, 248),
            Color.argb(60, 14, 165, 233),
            Color.TRANSPARENT,
        )
    }
    canvas.drawCircle(
        cx,
        cy + 4f,
        98f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                cy + 4f,
                98f,
                glowColors,
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        },
    )

    val topPath = Path().apply {
        moveTo(cx, 32f)
        lineTo(cx + 66f, 152f)
        lineTo(cx, 128f)
        lineTo(cx - 66f, 152f)
        close()
    }
    val skirtPath = Path().apply {
        moveTo(cx, 45f)
        lineTo(cx + 66f, 165f)
        lineTo(cx, 141f)
        lineTo(cx - 66f, 165f)
        close()
    }

    // Layer 2: Soft ground drop shadow
    canvas.drawPath(
        skirtPath,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(165, 2, 6, 23)
            style = Paint.Style.FILL
            pathEffect = cornerFx
            maskFilter = BlurMaskFilter(12f, BlurMaskFilter.Blur.NORMAL)
        },
    )

    // Layer 3: Vertical connector between top wings and skirt + beveled 3D underside
    val skirtGrad = if (isLostOrDr) {
        LinearGradient(cx - 66f, 140f, cx + 66f, 168f, intArrayOf(Color.parseColor("#94A3B8"), Color.parseColor("#475569"), Color.parseColor("#1E293B")), null, Shader.TileMode.CLAMP)
    } else {
        LinearGradient(cx - 66f, 140f, cx + 66f, 168f, intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"), Color.parseColor("#1D4ED8")), null, Shader.TileMode.CLAMP)
    }
    val connectorLeft = Path().apply {
        moveTo(cx - 66f, 152f)
        lineTo(cx, 128f)
        lineTo(cx, 141f)
        lineTo(cx - 66f, 165f)
        close()
    }
    val connectorRight = Path().apply {
        moveTo(cx + 66f, 152f)
        lineTo(cx, 128f)
        lineTo(cx, 141f)
        lineTo(cx + 66f, 165f)
        close()
    }
    val skirtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = skirtGrad
        style = Paint.Style.FILL_AND_STROKE
        strokeWidth = 6f
        strokeJoin = Paint.Join.ROUND
        pathEffect = cornerFx
    }
    canvas.drawPath(skirtPath, skirtPaint)
    canvas.drawPath(connectorLeft, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isLostOrDr) Color.parseColor("#64748B") else Color.parseColor("#0EA5E9")
        style = Paint.Style.FILL
    })
    canvas.drawPath(connectorRight, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isLostOrDr) Color.parseColor("#334155") else Color.parseColor("#0369A1")
        style = Paint.Style.FILL
    })

    // Layer 4: Smooth dual-faceted gradient top face clipped to rounded arrow contour
    canvas.save()
    val clipArrow = Path().apply {
        // Slightly expanded rounded path using Paint fill path
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            pathEffect = cornerFx
        }
        fillPaint.getFillPath(topPath, this)
    }
    canvas.clipPath(clipArrow)

    val leftFacet = Path().apply {
        moveTo(cx, 16f)
        lineTo(cx, 145f)
        lineTo(cx - 82f, 168f)
        lineTo(cx - 82f, 16f)
        close()
    }
    val rightFacet = Path().apply {
        moveTo(cx, 16f)
        lineTo(cx + 82f, 16f)
        lineTo(cx + 82f, 168f)
        lineTo(cx, 145f)
        close()
    }
    val leftGrad = if (isLostOrDr) {
        LinearGradient(cx, 32f, cx - 64f, 152f, intArrayOf(Color.parseColor("#E2E8F0"), Color.parseColor("#94A3B8"), Color.parseColor("#64748B")), null, Shader.TileMode.CLAMP)
    } else {
        LinearGradient(cx, 32f, cx - 64f, 152f, intArrayOf(Color.parseColor("#7DD3FC"), Color.parseColor("#38BDF8"), Color.parseColor("#0EA5E9")), null, Shader.TileMode.CLAMP)
    }
    val rightGrad = if (isLostOrDr) {
        LinearGradient(cx, 32f, cx + 64f, 152f, intArrayOf(Color.parseColor("#CBD5E1"), Color.parseColor("#64748B"), Color.parseColor("#334155")), null, Shader.TileMode.CLAMP)
    } else {
        LinearGradient(cx, 32f, cx + 64f, 152f, intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"), Color.parseColor("#1D7ED8")), null, Shader.TileMode.CLAMP)
    }
    canvas.drawPath(leftFacet, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = leftGrad })
    canvas.drawPath(rightFacet, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = rightGrad })

    // Subtle luminous center crest
    canvas.drawLine(
        cx,
        36f,
        cx,
        126f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isLostOrDr) Color.argb(115, 241, 245, 249) else Color.argb(135, 224, 242, 254)
            strokeWidth = 2.6f
            strokeCap = Paint.Cap.ROUND
        },
    )
    canvas.restore()

    // Layer 5: Delicate outer white-cyan bloom + crisp glowing white-ice rounded rim
    canvas.drawPath(
        topPath,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isLostOrDr) Color.argb(95, 226, 232, 240) else Color.argb(125, 186, 230, 253)
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeJoin = Paint.Join.ROUND
            pathEffect = cornerFx
            maskFilter = BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL)
        },
    )
    canvas.drawPath(
        topPath,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isLostOrDr) Color.parseColor("#E2E8F0") else Color.parseColor("#F0F9FF")
            style = Paint.Style.STROKE
            strokeWidth = 6.2f
            strokeJoin = Paint.Join.ROUND
            pathEffect = cornerFx
        },
    )

    // Layer 6: DR / No-GPS embossed `?` badge centered on gray prism
    if (isLostOrDr) {
        val qPaintFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val qPaintStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            style = Paint.Style.STROKE
            strokeWidth = 5.5f
            strokeJoin = Paint.Join.ROUND
        }
        val fm = qPaintFill.fontMetrics
        val baseline = (cy + 8f) - (fm.ascent + fm.descent) / 2f
        canvas.drawText("?", cx, baseline, qPaintStroke)
        canvas.drawText("?", cx, baseline, qPaintFill)
    }

    return bmp
}

/**
 * Upright horseshoe 3D tunnel portal mouth bitmap matching the approved HUD Proposal B concept.
 * Anchored at bottom center so the glowing cyan route line dives straight into the dark arch opening.
 */
internal fun createTunnelPortalArchBitmap(): Bitmap {
    val size = 128
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val bottomY = 114f
    val halfW = 31f
    val archTopY = 48f

    val interiorPath = Path().apply {
        moveTo(cx - halfW, bottomY)
        lineTo(cx - halfW, archTopY + 30f)
        cubicTo(
            cx - halfW,
            archTopY - 12f,
            cx + halfW,
            archTopY - 12f,
            cx + halfW,
            archTopY + 30f,
        )
        lineTo(cx + halfW, bottomY)
        close()
    }
    val archStrokePath = Path().apply {
        moveTo(cx - halfW, bottomY - 2f)
        lineTo(cx - halfW, archTopY + 30f)
        cubicTo(
            cx - halfW,
            archTopY - 12f,
            cx + halfW,
            archTopY - 12f,
            cx + halfW,
            archTopY + 30f,
        )
        lineTo(cx + halfW, bottomY - 2f)
    }

    // Soft dark ambient outer glow
    canvas.drawPath(
        archStrokePath,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, 2, 6, 23)
            style = Paint.Style.STROKE
            strokeWidth = 22f
            strokeCap = Paint.Cap.ROUND
            maskFilter = BlurMaskFilter(10f, BlurMaskFilter.Blur.NORMAL)
        },
    )

    // Deep recessed dark tunnel interior
    canvas.drawPath(
        interiorPath,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx,
                archTopY,
                cx,
                bottomY,
                intArrayOf(Color.parseColor("#090F1D"), Color.parseColor("#1E293B")),
                null,
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.FILL
        },
    )

    // Faint cyan route reflection right at the threshold floor
    canvas.drawCircle(
        cx,
        bottomY - 6f,
        22f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                bottomY - 4f,
                22f,
                intArrayOf(Color.argb(95, 56, 189, 248), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP,
            )
        },
    )

    // Smooth thick silver-slate outer arch rim
    canvas.drawPath(
        archStrokePath,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx,
                archTopY - 6f,
                cx,
                bottomY,
                intArrayOf(Color.parseColor("#CBD5E1"), Color.parseColor("#64748B")),
                null,
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.STROKE
            strokeWidth = 11f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        },
    )

    // Crisp bright lip highlight along upper arch crest
    val topHighlight = Path().apply {
        moveTo(cx - halfW + 1f, archTopY + 26f)
        cubicTo(
            cx - halfW + 1f,
            archTopY - 12f,
            cx + halfW - 1f,
            archTopY - 12f,
            cx + halfW - 1f,
            archTopY + 26f,
        )
    }
    canvas.drawPath(
        topHighlight,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 241, 245, 249)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            strokeCap = Paint.Cap.ROUND
        },
    )

    return bmp
}

internal fun resolveSelectedCorridorIcon(
    style: Style,
    item: CorridorTimelineItem,
    activeRoute: Route?,
    cameraBearingDegrees: Double,
): String = when (item.type) {
    CorridorItemType.FUEL -> IMG_POI_FUEL
    CorridorItemType.PARKING -> IMG_POI_PARKING
    CorridorItemType.TUNNEL -> IMG_EVENT_TUNNEL
    CorridorItemType.TOLL -> IMG_EVENT_TOLL
    CorridorItemType.CAR_TRAIN -> IMG_EVENT_CAR_TRAIN
    CorridorItemType.FERRY -> IMG_EVENT_FERRY
    CorridorItemType.TRAFFIC -> item.hazardKind?.let(::trafficHazardImageId) ?: IMG_TRAFFIC_SEVERE
    CorridorItemType.CLOSED_LANE -> item.hazardKind?.let(::trafficHazardImageId) ?: IMG_TRAFFIC_CLOSED
    CorridorItemType.DIVERSION -> IMG_EVENT_DIVERSION
    CorridorItemType.WAYPOINT -> IMG_EVENT_WAYPOINT
    CorridorItemType.BORDER -> {
        val from = item.fromCountryCode?.uppercase()
        val to = item.toCountryCode?.uppercase()
        if (from != null && to != null) {
            val crossingBearing = if (activeRoute != null && activeRoute.geometry.size >= 2) {
                RouteGeometry.sampleAlongRoute(activeRoute, item.routeDistanceMeters).bearingDegrees
            } else {
                cameraBearingDegrees
            }
            val placement = BorderCrossingOrientation.forMap(
                fromCountryCode = from,
                toCountryCode = to,
                crossingBearingDegrees = crossingBearing,
                cameraBearingDegrees = cameraBearingDegrees,
            )
            ensureBorderBadgeImage(style, placement)
        } else {
            IMG_EVENT_BORDER_GENERIC
        }
    }
}

internal fun iso2ToFlagEmoji(iso2: String): String {
    val upper = iso2.uppercase()
    if (upper.length != 2) return upper
    val first = Character.toChars(0x1F1E6 + (upper[0] - 'A'))
    val second = Character.toChars(0x1F1E6 + (upper[1] - 'A'))
    return String(first) + String(second)
}

/**
 * Builds a single continuous closed teardrop contour with a very subtle rounded tip at the bottom
 * (zero internal chord line, zero clunky triangle).
 */
internal fun buildSeamlessTeardropPath(cx: Float, cy: Float, r: Float, tipDrop: Float): Path {
    val startRad = Math.toRadians(114.0)
    val endRad = Math.toRadians(66.0)
    val startX = cx + (r * kotlin.math.cos(startRad)).toFloat()
    val startY = cy + (r * kotlin.math.sin(startRad)).toFloat()
    val endX = cx + (r * kotlin.math.cos(endRad)).toFloat()
    val endY = cy + (r * kotlin.math.sin(endRad)).toFloat()
    val tipY = cy + r + tipDrop
    return Path().apply {
        moveTo(startX, startY)
        arcTo(RectF(cx - r, cy - r, cx + r, cy + r), 114f, 312f, false)
        cubicTo(endX - 4f, endY + tipDrop * 0.45f, cx + 4.5f, tipY - 2f, cx, tipY)
        cubicTo(cx - 4.5f, tipY - 2f, startX + 4f, startY + tipDrop * 0.45f, startX, startY)
        close()
    }
}

/**
 * Draws the pale translucent accent-tinted smoked-glass backdrop + soft outer neon bloom +
 * crisp luminous neon outline matching Set 3 Minimalist Neon Vector faithfully.
 */
internal fun drawPaleNeonBackdrop(
    canvas: AndroidCanvas,
    path: Path,
    cx: Float,
    cy: Float,
    r: Float,
    accentColor: Int,
) {
    val ar = Color.red(accentColor)
    val ag = Color.green(accentColor)
    val ab = Color.blue(accentColor)
    val centerFill = Color.argb(
        182,
        (26 * 0.70f + ar * 0.30f).toInt().coerceIn(0, 255),
        (43 * 0.70f + ag * 0.30f).toInt().coerceIn(0, 255),
        (69 * 0.70f + ab * 0.30f).toInt().coerceIn(0, 255),
    )
    val edgeFill = Color.argb(
        165,
        (20 * 0.84f + ar * 0.16f).toInt().coerceIn(0, 255),
        (34 * 0.84f + ag * 0.16f).toInt().coerceIn(0, 255),
        (56 * 0.84f + ab * 0.16f).toInt().coerceIn(0, 255),
    )

    canvas.drawPath(
        path,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(135, ar, ag, ab)
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeJoin = Paint.Join.ROUND
            maskFilter = BlurMaskFilter(7.5f, BlurMaskFilter.Blur.NORMAL)
        },
    )
    canvas.drawPath(
        path,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                cy - r * 0.15f,
                r * 1.15f,
                intArrayOf(centerFill, edgeFill),
                null,
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.FILL
        },
    )
    canvas.drawPath(
        path,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            strokeJoin = Paint.Join.ROUND
        },
    )
}

/**
 * Set 3 — Minimalist Neon Vector teardrop target pin for search results, anchored at subtle tip.
 */
internal fun createSearchPinBitmap(): Bitmap {
    val w = 128
    val h = 136
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = w / 2f
    val cy = 60f
    val r = 46f
    val cyan = Color.parseColor("#38BDF8")
    val pinPath = buildSeamlessTeardropPath(cx, cy, r, tipDrop = 10f)
    drawPaleNeonBackdrop(canvas, pinPath, cx, cy, r, cyan)

    canvas.drawCircle(cx, cy, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = cyan
        style = Paint.Style.STROKE
        strokeWidth = 3.4f
    })
    canvas.drawCircle(cx, cy, 6.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E0F2FE")
        style = Paint.Style.FILL
    })
    return bmp
}

internal fun createSavedPlaceBadgeBitmap(): Bitmap {
    val w = 128
    val h = 136
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = w / 2f
    val cy = 60f
    val r = 46f
    val amber = Color.parseColor("#FBBF24")
    val pinPath = buildSeamlessTeardropPath(cx, cy, r, tipDrop = 10f)
    drawPaleNeonBackdrop(canvas, pinPath, cx, cy, r, amber)

    val starPath = Path()
    val starCy = cy + 1.8f
    val outerR = 25f
    val innerR = 11f
    for (i in 0 until 10) {
        val angleRad = Math.toRadians((-90 + i * 36).toDouble())
        val rad = if (i % 2 == 0) outerR else innerR
        val x = cx + (kotlin.math.cos(angleRad) * rad).toFloat()
        val y = starCy + (kotlin.math.sin(angleRad) * rad).toFloat()
        if (i == 0) starPath.moveTo(x, y) else starPath.lineTo(x, y)
    }
    starPath.close()
    canvas.drawPath(starPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = amber
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
        strokeJoin = Paint.Join.ROUND
        pathEffect = CornerPathEffect(3.5f)
    })
    return bmp
}

internal fun createTunnelEventBadgeBitmap(): Bitmap {
    val size = 128
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    val r = 48f
    val accent = Color.parseColor("#CBD5E1")
    val circle = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
    drawPaleNeonBackdrop(canvas, circle, cx, cy, r, accent)

    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val outer = Path().apply {
        moveTo(cx - 24f, cy + 22f)
        lineTo(cx - 24f, cy - 2f)
        cubicTo(cx - 24f, cy - 28f, cx + 24f, cy - 28f, cx + 24f, cy - 2f)
        lineTo(cx + 24f, cy + 22f)
    }
    val inner = Path().apply {
        moveTo(cx - 14f, cy + 22f)
        lineTo(cx - 14f, cy + 2f)
        cubicTo(cx - 14f, cy - 16f, cx + 14f, cy - 16f, cx + 14f, cy + 2f)
        lineTo(cx + 14f, cy + 22f)
    }
    canvas.drawPath(outer, stroke)
    canvas.drawPath(inner, stroke)
    // Crisp horizontal baseline under tunnel arch feet
    canvas.drawLine(cx - 27f, cy + 22f, cx + 27f, cy + 22f, stroke)
    // Converging perspective road lines inside tunnel mouth
    canvas.drawLine(cx - 8f, cy + 22f, cx - 3f, cy + 4f, stroke)
    canvas.drawLine(cx + 8f, cy + 22f, cx + 3f, cy + 4f, stroke)
    return bmp
}

internal fun createBorderFlagBadgeBitmap(placement: BorderFlagPlacement): Bitmap {
    val isHorizontal = placement.layout == BorderCrossingLayout.LEFT_RIGHT
    val w = if (isHorizontal) 186 else 124
    val h = if (isHorizontal) 124 else 186
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val rect = RectF(16f, 16f, w - 16f, h - 16f)
    val cornerR = 46f
    val accent = Color.parseColor("#7DD3FC")
    val pillPath = Path().apply {
        addRoundRect(rect, cornerR, cornerR, Path.Direction.CW)
    }
    drawPaleNeonBackdrop(canvas, pillPath, w / 2f, h / 2f, cornerR, accent)

    val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(145, 148, 163, 184)
        strokeWidth = 2.4f
    }
    val flagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 35f
        textAlign = Paint.Align.CENTER
    }
    val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        textSize = 19f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    if (isHorizontal) {
        canvas.drawLine(w / 2f, 28f, w / 2f, h - 28f, dividerPaint)
        canvas.drawText(iso2ToFlagEmoji(placement.firstCountryCode), w * 0.31f, h * 0.49f, flagPaint)
        canvas.drawText(placement.firstCountryCode, w * 0.31f, h * 0.72f, codePaint)
        canvas.drawText(iso2ToFlagEmoji(placement.secondCountryCode), w * 0.69f, h * 0.49f, flagPaint)
        canvas.drawText(placement.secondCountryCode, w * 0.69f, h * 0.72f, codePaint)
    } else {
        canvas.drawLine(28f, h / 2f, w - 28f, h / 2f, dividerPaint)
        canvas.drawText(iso2ToFlagEmoji(placement.firstCountryCode), w / 2f, h * 0.30f, flagPaint)
        canvas.drawText(placement.firstCountryCode, w / 2f, h * 0.43f, codePaint)
        canvas.drawText(iso2ToFlagEmoji(placement.secondCountryCode), w / 2f, h * 0.70f, flagPaint)
        canvas.drawText(placement.secondCountryCode, w / 2f, h * 0.83f, codePaint)
    }
    return bmp
}

internal fun createSimpleEventCircleBitmap(accentHex: String, glyph: String): Bitmap {
    val size = 128
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    val r = 48f
    val accent = Color.parseColor(accentHex)
    val circle = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
    drawPaleNeonBackdrop(canvas, circle, cx, cy, r, accent)

    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    when (glyph) {
        "€" -> {
            // Pure geometric monoline Euro symbol mathematically centered inside concentric inner ring
            canvas.drawCircle(cx, cy, 30f, Paint(stroke).apply { strokeWidth = 2.6f })
            val euroCx = cx + 2.5f
            val er = 16.5f
            val oval = RectF(euroCx - er, cy - er, euroCx + er, cy + er)
            canvas.drawArc(oval, 46f, 268f, false, stroke)
            canvas.drawLine(cx - 17.5f, cy - 4.2f, cx + 6.5f, cy - 4.2f, stroke)
            canvas.drawLine(cx - 17.5f, cy + 4.2f, cx + 3.5f, cy + 4.2f, stroke)
        }
        "TRAIN" -> {
            // Streamlined side-profile car-train shuttle with cab windshield, windows, stripe & rail
            val body = Path().apply {
                moveTo(cx - 28f, cy + 7f)
                lineTo(cx - 28f, cy - 11f)
                quadTo(cx - 28f, cy - 16f, cx - 22f, cy - 16f)
                lineTo(cx + 8f, cy - 16f)
                quadTo(cx + 16f, cy - 16f, cx + 21f, cy - 9f)
                lineTo(cx + 29f, cy + 1f)
                quadTo(cx + 31f, cy + 7f, cx + 24f, cy + 7f)
                close()
            }
            canvas.drawPath(body, stroke)
            val thin = Paint(stroke).apply { strokeWidth = 2.5f }
            canvas.drawRoundRect(RectF(cx - 22f, cy - 11f, cx - 11f, cy - 3f), 1.8f, 1.8f, thin)
            canvas.drawRoundRect(RectF(cx - 7f, cy - 11f, cx + 4f, cy - 3f), 1.8f, 1.8f, thin)
            val cab = Path().apply {
                moveTo(cx + 8f, cy - 11f)
                lineTo(cx + 15f, cy - 11f)
                lineTo(cx + 21f, cy - 3f)
                lineTo(cx + 8f, cy - 3f)
                close()
            }
            canvas.drawPath(cab, thin)
            canvas.drawLine(cx - 27f, cy + 1.5f, cx + 27f, cy + 1.5f, thin)
            canvas.drawLine(cx - 31f, cy + 14.5f, cx + 31f, cy + 14.5f, stroke)
            canvas.drawCircle(cx - 16f, cy + 11f, 2.6f, thin)
            canvas.drawCircle(cx + 14f, cy + 11f, 2.6f, thin)
        }
        else -> {
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                textSize = 48f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val fm = tp.fontMetrics
            canvas.drawText(glyph, cx, cy - (fm.ascent + fm.descent) / 2f, tp)
        }
    }
    return bmp
}

/**
 * Crisp white directional arrowhead pointing UP (0° north) with subtle dark halo outline,
 * rotated by MapLibre to match the exact outgoing road bearing of the upcoming turn.
 */
internal fun createTurnArrowHeadBitmap(): Bitmap {
    val size = 64
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f

    val head = Path().apply {
        moveTo(cx, 6f)
        lineTo(size - 10f, size - 14f)
        lineTo(cx, size - 24f)
        lineTo(10f, size - 14f)
        close()
    }
    val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeJoin = Paint.Join.ROUND
    }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawPath(head, outline)
    canvas.drawPath(head, fill)
    return bmp
}

/**
 * Draws a sharp forward-pointing chevron (`>`) aligned along MapLibre's line-placement direction
 * (pointing right along +X = forward along LineString vertices) for TomTom-style traffic flow.
 */
internal fun createFlowChevronBitmap(phaseOffsetPx: Float, alpha: Int): Bitmap {
    val w = 36
    val h = 24
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cy = h / 2f
    val cx = w / 2f + phaseOffsetPx

    val darkUnderlay = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb((alpha * 0.85f).toInt(), 127, 29, 29)
        style = Paint.Style.STROKE
        strokeWidth = 6.5f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val brightChevron = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(alpha, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val path = Path().apply {
        moveTo(cx - 5.5f, cy - 6.5f)
        lineTo(cx + 3.5f, cy)
        lineTo(cx - 5.5f, cy + 6.5f)
    }
    canvas.drawPath(path, darkUnderlay)
    canvas.drawPath(path, brightChevron)
    return bmp
}

internal fun createHazardBadgeBitmap(kind: TrafficHazardKind): Bitmap {
    val size = 116
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    val r = 44f
    val accent = Color.parseColor(kind.accentHex)
    val circle = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
    drawPaleNeonBackdrop(canvas, circle, cx, cy, r, accent)

    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.STROKE
        strokeWidth = 3.6f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val thin = Paint(stroke).apply { strokeWidth = 2.8f }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.FILL
    }

    when (kind) {
        TrafficHazardKind.ROAD_CLOSED -> {
            canvas.drawRoundRect(RectF(cx - 21f, cy - 5.5f, cx + 21f, cy + 5.5f), 4f, 4f, stroke)
        }
        TrafficHazardKind.LANE_CLOSED -> {
            // European 2-lane closure: straight left lane, dashed divider, right lane merging left + X
            canvas.drawLine(cx - 14f, cy - 22f, cx - 14f, cy + 22f, stroke)
            canvas.drawLine(cx, cy - 20f, cx, cy - 11f, thin)
            canvas.drawLine(cx, cy - 4f, cx, cy + 5f, thin)
            canvas.drawLine(cx, cy + 12f, cx, cy + 21f, thin)
            val rightLane = Path().apply {
                moveTo(cx + 14f, cy + 22f)
                lineTo(cx + 14f, cy + 6f)
                quadTo(cx + 14f, cy - 3f, cx + 2f, cy - 9f)
            }
            canvas.drawPath(rightLane, stroke)
            // Small crisp X marking the closed right lane
            canvas.drawLine(cx + 8f, cy - 21f, cx + 20f, cy - 9f, stroke)
            canvas.drawLine(cx + 20f, cy - 21f, cx + 8f, cy - 9f, stroke)
        }
        TrafficHazardKind.ROADWORKS -> {
            // Striped traffic cone
            val cone = Path().apply {
                moveTo(cx - 5f, cy - 21f)
                lineTo(cx + 5f, cy - 21f)
                lineTo(cx + 16f, cy + 18f)
                lineTo(cx - 16f, cy + 18f)
                close()
            }
            canvas.drawPath(cone, stroke)
            canvas.drawLine(cx - 22f, cy + 18f, cx + 22f, cy + 18f, stroke)
            canvas.drawLine(cx - 8f, cy - 8f, cx + 8f, cy - 8f, thin)
            canvas.drawLine(cx - 11f, cy + 3f, cx + 11f, cy + 3f, thin)
        }
        TrafficHazardKind.HEAVY_TRAFFIC,
        TrafficHazardKind.MODERATE_TRAFFIC,
        TrafficHazardKind.LIGHT_TRAFFIC,
        -> {
            // Stacked 2-car queue
            val backCar = Path().apply {
                moveTo(cx - 12f, cy - 11f)
                lineTo(cx - 6f, cy - 20f)
                lineTo(cx + 14f, cy - 20f)
                lineTo(cx + 20f, cy - 11f)
                lineTo(cx + 23f, cy - 11f)
                lineTo(cx + 23f, cy - 2f)
            }
            canvas.drawPath(backCar, thin)
            canvas.drawLine(cx - 10f, cy - 11f, cx + 19f, cy - 11f, thin)
            val frontCar = Path().apply {
                moveTo(cx - 20f, cy + 4f)
                lineTo(cx - 13f, cy - 5f)
                lineTo(cx + 7f, cy - 5f)
                lineTo(cx + 14f, cy + 4f)
                lineTo(cx + 19f, cy + 4f)
                lineTo(cx + 19f, cy + 16f)
                lineTo(cx - 24f, cy + 16f)
                lineTo(cx - 24f, cy + 4f)
                close()
            }
            canvas.drawPath(frontCar, stroke)
            canvas.drawLine(cx - 19f, cy + 4f, cx + 13f, cy + 4f, thin)
            canvas.drawCircle(cx - 14f, cy + 17f, 3.8f, stroke)
            canvas.drawCircle(cx + 8f, cy + 17f, 3.8f, stroke)
        }
        TrafficHazardKind.ACCIDENT,
        TrafficHazardKind.DANGEROUS_CONDITIONS,
        -> {
            val tri = Path().apply {
                moveTo(cx, cy - 23f)
                lineTo(cx + 24f, cy + 17f)
                lineTo(cx - 24f, cy + 17f)
                close()
            }
            canvas.drawPath(tri, Paint(stroke).apply { pathEffect = CornerPathEffect(4f) })
            canvas.drawLine(cx, cy - 8f, cx, cy + 5f, stroke)
            canvas.drawCircle(cx, cy + 11.5f, 2.8f, fill)
        }
        TrafficHazardKind.ICE_SNOW -> {
            // 6-branch geometric snowflake
            val armR = 23f
            val branchR = 13f
            val twigLen = 6.5f
            for (i in 0 until 6) {
                val angle = Math.toRadians((i * 60).toDouble())
                val cos = kotlin.math.cos(angle).toFloat()
                val sin = kotlin.math.sin(angle).toFloat()
                canvas.drawLine(cx, cy, cx + cos * armR, cy + sin * armR, thin)
                val bx = cx + cos * branchR
                val by = cy + sin * branchR
                val a1 = Math.toRadians((i * 60 + 48).toDouble())
                val a2 = Math.toRadians((i * 60 - 48).toDouble())
                canvas.drawLine(bx, by, bx + kotlin.math.cos(a1).toFloat() * twigLen, by + kotlin.math.sin(a1).toFloat() * twigLen, thin)
                canvas.drawLine(bx, by, bx + kotlin.math.cos(a2).toFloat() * twigLen, by + kotlin.math.sin(a2).toFloat() * twigLen, thin)
            }
        }
        TrafficHazardKind.RAIN_FLOOD -> {
            val cloud = Path().apply {
                moveTo(cx - 16f, cy + 2f)
                quadTo(cx - 25f, cy + 2f, cx - 23f, cy - 8f)
                quadTo(cx - 20f, cy - 16f, cx - 10f, cy - 15f)
                quadTo(cx - 3f, cy - 26f, cx + 10f, cy - 17f)
                quadTo(cx + 22f, cy - 16f, cx + 22f, cy - 6f)
                quadTo(cx + 23f, cy + 2f, cx + 14f, cy + 2f)
                close()
            }
            canvas.drawPath(cloud, stroke)
            canvas.drawLine(cx - 12f, cy + 10f, cx - 16f, cy + 21f, thin)
            canvas.drawLine(cx + 1f, cy + 10f, cx - 3f, cy + 21f, thin)
            canvas.drawLine(cx + 14f, cy + 10f, cx + 10f, cy + 21f, thin)
        }
        TrafficHazardKind.FOG -> {
            for (dy in listOf(-12f, 0f, 12f)) {
                val fog = Path().apply {
                    moveTo(cx - 22f, cy + dy)
                    cubicTo(cx - 10f, cy + dy - 5f, cx + 10f, cy + dy + 5f, cx + 22f, cy + dy)
                }
                canvas.drawPath(fog, stroke)
            }
        }
        TrafficHazardKind.WIND -> {
            val g1 = Path().apply {
                moveTo(cx - 23f, cy - 5f)
                lineTo(cx + 9f, cy - 5f)
                cubicTo(cx + 21f, cy - 5f, cx + 22f, cy - 20f, cx + 11f, cy - 19f)
            }
            val g2 = Path().apply {
                moveTo(cx - 19f, cy + 6f)
                lineTo(cx + 12f, cy + 6f)
                cubicTo(cx + 24f, cy + 6f, cx + 23f, cy + 20f, cx + 12f, cy + 19f)
            }
            canvas.drawPath(g1, stroke)
            canvas.drawPath(g2, stroke)
        }
    }
    return bmp
}

internal fun createPoiBadgeBitmap(accentHex: String, category: PoiCategory): Bitmap {
    val w = 128
    val h = 136
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = w / 2f
    val cy = 60f
    val r = 46f
    val accent = Color.parseColor(accentHex)

    val pinPath = buildSeamlessTeardropPath(cx, cy, r, tipDrop = 10f)
    drawPaleNeonBackdrop(canvas, pinPath, cx, cy, r, accent)

    val fgStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val fgFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.FILL
    }

    when (category) {
        PoiCategory.PARKING -> {
            // Pure analytical geometric hollow double-outlined P (zero font artifacts)
            val xL = cx - 18f
            val yT = cy - 23f
            val yB = cy + 23f
            val stemW = 10.5f
            val stemR = xL + stemW
            val yMid = cy + 5f
            val outerR = (yMid - yT) / 2f // 14f
            val arcCx = cx + 4.5f
            val outerP = Path().apply {
                moveTo(xL, yB)
                lineTo(xL, yT)
                lineTo(arcCx, yT)
                arcTo(RectF(arcCx - outerR, yT, arcCx + outerR, yMid), -90f, 180f, false)
                lineTo(stemR, yMid)
                lineTo(stemR, yB)
                close()
            }
            val inset = 8.0f
            val inT = yT + inset
            val inB = yMid - inset
            val inR = (inB - inT) / 2f // 6f
            val innerD = Path().apply {
                moveTo(stemR, inB)
                lineTo(stemR, inT)
                lineTo(arcCx, inT)
                arcTo(RectF(arcCx - inR, inT, arcCx + inR, inB), -90f, 180f, false)
                close()
            }
            val pPaint = Paint(fgStroke).apply {
                strokeWidth = 3.0f
                pathEffect = CornerPathEffect(2.0f)
            }
            canvas.drawPath(outerP, pPaint)
            canvas.drawPath(innerD, pPaint)
        }

        PoiCategory.FUEL -> {
            canvas.drawRoundRect(RectF(cx - 19f, cy - 22f, cx + 6f, cy + 23f), 4f, 4f, fgStroke)
            canvas.drawLine(cx - 24f, cy + 23f, cx + 11f, cy + 23f, fgStroke)
            canvas.drawRoundRect(RectF(cx - 13f, cy - 16f, cx, cy - 4f), 2f, 2f, fgStroke)
            val hose = Path().apply {
                moveTo(cx + 6f, cy - 8f)
                lineTo(cx + 17f, cy - 8f)
                lineTo(cx + 17f, cy + 14f)
                quadTo(cx + 17f, cy + 19f, cx + 12f, cy + 19f)
                lineTo(cx + 6f, cy + 19f)
            }
            canvas.drawPath(hose, fgStroke)
            canvas.drawLine(cx + 13f, cy - 18f, cx + 22f, cy - 11f, fgStroke)
        }

        PoiCategory.REST_AREA -> {
            // Left: Single continuous stepped 3-tier pine silhouette (no internal crossing lines)
            val tx = cx - 15f
            val pine = Path().apply {
                moveTo(tx, cy - 24f)
                lineTo(tx + 9f, cy - 11f)
                lineTo(tx + 4.5f, cy - 11f)
                lineTo(tx + 12f, cy + 1f)
                lineTo(tx + 6.5f, cy + 1f)
                lineTo(tx + 14.5f, cy + 13f)
                lineTo(tx - 14.5f, cy + 13f)
                lineTo(tx - 6.5f, cy + 1f)
                lineTo(tx - 12f, cy + 1f)
                lineTo(tx - 4.5f, cy - 11f)
                lineTo(tx - 9f, cy - 11f)
                close()
            }
            canvas.drawPath(pine, fgStroke)
            canvas.drawLine(tx, cy + 13f, tx, cy + 22f, fgStroke)
            // Right: Clean park bench (2 backrest slats + seat + legs)
            canvas.drawLine(cx + 4f, cy + 1f, cx + 25f, cy + 1f, fgStroke)
            canvas.drawLine(cx + 4f, cy + 7f, cx + 25f, cy + 7f, fgStroke)
            canvas.drawLine(cx + 2f, cy + 13f, cx + 27f, cy + 13f, fgStroke)
            canvas.drawLine(cx + 6f, cy + 1f, cx + 6f, cy + 22f, fgStroke)
            canvas.drawLine(cx + 23f, cy + 1f, cx + 23f, cy + 22f, fgStroke)
        }

        PoiCategory.RESTAURANT -> {
            // Sleek thin outlined silhouettes: 3-tine fork (left) + curved dining knife (right)
            val cStroke = Paint(fgStroke).apply { strokeWidth = 2.6f }
            val fork = Path().apply {
                moveTo(cx - 19f, cy - 22f)
                lineTo(cx - 19f, cy - 7f)
                quadTo(cx - 19f, cy - 2f, cx - 14.5f, cy - 1.5f)
                lineTo(cx - 14.5f, cy + 21f)
                quadTo(cx - 14.5f, cy + 23.5f, cx - 12f, cy + 23.5f)
                quadTo(cx - 9.5f, cy + 23.5f, cx - 9.5f, cy + 21f)
                lineTo(cx - 9.5f, cy - 1.5f)
                quadTo(cx - 5f, cy - 2f, cx - 5f, cy - 7f)
                lineTo(cx - 5f, cy - 22f)
            }
            canvas.drawPath(fork, cStroke)
            canvas.drawLine(cx - 14.3f, cy - 22f, cx - 14.3f, cy - 10f, cStroke)
            canvas.drawLine(cx - 9.7f, cy - 22f, cx - 9.7f, cy - 10f, cStroke)
            val knife = Path().apply {
                moveTo(cx + 9.5f, cy + 21f)
                lineTo(cx + 9.5f, cy - 22f)
                quadTo(cx + 20f, cy - 14f, cx + 19f, cy - 3f)
                quadTo(cx + 18.5f, cy + 1f, cx + 14.5f, cy + 1.5f)
                lineTo(cx + 14.5f, cy + 21f)
                quadTo(cx + 14.5f, cy + 23.5f, cx + 12f, cy + 23.5f)
                quadTo(cx + 9.5f, cy + 23.5f, cx + 9.5f, cy + 21f)
                close()
            }
            canvas.drawPath(knife, cStroke)
        }

        PoiCategory.CAMPING -> {
            // Left: A-frame tent with crossed apex poles & clean open doorway triangle
            val tent = Path().apply {
                moveTo(cx - 8f, cy - 18f)
                lineTo(cx + 12f, cy + 18f)
                lineTo(cx - 28f, cy + 18f)
                close()
            }
            val door = Path().apply {
                moveTo(cx - 15f, cy + 18f)
                lineTo(cx - 8f, cy + 2f)
                lineTo(cx - 1f, cy + 18f)
            }
            canvas.drawPath(tent, fgStroke)
            canvas.drawPath(door, fgStroke)
            canvas.drawLine(cx - 12f, cy - 24f, cx - 4f, cy - 14f, fgStroke)
            canvas.drawLine(cx - 4f, cy - 24f, cx - 12f, cy - 14f, fgStroke)
            // Right: Outlined campfire flame & crossed logs
            val flame = Path().apply {
                moveTo(cx + 20f, cy - 10f)
                quadTo(cx + 28f, cy + 1f, cx + 20f, cy + 8f)
                quadTo(cx + 12f, cy + 1f, cx + 20f, cy - 10f)
                close()
            }
            canvas.drawPath(flame, fgStroke)
            canvas.drawLine(cx + 14f, cy + 15f, cx + 26f, cy + 19f, fgStroke)
            canvas.drawLine(cx + 26f, cy + 15f, cx + 14f, cy + 19f, fgStroke)
        }

        PoiCategory.EV_CHARGING -> {
            val bolt = Path().apply {
                moveTo(cx + 5f, cy - 25f)
                lineTo(cx - 15f, cy + 2f)
                lineTo(cx - 1f, cy + 2f)
                lineTo(cx - 6f, cy + 25f)
                lineTo(cx + 15f, cy - 2f)
                lineTo(cx + 1f, cy - 2f)
                close()
            }
            canvas.drawPath(bolt, fgStroke)
        }

        PoiCategory.CITY_CENTER -> {
            canvas.drawRect(cx - 22f, cy - 2f, cx - 10f, cy + 20f, fgStroke)
            canvas.drawRect(cx - 7f, cy - 21f, cx + 7f, cy + 20f, fgStroke)
            canvas.drawRect(cx + 10f, cy - 10f, cx + 22f, cy + 20f, fgStroke)
            canvas.drawCircle(cx, cy - 12f, 2f, fgFill)
            canvas.drawCircle(cx, cy - 3f, 2f, fgFill)
        }
    }

    return bmp
}
