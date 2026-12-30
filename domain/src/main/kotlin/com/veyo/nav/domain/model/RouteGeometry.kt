package com.veyo.nav.domain.model

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Result of sampling a route polyline at distance [distanceFromStartMeters] (`s`).
 */
data class SampledRoutePoint(
    val location: GeoPoint,
    val bearingDegrees: Double,
    val distanceFromStartMeters: Double,
    val activeStep: RouteStep?,
)

/**
 * Result of projecting an arbitrary [GeoPoint] onto the closest point on a [Route] polyline.
 */
data class RouteProjection(
    val snappedLocation: GeoPoint,
    val alongTrackMeters: Double,
    val crossTrackMeters: Double,
    val segmentBearingDegrees: Double,
)

/**
 * Road-hugging turn-by-turn arrow geometry rendered directly on top of the active route at the
 * upcoming maneuver junction (crisp white curved path + directional arrowhead tip).
 */
data class ManeuverArrowOverlay(
    val points: List<GeoPoint>,
    val tipLocation: GeoPoint,
    val tipBearingDegrees: Double,
    val maneuver: ManeuverType,
    val distanceAheadMeters: Double,
)

/**
 * Local bypass window where a proposed detour route diverges around an incident and first rejoins
 * the active route — used both for tight camera framing and accurate "Detour" badge placement.
 */
data class DetourBypassWindow(
    val detourRejoinDistanceMeters: Double,
    val originalRejoinDistanceMeters: Double,
    val peakDivergencePoint: GeoPoint,
    val peakCrossTrackMeters: Double,
)

/**
 * Zoom-adaptive rendering Level-of-Detail tier for route polylines.
 * Turn-by-turn snapping and maneuver arrows always use full-precision `route.geometry`.
 */
enum class RouteLodTier(val toleranceMeters: Double) {
    OVERVIEW(220.0), // Europe / multi-country overview (zoom < 9.5)
    REGIONAL(35.0),  // Regional corridor (zoom 9.5 .. < 13.0)
    STREET(0.0),     // Full street precision (zoom >= 13.0)
}

/**
 * Pure geodesic utilities for paved-road route polylines (WGS84 spherical approximation).
 * Uses a lightweight cached chunked bounding-box + cumulative-distance index per polyline so
 * long European routes (1,800+ km, 35,000+ vertices) run in sub-millisecond time with zero GC churn.
 */
object RouteGeometry {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val METERS_PER_DEGREE_LAT = 111_320.0
    private const val CHUNK_SIZE = 64
    private const val MAX_CACHED_ROUTES = 12

    private class RouteIndex(geometry: List<GeoPoint>) {
        val size: Int = geometry.size
        val lats = DoubleArray(size)
        val lons = DoubleArray(size)
        val cumDistMeters = DoubleArray(size)
        val segCount: Int = (size - 1).coerceAtLeast(0)
        val chunkCount: Int = if (segCount == 0) 0 else (segCount + CHUNK_SIZE - 1) / CHUNK_SIZE
        val chunkMinLat = DoubleArray(chunkCount)
        val chunkMaxLat = DoubleArray(chunkCount)
        val chunkMinLon = DoubleArray(chunkCount)
        val chunkMaxLon = DoubleArray(chunkCount)

        @Volatile
        var overviewGeometry: List<GeoPoint>? = null

        @Volatile
        var regionalGeometry: List<GeoPoint>? = null

        init {
            if (size > 0) {
                lats[0] = geometry[0].latitude
                lons[0] = geometry[0].longitude
                cumDistMeters[0] = 0.0
                for (i in 1 until size) {
                    val p = geometry[i]
                    lats[i] = p.latitude
                    lons[i] = p.longitude
                    cumDistMeters[i] = cumDistMeters[i - 1] + distanceMeters(geometry[i - 1], p)
                }
                for (c in 0 until chunkCount) {
                    val startSeg = c * CHUNK_SIZE
                    val endSegExclusive = (startSeg + CHUNK_SIZE).coerceAtMost(segCount)
                    var minLat = Double.POSITIVE_INFINITY
                    var maxLat = Double.NEGATIVE_INFINITY
                    var minLon = Double.POSITIVE_INFINITY
                    var maxLon = Double.NEGATIVE_INFINITY
                    for (i in startSeg..endSegExclusive) {
                        val lat = lats[i]
                        val lon = lons[i]
                        if (lat < minLat) minLat = lat
                        if (lat > maxLat) maxLat = lat
                        if (lon < minLon) minLon = lon
                        if (lon > maxLon) maxLon = lon
                    }
                    chunkMinLat[c] = minLat
                    chunkMaxLat[c] = maxLat
                    chunkMinLon[c] = minLon
                    chunkMaxLon[c] = maxLon
                }
            }
        }
    }

