package com.company.hr_mobile_app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

@Composable
fun MiniBarChart(
    values: List<Double>,
    color: Color = Color(0xFF10B981),
) {
    val safeValues = values.ifEmpty { listOf(1.0, 2.0, 3.0, 2.0, 2.5, 2.5) }
    val maxVal = safeValues.fold(1.0) { acc, v -> max(acc, v) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        safeValues.forEach { v ->
            val frac = (v / maxVal).toFloat().coerceIn(0.18f, 1.0f)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 2.5.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(frac)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                        .background(color),
                )
            }
        }
    }
}

@Composable
fun MiniAreaSparkline(
    values: List<Double>,
    color: Color,
) {
    val safe = values.ifEmpty { listOf(0.0, 1.0, 1.0, 2.0, 1.5, 3.0) }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp),
    ) {
        if (safe.size < 2) return@Canvas
        val maxVal = safe.fold(1.0) { m, v -> max(m, v) }
        val minVal = safe.fold(safe.first()) { m, v -> min(m, v) }
        val range = max(1.0, maxVal - minVal)

        val pts = safe.mapIndexed { i, v ->
            val x = (i.toFloat() / (safe.size - 1)) * size.width
            val norm = ((v - minVal) / range).toFloat()
            val y = size.height - 4f - norm * (size.height - 8f)
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 0 until pts.size - 1) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0.02f)),
            ),
        )
        drawPath(
            path = linePath,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

data class AttendanceTrendPoint(
    val label: String,
    val present: Int,
    val late: Int,
)

@Composable
fun AttendanceActivityChart(points: List<AttendanceTrendPoint>) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(165.dp),
    ) {
        if (points.isEmpty()) return@Canvas
        val leftPad = 28.dp.toPx()
        val rightPad = 12.dp.toPx()
        val topPad = 12.dp.toPx()
        val bottomPad = 24.dp.toPx()
        val chartW = size.width - leftPad - rightPad
        val chartH = size.height - topPad - bottomPad

        var maxVal = 5
        for (p in points) {
            if (p.present > maxVal) maxVal = p.present
            if (p.late > maxVal) maxVal = p.late
        }
        val yMax = (((maxVal + 4) / 5) * 5).coerceIn(5, 10000)

        for (ratio in listOf(0f, 0.5f, 1f)) {
            val y = topPad + chartH - ratio * chartH
            drawLine(
                color = Color(0xFFE2E8F0),
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        val span = max(1, points.size - 1)
        val presentPts = points.mapIndexed { i, p ->
            val x = leftPad + if (points.size == 1) chartW / 2f else (i.toFloat() / span) * chartW
            val yp = topPad + chartH - (p.present.toFloat() / yMax) * chartH
            Offset(x, yp)
        }
        val latePts = points.mapIndexed { i, p ->
            val x = leftPad + if (points.size == 1) chartW / 2f else (i.toFloat() / span) * chartW
            val yl = topPad + chartH - (p.late.toFloat() / yMax) * chartH
            Offset(x, yl)
        }

        val presentPath = Path().apply {
            moveTo(presentPts.first().x, presentPts.first().y)
            for (i in 1 until presentPts.size) {
                lineTo(presentPts[i].x, presentPts[i].y)
            }
        }
        val areaPath = Path().apply {
            addPath(presentPath)
            lineTo(presentPts.last().x, topPad + chartH)
            lineTo(presentPts.first().x, topPad + chartH)
            close()
        }

        drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF10B981).copy(alpha = 0.25f), Color(0xFF10B981).copy(alpha = 0.02f)),
                startY = topPad,
                endY = topPad + chartH,
            ),
        )
        drawPath(
            path = presentPath,
            color = Color(0xFF10B981),
            style = Stroke(width = 2.4.dp.toPx()),
        )

        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
        for (i in 0 until latePts.size - 1) {
            drawLine(
                color = Color(0xFFF59E0B),
                start = latePts[i],
                end = latePts[i + 1],
                strokeWidth = 2.dp.toPx(),
                pathEffect = dashEffect,
            )
        }

        presentPts.forEach { pt ->
            drawCircle(color = Color(0xFF10B981), radius = 4.dp.toPx(), center = pt)
            drawCircle(
                color = Color.White,
                radius = 4.dp.toPx(),
                center = pt,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
        latePts.forEach { pt ->
            drawCircle(color = Color(0xFFF59E0B), radius = 3.dp.toPx(), center = pt)
        }
    }
}

data class DonutSegment(
    val label: String,
    val value: Int,
    val color: Color,
)

@Composable
fun AttendanceDonutChart(
    total: Int,
    segments: List<DonutSegment>,
) {
    Box(
        modifier = Modifier.size(112.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(112.dp)) {
            val strokeW = 15.dp.toPx()
            val inset = strokeW / 2f
            val arcSize = Size(size.width - strokeW, size.height - strokeW)
            drawArc(
                color = Color(0xFFF1F5F9),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeW),
            )
            val active = segments.filter { it.value > 0 }
            val sum = active.sumOf { it.value }
            if (sum > 0) {
                var startAngle = -90f
                for (seg in active) {
                    val sweep = (seg.value.toFloat() / sum) * 360f
                    drawArc(
                        color = seg.color,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt),
                    )
                    startAngle += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                text = "$total",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A),
            )
            Text(
                text = "TOTAL",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF64748B),
                letterSpacing = 0.6.sp,
            )
        }
    }
}
