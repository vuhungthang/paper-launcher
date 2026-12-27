package app.paper.launcher.core

/**
 * Hand-drawn today loop geometry shared by the renderer and containment tests.
 *
 * The original four cubic segments keep their uneven pen shape, but their handles are
 * extended by 1.2x (about 0.62-0.68 from the original ~0.52-0.57) so the oval is slightly
 * squarer. Pure sampling lets the fit search check the inner edge of the stroke against
 * the ink box (with its corners cut by 15% as a glyph-outline approximation) once per
 * cached header measurement instead of on every draw.
 */
object PenCircleGeometry {
    const val HANDLE_SCALE = 1.2f
    const val SAMPLES_PER_SEGMENT = 16
    const val CORNER_CUT_FRACTION = 0.15f
    const val EDGE_SAMPLES = 4
    const val ENLARGE_STEPS = 20
    const val SHRINK_STEP = 0.98f
    const val MIN_FIT_FACTOR = 0.30f

    data class Point(val x: Float, val y: Float)

    data class Cubic(
        val p0: Point,
        val c1: Point,
        val c2: Point,
        val p3: Point,
    )

    data class Radii(
        val radiusX: Float,
        val radiusY: Float,
    )

    private val BASE_SEGMENTS = listOf(
        Cubic(Point(1.00f, 0.06f), Point(0.97f, -0.62f), Point(0.53f, -1.03f), Point(0.04f, -0.99f)),
        Cubic(Point(0.04f, -0.99f), Point(-0.50f, -0.96f), Point(-1.03f, -0.48f), Point(-1.00f, 0.03f)),
        Cubic(Point(-1.00f, 0.03f), Point(-0.96f, 0.56f), Point(-0.48f, 1.00f), Point(0.06f, 0.99f)),
        Cubic(Point(0.06f, 0.99f), Point(0.57f, 0.99f), Point(1.01f, 0.62f), Point(0.94f, -0.08f)),
    )

    private val SCALED_SEGMENTS: List<Cubic> by lazy {
        BASE_SEGMENTS.map { segment ->
            Cubic(
                p0 = segment.p0,
                c1 = extend(segment.p0, segment.c1, HANDLE_SCALE),
                c2 = extend(segment.p3, segment.c2, HANDLE_SCALE),
                p3 = segment.p3,
            )
        }
    }

    private fun extend(anchor: Point, handle: Point, factor: Float): Point = Point(
        anchor.x + (handle.x - anchor.x) * factor,
        anchor.y + (handle.y - anchor.y) * factor,
    )

    fun pathSegments(
        centerX: Float,
        centerY: Float,
        radiusX: Float,
        radiusY: Float,
    ): List<Cubic> = SCALED_SEGMENTS.map { segment ->
        Cubic(
            p0 = transform(segment.p0, centerX, centerY, radiusX, radiusY),
            c1 = transform(segment.c1, centerX, centerY, radiusX, radiusY),
            c2 = transform(segment.c2, centerX, centerY, radiusX, radiusY),
            p3 = transform(segment.p3, centerX, centerY, radiusX, radiusY),
        )
    }

    private fun transform(
        point: Point,
        centerX: Float,
        centerY: Float,
        radiusX: Float,
        radiusY: Float,
    ): Point = Point(centerX + point.x * radiusX, centerY + point.y * radiusY)

    fun centerPoints(
        centerX: Float,
        centerY: Float,
        radiusX: Float,
        radiusY: Float,
        samplesPerSegment: Int = SAMPLES_PER_SEGMENT,
    ): List<Point> {
        val segments = pathSegments(centerX, centerY, radiusX, radiusY)
        val points = ArrayList<Point>(segments.size * samplesPerSegment)
        for (segment in segments) {
            for (sample in 0 until samplesPerSegment) {
                val t = sample.toFloat() / samplesPerSegment
                val u = 1f - t
                val x = u * u * u * segment.p0.x +
                    3f * u * u * t * segment.c1.x +
                    3f * u * t * t * segment.c2.x +
                    t * t * t * segment.p3.x
                val y = u * u * u * segment.p0.y +
                    3f * u * u * t * segment.c1.y +
                    3f * u * t * t * segment.c2.y +
                    t * t * t * segment.p3.y
                points.add(Point(x, y))
            }
        }
        return points
    }

    fun innerBoundaryPoints(
        centerX: Float,
        centerY: Float,
        radiusX: Float,
        radiusY: Float,
        strokeHalfPx: Float,
    ): List<Point> {
        val center = centerPoints(centerX, centerY, radiusX, radiusY)
        val count = center.size
        val inner = ArrayList<Point>(count)
        for (index in 0 until count) {
            val previous = center[(index - 1 + count) % count]
            val next = center[(index + 1) % count]
            val dx = next.x - previous.x
            val dy = next.y - previous.y
            val length = kotlin.math.hypot(dx, dy).coerceAtLeast(1e-4f)
            var nx = -dy / length
            var ny = dx / length
            val towardCenterX = centerX - center[index].x
            val towardCenterY = centerY - center[index].y
            if (nx * towardCenterX + ny * towardCenterY < 0f) {
                nx = -nx
                ny = -ny
            }
            inner.add(Point(center[index].x + nx * strokeHalfPx, center[index].y + ny * strokeHalfPx))
        }
        return inner
    }