    private class IdentityKey(val ref: List<GeoPoint>) {
        override fun equals(other: Any?): Boolean = other is IdentityKey && other.ref === ref
        override fun hashCode(): Int = System.identityHashCode(ref)
    }

    private val indexCacheLock = Any()
    private val indexCache = object : LinkedHashMap<IdentityKey, RouteIndex>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<IdentityKey, RouteIndex>?): Boolean =
            size > MAX_CACHED_ROUTES
    }

    private fun indexFor(geometry: List<GeoPoint>): RouteIndex {
        val key = IdentityKey(geometry)
        synchronized(indexCacheLock) {
            indexCache[key]?.let { return it }
        }
        val built = RouteIndex(geometry)
        synchronized(indexCacheLock) {
            indexCache[key] = built
        }
        return built
    }

    fun offsetPointMeters(origin: GeoPoint, northMeters: Double, eastMeters: Double): GeoPoint {
        val dLat = northMeters / METERS_PER_DEGREE_LAT
        val cosLat = cos(Math.toRadians(origin.latitude)).coerceAtLeast(1e-6)
        val dLon = eastMeters / (METERS_PER_DEGREE_LAT * cosLat)
        return GeoPoint(
            latitude = (origin.latitude + dLat).coerceIn(-90.0, 90.0),
            longitude = (origin.longitude + dLon).coerceIn(-180.0, 180.0),
        )
    }

    fun forwardProjectMeters(
        origin: GeoPoint,
        bearingDegrees: Double,
        distanceMeters: Double,
    ): GeoPoint {
        val rad = Math.toRadians(bearingDegrees)
        return offsetPointMeters(
            origin = origin,
            northMeters = cos(rad) * distanceMeters,
            eastMeters = sin(rad) * distanceMeters,
        )
    }

    /**
     * Windowed + heading-weighted map matching around [hintAlongTrackMeters].
     * Prevents snap-jumps on self-intersecting cloverleafs, service loops (e.g. Heidiland),
     * and tight Alpine hairpins where opposite-direction legs run close together.
     * Falls back to global [projectOntoRoute] if no local candidate sits within 60 m.
     */
    fun projectOntoRouteWindowed(
        route: Route,
        point: GeoPoint,
        hintAlongTrackMeters: Double,
        vehicleBearingDegrees: Double? = null,
        searchBackwardMeters: Double = 40.0,
        searchForwardMeters: Double = 220.0,
        maxHeadingPenaltyMeters: Double = 35.0,
    ): RouteProjection {
        val geometry = route.geometry
        require(geometry.isNotEmpty()) { "Route geometry must not be empty" }
        if (geometry.size == 1) {
            return projectOntoRoute(route, point)
        }

        val index = indexFor(geometry)
        val pLat = point.latitude
        val pLon = point.longitude
        val cosRefLat = cos(Math.toRadians(pLat)).coerceAtLeast(1e-6)
        val lonScale = METERS_PER_DEGREE_LAT * cosRefLat
        val winStart = (hintAlongTrackMeters - searchBackwardMeters).coerceAtLeast(0.0)
        val winEnd = (hintAlongTrackMeters + searchForwardMeters).coerceAtLeast(winStart)

        var bestSegIdx = -1
        var bestT = 0.0
        var bestScore = Double.POSITIVE_INFINITY
        var bestCrossTrack = Double.POSITIVE_INFINITY

        for (i in 0 until index.segCount) {
            val segStartDist = index.cumDistMeters[i]
            val segEndDist = index.cumDistMeters[i + 1]
            if (segEndDist < winStart || segStartDist > winEnd) continue

            val ax = (index.lons[i] - pLon) * lonScale
            val ay = (index.lats[i] - pLat) * METERS_PER_DEGREE_LAT
            val bx = (index.lons[i + 1] - pLon) * lonScale
            val by = (index.lats[i + 1] - pLat) * METERS_PER_DEGREE_LAT

            val dx = bx - ax
            val dy = by - ay
            val lenSq = dx * dx + dy * dy
            val t = if (lenSq <= 1e-9) 0.0 else (-(ax * dx + ay * dy) / lenSq).coerceIn(0.0, 1.0)
            val px = ax + dx * t
            val py = ay + dy * t
            val crossTrack = sqrt(px * px + py * py)

            val headingPenalty = if (vehicleBearingDegrees != null) {
                val segBearing = bearingDegrees(geometry[i], geometry[i + 1])
                val diffDeg = kotlin.math.abs(((segBearing - vehicleBearingDegrees + 540.0) % 360.0) - 180.0)
                (diffDeg / 180.0) * maxHeadingPenaltyMeters + if (diffDeg > 90.0) 25.0 else 0.0
            } else {
                0.0
            }

            val score = crossTrack + headingPenalty
            if (score < bestScore) {
                bestScore = score
                bestSegIdx = i
                bestT = t
                bestCrossTrack = crossTrack
            }
        }

        if (bestSegIdx >= 0 && bestCrossTrack <= 60.0) {
            val a = geometry[bestSegIdx]
            val b = geometry[bestSegIdx + 1]
            val segLen = index.cumDistMeters[bestSegIdx + 1] - index.cumDistMeters[bestSegIdx]
            val snapped = GeoPoint(
                latitude = a.latitude + (b.latitude - a.latitude) * bestT,
                longitude = a.longitude + (b.longitude - a.longitude) * bestT,
            )
            return RouteProjection(
                snappedLocation = snapped,
                alongTrackMeters = index.cumDistMeters[bestSegIdx] + segLen * bestT,
                crossTrackMeters = distanceMeters(point, snapped),
                segmentBearingDegrees = bearingDegrees(a, b),
            )
        }

        return projectOntoRoute(route, point)
    }

    fun projectOntoRoute(route: Route, point: GeoPoint): RouteProjection {
        val geometry = route.geometry
        require(geometry.isNotEmpty()) { "Route geometry must not be empty" }
        if (geometry.size == 1) {
            val only = geometry.first()
            return RouteProjection(
                snappedLocation = only,
                alongTrackMeters = 0.0,
                crossTrackMeters = distanceMeters(only, point),
                segmentBearingDegrees = 0.0,
            )
        }

        val index = indexFor(geometry)
        val pLat = point.latitude
        val pLon = point.longitude
        val cosRefLat = cos(Math.toRadians(pLat)).coerceAtLeast(1e-6)
        val lonScale = METERS_PER_DEGREE_LAT * cosRefLat

        var bestSegIdx = 0
        var bestT = 0.0
        var bestPlanarDistSq = Double.POSITIVE_INFINITY

        fun chunkDistSq(c: Int): Double {
            val clLat = pLat.coerceIn(index.chunkMinLat[c], index.chunkMaxLat[c])
            val clLon = pLon.coerceIn(index.chunkMinLon[c], index.chunkMaxLon[c])
            val dLatM = (clLat - pLat) * METERS_PER_DEGREE_LAT
            val dLonM = (clLon - pLon) * lonScale
            return dLatM * dLatM + dLonM * dLonM
        }

        fun scanChunk(c: Int) {
            val startSeg = c * CHUNK_SIZE
            val endSegExclusive = (startSeg + CHUNK_SIZE).coerceAtMost(index.segCount)
            for (i in startSeg until endSegExclusive) {
                val ax = (index.lons[i] - pLon) * lonScale
                val ay = (index.lats[i] - pLat) * METERS_PER_DEGREE_LAT
                val bx = (index.lons[i + 1] - pLon) * lonScale
                val by = (index.lats[i + 1] - pLat) * METERS_PER_DEGREE_LAT

                val dx = bx - ax
                val dy = by - ay
                val lenSq = dx * dx + dy * dy
                val t = if (lenSq <= 1e-9) 0.0 else (-(ax * dx + ay * dy) / lenSq).coerceIn(0.0, 1.0)
                val px = ax + dx * t
                val py = ay + dy * t
                val distSq = px * px + py * py
                if (distSq < bestPlanarDistSq) {
                    bestPlanarDistSq = distSq
                    bestSegIdx = i
                    bestT = t
                }
            }
        }

        // Seed tight upper bound from the closest chunk bounding box first
        var closestChunk = 0
        var minBoxDistSq = Double.POSITIVE_INFINITY
        for (c in 0 until index.chunkCount) {
            val dSq = chunkDistSq(c)
            if (dSq < minBoxDistSq) {
                minBoxDistSq = dSq
                closestChunk = c
            }
        }
        scanChunk(closestChunk)

        // Prune all chunks whose lower-bound BBox distance exceeds our best found hit
        for (c in 0 until index.chunkCount) {
            if (c == closestChunk) continue
            if (chunkDistSq(c) < bestPlanarDistSq) {
                scanChunk(c)
            }
        }

        val a = geometry[bestSegIdx]
        val b = geometry[bestSegIdx + 1]
        val segLen = index.cumDistMeters[bestSegIdx + 1] - index.cumDistMeters[bestSegIdx]
        val snapped = GeoPoint(
            latitude = a.latitude + (b.latitude - a.latitude) * bestT,
            longitude = a.longitude + (b.longitude - a.longitude) * bestT,
        )
        return RouteProjection(
            snappedLocation = snapped,
            alongTrackMeters = index.cumDistMeters[bestSegIdx] + segLen * bestT,
            crossTrackMeters = distanceMeters(point, snapped),
            segmentBearingDegrees = bearingDegrees(a, b),
        )
    }

    fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val sinHalfLat = sin(dLat / 2.0)
        val sinHalfLon = sin(dLon / 2.0)
        val h = sinHalfLat * sinHalfLat + cos(lat1) * cos(lat2) * sinHalfLon * sinHalfLon
        return 2.0 * EARTH_RADIUS_METERS * atan2(sqrt(h), sqrt((1.0 - h).coerceAtLeast(0.0)))
    }

    fun bearingDegrees(from: GeoPoint, to: GeoPoint): Double {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val raw = Math.toDegrees(atan2(y, x))
        return (raw + 360.0) % 360.0
    }

    fun polylineLengthMeters(geometry: List<GeoPoint>): Double {
        if (geometry.size < 2) return 0.0
        return indexFor(geometry).cumDistMeters.last()
    }

    fun lodTierForZoom(zoom: Double): RouteLodTier = when {
        zoom < 9.5 -> RouteLodTier.OVERVIEW
        zoom < 13.0 -> RouteLodTier.REGIONAL
        else -> RouteLodTier.STREET
    }

    /**
     * Returns a lazily-cached simplified polyline matching [tier] for fast MapLibre rendering.
     * Always keeps exact start and end coordinates; never modifies `route.geometry`.
     */
    fun geometryForLod(route: Route, tier: RouteLodTier): List<GeoPoint> {
        val geom = route.geometry
        if (tier == RouteLodTier.STREET || geom.size <= 300) return geom
        val index = indexFor(geom)
        return when (tier) {
            RouteLodTier.OVERVIEW -> index.overviewGeometry ?: simplifyPolyline(geom, tier.toleranceMeters).also {
                index.overviewGeometry = it
            }
            RouteLodTier.REGIONAL -> index.regionalGeometry ?: simplifyPolyline(geom, tier.toleranceMeters).also {
                index.regionalGeometry = it
            }
            RouteLodTier.STREET -> geom
        }
    }

    /**
     * Iterative (stack-based, recursion-free) Douglas-Peucker polyline simplification safe for
     * 35,000+ vertex European routes.
     */
    fun simplifyPolyline(points: List<GeoPoint>, toleranceMeters: Double): List<GeoPoint> {
        val n = points.size
        if (n <= 2 || toleranceMeters <= 0.0) return points

        val tolSq = toleranceMeters * toleranceMeters
        val keep = BooleanArray(n)
        keep[0] = true
        keep[n - 1] = true

        var stackCap = 64
        var starts = IntArray(stackCap)
        var ends = IntArray(stackCap)
        var sp = 0
        starts[sp] = 0
        ends[sp] = n - 1
        sp++

        while (sp > 0) {
            sp--
            val startIdx = starts[sp]
            val endIdx = ends[sp]
            if (endIdx - startIdx <= 1) continue

            val a = points[startIdx]
            val b = points[endIdx]
            val midLat = (a.latitude + b.latitude) * 0.5
            val cosLat = cos(Math.toRadians(midLat)).coerceAtLeast(1e-6)
            val lonScale = METERS_PER_DEGREE_LAT * cosLat

            val abx = (b.longitude - a.longitude) * lonScale
            val aby = (b.latitude - a.latitude) * METERS_PER_DEGREE_LAT
            val abLenSq = abx * abx + aby * aby

            var maxDistSq = -1.0
            var splitIdx = -1

            for (i in (startIdx + 1) until endIdx) {
                val p = points[i]
                val apx = (p.longitude - a.longitude) * lonScale
                val apy = (p.latitude - a.latitude) * METERS_PER_DEGREE_LAT
                val t = if (abLenSq <= 1e-9) 0.0 else ((apx * abx + apy * aby) / abLenSq).coerceIn(0.0, 1.0)
                val dx = apx - abx * t
                val dy = apy - aby * t
                val distSq = dx * dx + dy * dy
                if (distSq > maxDistSq) {
                    maxDistSq = distSq
                    splitIdx = i
                }
            }

            if (splitIdx != -1 && maxDistSq > tolSq) {
                keep[splitIdx] = true
                if (sp + 2 >= stackCap) {
                    stackCap *= 2
                    starts = starts.copyOf(stackCap)
                    ends = ends.copyOf(stackCap)
                }
                starts[sp] = startIdx
                ends[sp] = splitIdx
                sp++
                starts[sp] = splitIdx
                ends[sp] = endIdx
                sp++
            }
        }

        val out = ArrayList<GeoPoint>()
        for (i in 0 until n) {
            if (keep[i]) out += points[i]
        }
        return out
    }

    fun activeStepAt(route: Route, distanceMeters: Double): RouteStep? {
        val steps = route.steps
        if (steps.isEmpty()) return null
        val clamped = distanceMeters.coerceAtLeast(0.0)
        if (clamped <= steps.first().distanceFromStartMeters) return steps.first()
        var low = 0
        var high = steps.lastIndex
        var ans = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (steps[mid].distanceFromStartMeters <= clamped) {
                ans = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return steps[ans]
    }

    fun sampleAlongRoute(route: Route, distanceMeters: Double): SampledRoutePoint {
        val geometry = route.geometry
        require(geometry.isNotEmpty()) { "Route geometry must not be empty" }
        val clamped = distanceMeters.coerceAtLeast(0.0)
        val step = activeStepAt(route, clamped)

        if (geometry.size == 1) {
            return SampledRoutePoint(
                location = geometry.first(),
                bearingDegrees = 0.0,
                distanceFromStartMeters = 0.0,
                activeStep = step,
            )
        }

        val index = indexFor(geometry)
        val cum = index.cumDistMeters
        val total = cum[cum.lastIndex]
        if (total <= 0.0) {
            return SampledRoutePoint(
                location = geometry.last(),
                bearingDegrees = 0.0,
                distanceFromStartMeters = clamped,
                activeStep = step,
            )
        }
        if (clamped >= total) {
            val lastStart = geometry[geometry.lastIndex - 1]
            val lastEnd = geometry.last()
            return SampledRoutePoint(
                location = lastEnd,
                bearingDegrees = bearingDegrees(lastStart, lastEnd),
                distanceFromStartMeters = total,
                activeStep = step,
            )
        }

        // Binary search for the segment i where cum[i] <= clamped <= cum[i + 1]
        var low = 0
        var high = index.segCount - 1
        var segIdx = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (cum[mid + 1] < clamped) {
                low = mid + 1
            } else if (cum[mid] > clamped) {
                high = mid - 1
            } else {
                segIdx = mid
                break
            }
            segIdx = low.coerceIn(0, index.segCount - 1)
        }
        val segLen = cum[segIdx + 1] - cum[segIdx]
        val start = geometry[segIdx]
        val end = geometry[segIdx + 1]
        val fraction = if (segLen <= 0.0) 0.0 else ((clamped - cum[segIdx]) / segLen).coerceIn(0.0, 1.0)
        return SampledRoutePoint(
            location = GeoPoint(
                latitude = start.latitude + (end.latitude - start.latitude) * fraction,
                longitude = start.longitude + (end.longitude - start.longitude) * fraction,
            ),
            bearingDegrees = bearingDegrees(start, end),
            distanceFromStartMeters = clamped,
            activeStep = step,
        )
    }

    /**
     * Extracts the exact sub-polyline along [route] covering `[startDistanceMeters, startDistanceMeters + lengthMeters]`,
     * interpolating precise start/end endpoints and retaining all intermediate geometry vertices.
     */
    fun slicePolyline(
        route: Route,
        startDistanceMeters: Double,
        lengthMeters: Double,
    ): List<GeoPoint> {
        if (route.geometry.size < 2 || !lengthMeters.isFinite() || lengthMeters <= 0.0) {
            return emptyList()
        }
        val totalLen = polylineLengthMeters(route.geometry)
        if (totalLen <= 0.0) return emptyList()

        val clampedStart = startDistanceMeters.coerceIn(0.0, totalLen)
        val clampedEnd = (clampedStart + lengthMeters).coerceIn(clampedStart, totalLen)
        if (clampedEnd - clampedStart < 1.0) return emptyList()

        val result = mutableListOf<GeoPoint>()
        var accumulated = 0.0
        var started = false

        for (i in 0 until route.geometry.lastIndex) {
            val a = route.geometry[i]
            val b = route.geometry[i + 1]
            val segLen = distanceMeters(a, b)
            if (segLen <= 0.0) continue
            val segEnd = accumulated + segLen

            if (!started && segEnd >= clampedStart) {
                val frac = ((clampedStart - accumulated) / segLen).coerceIn(0.0, 1.0)
                result += interpolate(a, b, frac)
                started = true
            }

            if (started) {
                if (segEnd < clampedEnd) {
                    if (result.lastOrNull() != b) result += b
                } else {
                    val frac = ((clampedEnd - accumulated) / segLen).coerceIn(0.0, 1.0)
                    val endPt = interpolate(a, b, frac)
                    if (result.lastOrNull() != endPt) result += endPt
                    break
                }
            }
            accumulated = segEnd
        }

        return if (result.size >= 2) result else emptyList()
    }

    /**
     * Splits a [Route]'s LOD polyline at [splitDistanceMeters] into `(drivenBehind, remainingAhead)`
     * in O(log N) lookup + single linear slice, preserving exact continuity at the interpolated
     * split point (and scaling cleanly when Douglas-Peucker LOD shortens total length).
     */
    fun splitPolylineAtDistance(
        route: Route,
        splitDistanceMeters: Double,
        lodTier: RouteLodTier,
    ): Pair<List<GeoPoint>, List<GeoPoint>> {
        val pts = geometryForLod(route, lodTier)
        if (pts.size < 2) return emptyList<GeoPoint>() to pts
        if (!splitDistanceMeters.isFinite() || splitDistanceMeters <= 1.0) {
            return emptyList<GeoPoint>() to pts
        }
        val lodIndex = indexFor(pts)
        val lodTotal = lodIndex.cumDistMeters[lodIndex.size - 1]
        if (lodTotal <= 1.0) return emptyList<GeoPoint>() to pts

        val fullTotal = if (pts === route.geometry) {
            lodTotal
        } else {
            val fullIdx = indexFor(route.geometry)
            fullIdx.cumDistMeters[fullIdx.size - 1].coerceAtLeast(1.0)
        }
        val scaledSplit = (splitDistanceMeters * (lodTotal / fullTotal)).coerceIn(0.0, lodTotal)
        if (scaledSplit <= 1.0) return emptyList<GeoPoint>() to pts
        if (scaledSplit >= lodTotal - 1.0) return pts to emptyList()

        val cum = lodIndex.cumDistMeters
        var lo = 0
        var hi = lodIndex.size - 2
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (cum[mid] <= scaledSplit) lo = mid else hi = mid - 1
        }
        val segStart = cum[lo]
        val segEnd = cum[lo + 1]
        val segLen = (segEnd - segStart).coerceAtLeast(1e-6)
        val frac = ((scaledSplit - segStart) / segLen).coerceIn(0.0, 1.0)
        val splitPt = interpolate(pts[lo], pts[lo + 1], frac)

        val driven = ArrayList<GeoPoint>(lo + 2)
        for (i in 0..lo) driven += pts[i]
        if (driven.last() != splitPt) driven += splitPt

        val remaining = ArrayList<GeoPoint>(pts.size - lo)
        remaining += splitPt
        for (i in (lo + 1) until pts.size) {
            val p = pts[i]
            if (i == lo + 1 && p == splitPt) continue
            remaining += p
        }
        return (if (driven.size >= 2) driven else emptyList()) to
            (if (remaining.size >= 2) remaining else emptyList())
    }

    /**
     * Finds the **first** local bypass loop where [detourRoute] diverges around an incident at
     * [incidentAheadMeters] and rejoins [activeRoute] — stopping immediately at the first rejoin
     * so long routes (e.g. 800+ km) never zoom out to the whole continent due to minor downstream
     * differences far past the incident.
     */
    fun analyzeDetourBypass(
        activeRoute: Route,
        detourRoute: Route,
        activeProgressMeters: Double,
        incidentAheadMeters: Double,
        incidentLengthMeters: Double,
    ): DetourBypassWindow {
        val detourTotal = polylineLengthMeters(detourRoute.geometry).coerceAtLeast(1.0)
        val activeTotal = polylineLengthMeters(activeRoute.geometry).coerceAtLeast(1.0)
        val clampedAhead = incidentAheadMeters.coerceAtLeast(500.0)
        val clampedLen = incidentLengthMeters.coerceAtLeast(200.0)
        val minRejoinSearchDist = (clampedAhead + clampedLen * 0.5).coerceAtMost(detourTotal)
        val maxSearchDist = minOf(detourTotal, maxOf(minRejoinSearchDist + 100_000.0, 120_000.0))

        var hasDiverged = false
        var rejoinStreak = 0
        var detourRejoinDist: Double? = null
        var origRejoinDist: Double? = null
        var peakCross = -1.0
        var peakDist = (clampedAhead * 0.8).coerceIn(0.0, detourTotal)
        var peakPoint = sampleAlongRoute(detourRoute, peakDist).location

        var d = 0.0
        while (d <= maxSearchDist) {
            val pt = sampleAlongRoute(detourRoute, d).location
            val proj = projectOntoRoute(activeRoute, pt)
            val cross = proj.crossTrackMeters
            if (cross > 75.0) {
                hasDiverged = true
                rejoinStreak = 0
                if (cross > peakCross) {
                    peakCross = cross
                    peakDist = d
                    peakPoint = pt
                }
            } else if (hasDiverged && d >= minRejoinSearchDist && cross <= 55.0) {
                rejoinStreak++
                if (rejoinStreak >= 2) {
                    detourRejoinDist = d
                    origRejoinDist = proj.alongTrackMeters
                        .coerceIn(activeProgressMeters + minRejoinSearchDist * 0.5, activeTotal)
                    break
                }
            }
            val step = if (d < 30_000.0) 250.0 else 600.0
            if (d == maxSearchDist) break
            d = (d + step).coerceAtMost(maxSearchDist)
        }

        val resolvedDetourRejoin = detourRejoinDist
            ?: minOf(detourTotal, maxOf(minRejoinSearchDist + 3_000.0, peakDist + 4_000.0))
        val resolvedOrigRejoin = origRejoinDist
            ?: (activeProgressMeters + resolvedDetourRejoin).coerceAtMost(activeTotal)

        return DetourBypassWindow(
            detourRejoinDistanceMeters = resolvedDetourRejoin.coerceIn(1_500.0, detourTotal),
            originalRejoinDistanceMeters = resolvedOrigRejoin.coerceIn(activeProgressMeters + 1_500.0, activeTotal),
            peakDivergencePoint = peakPoint,
            peakCrossTrackMeters = peakCross.coerceAtLeast(0.0),
        )
    }

    /**
     * Returns the visual center point of a [CorridorTimelineItem]: the midpoint along its stretch
     * when [CorridorTimelineItem.lengthMeters] > 0, or its pin location otherwise.
     */
    fun midpointOfStretch(route: Route, item: CorridorTimelineItem): GeoPoint {
        if (route.geometry.size >= 2 && item.lengthMeters > 0.0) {
            val midDist = item.routeDistanceMeters + item.lengthMeters * 0.5
            return sampleAlongRoute(route, midDist).location
        }
        return item.location ?: sampleAlongRoute(route, item.routeDistanceMeters).location
    }

    /**
     * Samples 1..[maxSamples] exclusion points along [item] so Valhalla's `exclude_locations`
     * cleanly routes around ONLY that specific toll stretch, tunnel, ferry, or car train.
     */
    fun avoidanceSamplePoints(
        route: Route,
        item: CorridorTimelineItem,
        maxSamples: Int = 3,
    ): List<GeoPoint> {
        require(maxSamples >= 1) { "maxSamples must be >= 1" }
        if (route.geometry.size < 2) {
            return listOfNotNull(item.location)
        }
        if (item.lengthMeters < 400.0 || maxSamples == 1) {
            return listOf(midpointOfStretch(route, item))
        }
        val count = if (item.lengthMeters >= 2_500.0) maxSamples.coerceAtMost(3) else 2
        val fractions = when (count) {
            3 -> listOf(0.22, 0.50, 0.78)
            else -> listOf(0.30, 0.70)
        }
        return fractions.map { frac ->
            val d = item.routeDistanceMeters + item.lengthMeters * frac
            sampleAlongRoute(route, d).location
        }.distinct()
    }

    private fun interpolate(a: GeoPoint, b: GeoPoint, fraction: Double): GeoPoint = GeoPoint(
        latitude = a.latitude + (b.latitude - a.latitude) * fraction,
        longitude = a.longitude + (b.longitude - a.longitude) * fraction,
    )

    /**
     * Splits a [route] into contiguous ~[chunkLengthMeters] segments and returns padded
     * [BoundingBox]es sized safely under TomTom's 10,000 km² per-request limit, enabling
     * full-corridor live traffic & hazard scanning (even 4+ hours ahead).
     */
    fun corridorBoundingBoxes(
        route: Route,
        chunkLengthMeters: Double = 65_000.0,
        padDegrees: Double = 0.035,
        maxChunks: Int = 12,
    ): List<BoundingBox> {
        if (route.geometry.size < 2) return emptyList()
        val totalLen = polylineLengthMeters(route.geometry)
        if (totalLen <= 0.0) return emptyList()

        val chunkCount = kotlin.math.ceil(totalLen / chunkLengthMeters).toInt().coerceIn(1, maxChunks)
        val stepLen = totalLen / chunkCount.toDouble()
        val boxes = mutableListOf<BoundingBox>()

        for (c in 0 until chunkCount) {
            val startD = c * stepLen
            val slice = slicePolyline(route, startD, stepLen)
            if (slice.isEmpty()) continue
            val minLat = (slice.minOf { it.latitude } - padDegrees).coerceIn(-89.0, 89.0)
            val maxLat = (slice.maxOf { it.latitude } + padDegrees).coerceIn(-89.0, 89.0)
            val minLon = (slice.minOf { it.longitude } - padDegrees).coerceIn(-179.0, 179.0)
            val maxLon = (slice.maxOf { it.longitude } + padDegrees).coerceIn(-179.0, 179.0)
            boxes += BoundingBox(
                southWest = GeoPoint(minLat, minLon),
                northEast = GeoPoint(maxLat, maxLon),
            )
        }
        return boxes
    }

    /**
     * Builds a road-hugging white maneuver arrow overlay for the next upcoming important instruction
     * within [maxLookaheadMeters] of [currentDistanceMeters].
     */
    fun upcomingManeuverArrow(
        route: Route,
        currentDistanceMeters: Double,
        maxLookaheadMeters: Double = 650.0,
    ): ManeuverArrowOverlay? {
        if (route.geometry.size < 2 || route.steps.isEmpty()) return null
        val totalLen = polylineLengthMeters(route.geometry)
        if (totalLen < 25.0) return null

        val nextStep = route.steps.firstOrNull { step ->
            NavigationCameraPolicy.isImportantManeuver(step.maneuver) &&
                step.distanceFromStartMeters >= (currentDistanceMeters - 12.0) &&
                step.distanceFromStartMeters <= (currentDistanceMeters + maxLookaheadMeters)
        } ?: return null

        val isHighwayFork = nextStep.maneuver == ManeuverType.SLIGHT_LEFT ||
            nextStep.maneuver == ManeuverType.SLIGHT_RIGHT ||
            nextStep.maneuver == ManeuverType.KEEP_LEFT ||
            nextStep.maneuver == ManeuverType.KEEP_RIGHT ||
            nextStep.maneuver == ManeuverType.MERGE
        val leadIn = if (isHighwayFork) 40.0 else 26.0
        val leadOut = if (nextStep.maneuver == ManeuverType.ARRIVE) 0.0 else if (isHighwayFork) 42.0 else 28.0

        val startD = (nextStep.distanceFromStartMeters - leadIn).coerceAtLeast(0.0)
        val endD = (nextStep.distanceFromStartMeters + leadOut).coerceAtMost(totalLen)
        val span = (endD - startD).coerceAtLeast(10.0)
        val sliced = slicePolyline(route, startD, span)
        if (sliced.size < 2) return null

        val tip = sliced.last()
        val prev = sliced[sliced.lastIndex - 1]
        val tipBearing = bearingDegrees(prev, tip)
        return ManeuverArrowOverlay(
            points = sliced,
            tipLocation = tip,
            tipBearingDegrees = tipBearing,
            maneuver = nextStep.maneuver,
            distanceAheadMeters = (nextStep.distanceFromStartMeters - currentDistanceMeters).coerceAtLeast(0.0),
        )
    }
}
