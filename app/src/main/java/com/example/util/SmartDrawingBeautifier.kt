package com.example.util

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Turns rough finger sketches into smooth designer-grade curves and crisp geometric shapes.
 * All coordinates are normalized in the [0f, 1f] whiteboard space so results sync across devices.
 */
object SmartDrawingBeautifier {

    /**
     * Builds a silky-smooth quadratic Bezier path from normalized points.
     */
    fun buildSmoothPath(
        points: List<Offset>,
        width: Float,
        height: Float
    ): Path {
        val path = Path()
        if (points.isEmpty()) return path
        val p0 = Offset(points[0].x * width, points[0].y * height)
        if (points.size == 1) {
            path.moveTo(p0.x, p0.y)
            path.lineTo(p0.x + 0.5f, p0.y + 0.5f)
            return path
        }
        if (points.size == 2) {
            path.moveTo(p0.x, p0.y)
            path.lineTo(points[1].x * width, points[1].y * height)
            return path
        }

        path.moveTo(p0.x, p0.y)
        for (i in 1 until points.size - 1) {
            val curr = Offset(points[i].x * width, points[i].y * height)
            val next = Offset(points[i + 1].x * width, points[i + 1].y * height)
            val mid = Offset((curr.x + next.x) * 0.5f, (curr.y + next.y) * 0.5f)
            path.quadraticTo(curr.x, curr.y, mid.x, mid.y)
        }
        val last = Offset(points.last().x * width, points.last().y * height)
        path.lineTo(last.x, last.y)
        return path
    }

    /**
     * Analyzes a freehand stroke and snaps recognizable rough shapes (line, circle, oval,
     * rectangle, triangle) into clean, professional geometry. Falls back to smoothed freehand points.
     */
    fun beautifyStroke(raw: List<Offset>): List<Offset> {
        if (raw.size < 4) return raw

        val start = raw.first()
        val end = raw.last()
        val minX = raw.minOf { it.x }
        val maxX = raw.maxOf { it.x }
        val minY = raw.minOf { it.y }
        val maxY = raw.maxOf { it.y }
        val boxW = maxX - minX
        val boxH = maxY - minY
        val diag = hypot(boxW, boxH)
        if (diag < 0.03f) return raw

        val startEndDist = hypot(end.x - start.x, end.y - start.y)
        val totalLen = pathLength(raw)

        // 1. Detect straight line
        if (startEndDist > 0.06f && startEndDist / totalLen > 0.90f) {
            val maxDev = raw.maxOf { pointToSegmentDistance(it, start, end) }
            if (maxDev < startEndDist * 0.08f) {
                return listOf(start, end)
            }
        }

        // 2. Closed shape detection
        val isClosed = startEndDist < diag * 0.28f && raw.size >= 8
        if (isClosed) {
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            val rx = boxW * 0.5f
            val ry = boxH * 0.5f

            if (rx > 0.015f && ry > 0.015f) {
                // Measure how closely points hug an ellipse
                val ellipseErr = raw.map { p ->
                    val dx = (p.x - cx) / rx
                    val dy = (p.y - cy) / ry
                    abs(sqrt(dx * dx + dy * dy) - 1f)
                }.average()

                if (ellipseErr < 0.14) {
                    val isNearCircle = min(rx, ry) / maxOf(rx, ry) > 0.78f
                    val useRx = if (isNearCircle) (rx + ry) * 0.5f else rx
                    val useRy = if (isNearCircle) (rx + ry) * 0.5f else ry
                    return ellipsePoints(Offset(cx, cy), useRx, useRy, segments = 48)
                }

                // Simplify to detect triangle vs rectangle
                val simplified = douglasPeucker(raw, epsilon = diag * 0.08f)
                val corners = if (simplified.size > 2 &&
                    hypot(simplified.first().x - simplified.last().x, simplified.first().y - simplified.last().y) < diag * 0.15f
                ) simplified.dropLast(1) else simplified

                if (corners.size == 3) {
                    return triangleStamp(Offset(cx, cy), maxOf(rx, ry))
                }
                if (corners.size == 4 || corners.size == 5) {
                    return roundedRectPoints(minX, minY, maxX, maxY, cornerRadius = min(boxW, boxH) * 0.08f)
                }

                // Fallback: if bounding box edges are well hugged, snap to crisp rectangle
                val edgeHugCount = raw.count { p ->
                    val dLeft = abs(p.x - minX)
                    val dRight = abs(p.x - maxX)
                    val dTop = abs(p.y - minY)
                    val dBot = abs(p.y - maxY)
                    minOf(dLeft, dRight, dTop, dBot) < diag * 0.06f
                }
                if (edgeHugCount > raw.size * 0.68f) {
                    return roundedRectPoints(minX, minY, maxX, maxY, cornerRadius = min(boxW, boxH) * 0.08f)
                }
            }
        }

        // 3. Smooth freehand curve using Chaikin corner cutting (looks inked by hand!)
        return smoothChaikin(raw, iterations = 2)
    }

    private fun smoothChaikin(points: List<Offset>, iterations: Int): List<Offset> {
        var current = points
        repeat(iterations) {
            if (current.size < 3 || current.size > 160) return current
            val next = mutableListOf(current.first())
            for (i in 0 until current.size - 1) {
                val p0 = current[i]
                val p1 = current[i + 1]
                next.add(Offset(0.75f * p0.x + 0.25f * p1.x, 0.75f * p0.y + 0.25f * p1.y))
                next.add(Offset(0.25f * p0.x + 0.75f * p1.x, 0.25f * p0.y + 0.75f * p1.y))
            }
            next.add(current.last())
            current = next
        }
        return current
    }