    fun cutCornerInkPoints(
        inkLeft: Float,
        inkTop: Float,
        inkRight: Float,
        inkBottom: Float,
    ): List<Point> {
        val width = (inkRight - inkLeft).coerceAtLeast(0f)
        val height = (inkBottom - inkTop).coerceAtLeast(0f)
        val cutX = width * CORNER_CUT_FRACTION
        val cutY = height * CORNER_CUT_FRACTION
        val outline = listOf(
            Point(inkLeft + cutX, inkTop),
            Point(inkRight - cutX, inkTop),
            Point(inkRight, inkTop + cutY),
            Point(inkRight, inkBottom - cutY),
            Point(inkRight - cutX, inkBottom),
            Point(inkLeft + cutX, inkBottom),
            Point(inkLeft, inkBottom - cutY),
            Point(inkLeft, inkTop + cutY),
        )
        val points = ArrayList<Point>(outline.size * (EDGE_SAMPLES + 1))
        for (index in outline.indices) {
            val first = outline[index]
            val second = outline[(index + 1) % outline.size]
            for (sample in 0..EDGE_SAMPLES) {
                val t = sample.toFloat() / EDGE_SAMPLES
                points.add(
                    Point(
                        first.x + (second.x - first.x) * t,
                        first.y + (second.y - first.y) * t,
                    ),
                )
            }
        }
        return points
    }

    fun contains(polygon: List<Point>, x: Float, y: Float): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var previous = polygon.size - 1
        for (index in polygon.indices) {
            val current = polygon[index]
            val before = polygon[previous]
            if ((current.y > y) != (before.y > y)) {
                val crossX = (before.x - current.x) * (y - current.y) /
                    (before.y - current.y) + current.x
                if (x < crossX) inside = !inside
            }
            previous = index
        }
        return inside
    }

    fun containsInk(
        centerX: Float,
        centerY: Float,
        radiusX: Float,
        radiusY: Float,
        strokeHalfPx: Float,
        inkLeft: Float,
        inkTop: Float,
        inkRight: Float,
        inkBottom: Float,
    ): Boolean {
        if (radiusX <= 0f || radiusY <= 0f) return false
        val inner = innerBoundaryPoints(centerX, centerY, radiusX, radiusY, strokeHalfPx)
        val inkPoints = cutCornerInkPoints(inkLeft, inkTop, inkRight, inkBottom)
        for (point in inkPoints) {
            if (!contains(inner, point.x, point.y)) return false
        }
        return true
    }

    /**
     * Starts at the current desired/gap-limited radii, enlarges them in small steps while
     * hand-room/edge room remains, and returns null when the caller must shrink the shared
     * day-number fit factor a step and try again.
     */
    fun radiiForContainment(
        inkLeft: Float,
        inkTop: Float,
        inkRight: Float,
        inkBottom: Float,
        maxRadiusX: Float,
        maxRadiusY: Float,
        sideGapPx: Float,
        verticalGapPx: Float,
        strokeHalfPx: Float,
    ): Radii? {
        val inkWidth = (inkRight - inkLeft).coerceAtLeast(1e-3f)
        val inkHeight = (inkBottom - inkTop).coerceAtLeast(1e-3f)
        val minX = inkWidth / 2f + strokeHalfPx
        val minY = inkHeight / 2f + strokeHalfPx
        if (maxRadiusX + 1e-3f < minX || maxRadiusY + 1e-3f < minY) return null
        val centerX = (inkLeft + inkRight) / 2f
        val centerY = (inkTop + inkBottom) / 2f
        val initialX = LetteringPolicy.penCircleRadius(
            inkHalfPx = inkWidth / 2f,
            desiredGapPx = sideGapPx,
            availableStrokeCenterMaxPx = maxRadiusX,
            strokeHalfPx = strokeHalfPx,
        )
        val initialY = LetteringPolicy.penCircleRadius(
            inkHalfPx = inkHeight / 2f,
            desiredGapPx = verticalGapPx,
            availableStrokeCenterMaxPx = maxRadiusY,
            strokeHalfPx = strokeHalfPx,
        )
        if (containsInk(
                centerX, centerY, initialX, initialY, strokeHalfPx,
                inkLeft, inkTop, inkRight, inkBottom,
            )
        ) {
            return Radii(initialX, initialY)
        }
        val roomX = maxRadiusX - initialX
        val roomY = maxRadiusY - initialY
        if (roomX <= 1e-3f && roomY <= 1e-3f) return null
        for (step in 1..ENLARGE_STEPS) {
            val fraction = step.toFloat() / ENLARGE_STEPS
            val rx = initialX + roomX * fraction
            val ry = initialY + roomY * fraction
            if (containsInk(
                    centerX, centerY, rx, ry, strokeHalfPx,
                    inkLeft, inkTop, inkRight, inkBottom,
                )
            ) {
                return Radii(rx, ry)
            }
        }
        return null
    }

    fun shrinkFitFactor(fitFactor: Float): Float =
        (fitFactor * SHRINK_STEP).coerceAtLeast(MIN_FIT_FACTOR)
}