    private fun pathLength(points: List<Offset>): Float {
        var len = 0f
        for (i in 1 until points.size) {
            len += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        return len.coerceAtLeast(0.0001f)
    }

    private fun pointToSegmentDistance(p: Offset, a: Offset, b: Offset): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lenSq = dx * dx + dy * dy
        if (lenSq == 0f) return hypot(p.x - a.x, p.y - a.y)
        val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / lenSq).coerceIn(0f, 1f)
        val projX = a.x + t * dx
        val projY = a.y + t * dy
        return hypot(p.x - projX, p.y - projY)
    }

    private fun douglasPeucker(points: List<Offset>, epsilon: Float): List<Offset> {
        if (points.size <= 2) return points
        var maxDist = 0f
        var index = 0
        for (i in 1 until points.size - 1) {
            val d = pointToSegmentDistance(points[i], points.first(), points.last())
            if (d > maxDist) {
                maxDist = d
                index = i
            }
        }
        return if (maxDist > epsilon) {
            val left = douglasPeucker(points.subList(0, index + 1), epsilon)
            val right = douglasPeucker(points.subList(index, points.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(points.first(), points.last())
        }
    }

    // --- Pro Built-In Shape Stamps ---
    fun ellipsePoints(center: Offset, rx: Float, ry: Float, segments: Int = 44): List<Offset> =
        (0..segments).map { i ->
            val a = 2.0 * PI * i / segments
            Offset(
                (center.x + rx * cos(a)).toFloat().coerceIn(0f, 1f),
                (center.y + ry * sin(a)).toFloat().coerceIn(0f, 1f)
            )
        }

    fun roundedRectPoints(minX: Float, minY: Float, maxX: Float, maxY: Float, cornerRadius: Float): List<Offset> {
        val r = cornerRadius.coerceAtMost(min(maxX - minX, maxY - minY) * 0.4f)
        val pts = mutableListOf<Offset>()
        fun arc(cx: Float, cy: Float, startDeg: Int, endDeg: Int) {
            for (d in startDeg..endDeg step 18) {
                val rad = Math.toRadians(d.toDouble())
                pts.add(
                    Offset(
                        (cx + r * cos(rad)).toFloat().coerceIn(0f, 1f),
                        (cy + r * sin(rad)).toFloat().coerceIn(0f, 1f)
                    )
                )
            }
        }
        arc(maxX - r, minY + r, 270, 360)
        arc(maxX - r, maxY - r, 0, 90)
        arc(minX + r, maxY - r, 90, 180)
        arc(minX + r, minY + r, 180, 270)
        if (pts.isNotEmpty()) pts.add(pts.first())
        return pts
    }

    fun triangleStamp(center: Offset, size: Float = 0.14f): List<Offset> {
        val top = Offset(center.x, (center.y - size).coerceIn(0f, 1f))
        val bl = Offset((center.x - size * 0.95f).coerceIn(0f, 1f), (center.y + size * 0.78f).coerceIn(0f, 1f))
        val br = Offset((center.x + size * 0.95f).coerceIn(0f, 1f), (center.y + size * 0.78f).coerceIn(0f, 1f))
        return listOf(top, br, bl, top)
    }

    fun starStamp(center: Offset, outerR: Float = 0.13f, innerR: Float = 0.055f): List<Offset> {
        val pts = mutableListOf<Offset>()
        for (i in 0..10) {
            val r = if (i % 2 == 0) outerR else innerR
            val angle = -PI / 2.0 + i * PI / 5.0
            pts.add(
                Offset(
                    (center.x + r * cos(angle)).toFloat().coerceIn(0f, 1f),
                    (center.y + r * sin(angle)).toFloat().coerceIn(0f, 1f)
                )
            )
        }
        return pts
    }

    fun heartStamp(center: Offset, size: Float = 0.008f): List<Offset> =
        (0..40).map { i ->
            val t = 2.0 * PI * i / 40.0
            val x = 16.0 * sin(t) * sin(t) * sin(t)
            val y = -(13.0 * cos(t) - 5.0 * cos(2 * t) - 2.0 * cos(3 * t) - cos(4 * t))
            Offset(
                (center.x + x * size).toFloat().coerceIn(0f, 1f),
                (center.y + y * size).toFloat().coerceIn(0f, 1f)
            )
        }

    fun arrowStamp(center: Offset, halfLen: Float = 0.16f): List<Offset> {
        val start = Offset((center.x - halfLen).coerceIn(0f, 1f), center.y)
        val tip = Offset((center.x + halfLen).coerceIn(0f, 1f), center.y)
        val wingTop = Offset((tip.x - halfLen * 0.38f).coerceIn(0f, 1f), (center.y - halfLen * 0.35f).coerceIn(0f, 1f))
        val wingBot = Offset((tip.x - halfLen * 0.38f).coerceIn(0f, 1f), (center.y + halfLen * 0.35f).coerceIn(0f, 1f))
        return listOf(start, tip, wingTop, tip, wingBot)
    }

    fun checkStamp(center: Offset, size: Float = 0.10f): List<Offset> {
        val p1 = Offset((center.x - size).coerceIn(0f, 1f), center.y)
        val p2 = Offset((center.x - size * 0.25f).coerceIn(0f, 1f), (center.y + size * 0.72f).coerceIn(0f, 1f))
        val p3 = Offset((center.x + size * 1.05f).coerceIn(0f, 1f), (center.y - size * 0.85f).coerceIn(0f, 1f))
        return listOf(p1, p2, p3)
    }

    fun toFlatDoubles(points: List<Offset>): List<Double> =
        points.flatMap { listOf(it.x.toDouble().coerceIn(0.0, 1.0), it.y.toDouble().coerceIn(0.0, 1.0)) }
}
