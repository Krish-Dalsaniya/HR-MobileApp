import 'dart:math' as math;
import 'package:flutter/material.dart';

class MiniBarChart extends StatelessWidget {
  final List<double> values;
  final Color color;

  const MiniBarChart({
    super.key,
    required this.values,
    this.color = const Color(0xFF10B981),
  });

  @override
  Widget build(BuildContext context) {
    final safeValues = values.isEmpty ? [1.0, 2.0, 3.0, 2.0, 2.5, 2.5] : values;
    final maxVal = safeValues.fold<double>(1, (m, v) => math.max(m, v));

    return SizedBox(
      height: 28,
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.end,
        children: safeValues.map((v) {
          final frac = (v / maxVal).clamp(0.18, 1.0);
          return Expanded(
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 2.5),
              child: FractionallySizedBox(
                heightFactor: frac,
                alignment: Alignment.bottomCenter,
                child: Container(
                  decoration: BoxDecoration(
                    color: color,
                    borderRadius: const BorderRadius.vertical(
                      top: Radius.circular(3),
                      bottom: Radius.circular(2),
                    ),
                  ),
                ),
              ),
            ),
          );
        }).toList(),
      ),
    );
  }
}

class MiniAreaSparkline extends StatelessWidget {
  final List<double> values;
  final Color color;

  const MiniAreaSparkline({
    super.key,
    required this.values,
    required this.color,
  });

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: 28,
      width: double.infinity,
      child: CustomPaint(
        painter: _SparklinePainter(
          values: values.isEmpty ? [0, 1, 1, 2, 1.5, 3] : values,
          color: color,
        ),
      ),
    );
  }
}

class _SparklinePainter extends CustomPainter {
  final List<double> values;
  final Color color;

  _SparklinePainter({required this.values, required this.color});

  @override
  void paint(Canvas canvas, Size size) {
    if (values.length < 2) return;
    final maxVal = values.fold<double>(1, (m, v) => math.max(m, v));
    final minVal = values.fold<double>(values.first, (m, v) => math.min(m, v));
    final range = math.max(1.0, maxVal - minVal);

    final points = <Offset>[];
    for (int i = 0; i < values.length; i++) {
      final x = (i / (values.length - 1)) * size.width;
      final norm = (values[i] - minVal) / range;
      final y = size.height - 4 - norm * (size.height - 8);
      points.add(Offset(x, y));
    }

    final linePath = Path()..moveTo(points.first.dx, points.first.dy);
    for (int i = 0; i < points.length - 1; i++) {
      final p0 = points[i];
      final p1 = points[i + 1];
      final cx = (p0.dx + p1.dx) / 2;
      linePath.cubicTo(cx, p0.dy, cx, p1.dy, p1.dx, p1.dy);
    }

    final fillPath = Path.from(linePath)
      ..lineTo(size.width, size.height)
      ..lineTo(0, size.height)
      ..close();

    final fillPaint = Paint()
      ..shader = LinearGradient(
        begin: Alignment.topCenter,
        end: Alignment.bottomCenter,
        colors: [color.withValues(alpha: 0.28), color.withValues(alpha: 0.02)],
      ).createShader(Rect.fromLTWH(0, 0, size.width, size.height));

    canvas.drawPath(fillPath, fillPaint);

    final strokePaint = Paint()
      ..color = color
      ..strokeWidth = 2.0
      ..style = PaintingStyle.stroke
      ..strokeCap = StrokeCap.round;

    canvas.drawPath(linePath, strokePaint);
  }

  @override
  bool shouldRepaint(covariant _SparklinePainter oldDelegate) =>
      oldDelegate.values != values || oldDelegate.color != color;
}

class AttendanceTrendPoint {
  final String label;
  final int present;
  final int late;

  const AttendanceTrendPoint({
    required this.label,
    required this.present,
    required this.late,
  });
}

class AttendanceActivityChart extends StatelessWidget {
  final List<AttendanceTrendPoint> points;

  const AttendanceActivityChart({super.key, required this.points});

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: 165,
      width: double.infinity,
      child: CustomPaint(
        painter: _AttendanceActivityPainter(points: points),
      ),
    );
  }
}

class _AttendanceActivityPainter extends CustomPainter {
  final List<AttendanceTrendPoint> points;

  _AttendanceActivityPainter({required this.points});

  @override
  void paint(Canvas canvas, Size size) {
    if (points.isEmpty) return;

    const leftPad = 28.0;
    const rightPad = 12.0;
    const topPad = 12.0;
    const bottomPad = 24.0;

    final chartW = size.width - leftPad - rightPad;
    final chartH = size.height - topPad - bottomPad;

    int maxVal = 5;
    for (final p in points) {
      if (p.present > maxVal) maxVal = p.present;
      if (p.late > maxVal) maxVal = p.late;
    }
    final yMax = ((maxVal / 5).ceil() * 5).clamp(5, 10000);

    final gridPaint = Paint()
      ..color = const Color(0xFFE2E8F0)
      ..strokeWidth = 1;

    final textPainter = TextPainter(textDirection: TextDirection.ltr);

    // Horizontal gridlines & Y labels (0, mid, max)
    for (final ratio in [0.0, 0.5, 1.0]) {
      final y = topPad + chartH - ratio * chartH;
      canvas.drawLine(
        Offset(leftPad, y),
        Offset(size.width - rightPad, y),
        gridPaint,
      );
      final labelVal = (yMax * ratio).round().toString();
      textPainter.text = TextSpan(
        text: labelVal,
        style: const TextStyle(color: Color(0xFF94A3B8), fontSize: 10),
      );
      textPainter.layout();
      textPainter.paint(
        canvas,
        Offset(leftPad - textPainter.width - 6, y - textPainter.height / 2),
      );
    }

    final span = math.max(1, points.length - 1);
    final presentPts = <Offset>[];
    final latePts = <Offset>[];

    for (int i = 0; i < points.length; i++) {
      final x = leftPad + (points.length == 1 ? chartW / 2 : (i / span) * chartW);
      final yp = topPad + chartH - (points[i].present / yMax) * chartH;
      final yl = topPad + chartH - (points[i].late / yMax) * chartH;
      presentPts.add(Offset(x, yp));
      latePts.add(Offset(x, yl));
    }

    // Present area fill
    final presentPath = Path()..moveTo(presentPts.first.dx, presentPts.first.dy);
    for (int i = 1; i < presentPts.length; i++) {
      presentPath.lineTo(presentPts[i].dx, presentPts[i].dy);
    }
    final areaPath = Path.from(presentPath)
      ..lineTo(presentPts.last.dx, topPad + chartH)
      ..lineTo(presentPts.first.dx, topPad + chartH)
      ..close();

    canvas.drawPath(
      areaPath,
      Paint()
        ..shader = LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [
            const Color(0xFF10B981).withValues(alpha: 0.25),
            const Color(0xFF10B981).withValues(alpha: 0.02),
          ],
        ).createShader(Rect.fromLTWH(leftPad, topPad, chartW, chartH)),
    );

    // Present line
    canvas.drawPath(
      presentPath,
      Paint()
        ..color = const Color(0xFF10B981)
        ..strokeWidth = 2.4
        ..style = PaintingStyle.stroke,
    );

    // Late dashed line
    final latePaint = Paint()
      ..color = const Color(0xFFF59E0B)
      ..strokeWidth = 2.0
      ..style = PaintingStyle.stroke;

    for (int i = 0; i < latePts.length - 1; i++) {
      _drawDashedLine(canvas, latePts[i], latePts[i + 1], latePaint);
    }

    // Dots & X-axis labels
    final step = points.length > 10 ? (points.length / 6).ceil() : 1;
    for (int i = 0; i < points.length; i++) {
      // Present dot
      canvas.drawCircle(
        presentPts[i],
        4,
        Paint()..color = const Color(0xFF10B981),
      );
      canvas.drawCircle(
        presentPts[i],
        4,
        Paint()
          ..color = Colors.white
          ..style = PaintingStyle.stroke
          ..strokeWidth = 1.5,
      );

      // Late dot
      canvas.drawCircle(
        latePts[i],
        3,
        Paint()..color = const Color(0xFFF59E0B),
      );

      if (i % step == 0 || i == points.length - 1) {
        textPainter.text = TextSpan(
          text: points[i].label,
          style: const TextStyle(color: Color(0xFF64748B), fontSize: 10),
        );
        textPainter.layout();
        final labelX = (presentPts[i].dx - textPainter.width / 2)
            .clamp(0.0, size.width - textPainter.width);
        textPainter.paint(canvas, Offset(labelX, topPad + chartH + 6));
      }
    }
  }

  void _drawDashedLine(Canvas canvas, Offset p1, Offset p2, Paint paint) {
    const dashWidth = 4.0;
    const dashSpace = 3.0;
    final dx = p2.dx - p1.dx;
    final dy = p2.dy - p1.dy;
    final dist = math.sqrt(dx * dx + dy * dy);
    if (dist == 0) return;
    final ux = dx / dist;
    final uy = dy / dist;
    double progress = 0;
    while (progress < dist) {
      final start = Offset(p1.dx + ux * progress, p1.dy + uy * progress);
      final endDist = math.min(progress + dashWidth, dist);
      final end = Offset(p1.dx + ux * endDist, p1.dy + uy * endDist);
      canvas.drawLine(start, end, paint);
      progress += dashWidth + dashSpace;
    }
  }

  @override
  bool shouldRepaint(covariant _AttendanceActivityPainter oldDelegate) =>
      oldDelegate.points != points;
}

class DonutSegment {
  final String label;
  final int value;
  final Color color;

  const DonutSegment({
    required this.label,
    required this.value,
    required this.color,
  });
}

class AttendanceDonutChart extends StatelessWidget {
  final int total;
  final List<DonutSegment> segments;

  const AttendanceDonutChart({
    super.key,
    required this.total,
    required this.segments,
  });

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: 112,
      height: 112,
      child: Stack(
        alignment: Alignment.center,
        children: [
          CustomPaint(
            size: const Size(112, 112),
            painter: _DonutPainter(segments: segments),
          ),
          Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(
                '$total',
                style: const TextStyle(
                  fontSize: 20,
                  fontWeight: FontWeight.w800,
                  color: Color(0xFF0F172A),
                ),
              ),
              const Text(
                'TOTAL',
                style: TextStyle(
                  fontSize: 9,
                  fontWeight: FontWeight.w700,
                  color: Color(0xFF64748B),
                  letterSpacing: 0.6,
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _DonutPainter extends CustomPainter {
  final List<DonutSegment> segments;

  _DonutPainter({required this.segments});

  @override
  void paint(Canvas canvas, Size size) {
    const strokeWidth = 15.0;
    final rect = Rect.fromLTWH(
      strokeWidth / 2,
      strokeWidth / 2,
      size.width - strokeWidth,
      size.height - strokeWidth,
    );

    final bgPaint = Paint()
      ..color = const Color(0xFFF1F5F9)
      ..style = PaintingStyle.stroke
      ..strokeWidth = strokeWidth;
    canvas.drawArc(rect, 0, math.pi * 2, false, bgPaint);

    final active = segments.where((s) => s.value > 0).toList();
    final sum = active.fold<int>(0, (acc, s) => acc + s.value);
    if (sum == 0) return;

    double startAngle = -math.pi / 2;
    for (final seg in active) {
      final sweep = (seg.value / sum) * math.pi * 2;
      final paint = Paint()
        ..color = seg.color
        ..style = PaintingStyle.stroke
        ..strokeWidth = strokeWidth
        ..strokeCap = StrokeCap.butt;
      canvas.drawArc(rect, startAngle, sweep, false, paint);
      startAngle += sweep;
    }
  }

  @override
  bool shouldRepaint(covariant _DonutPainter oldDelegate) =>
      oldDelegate.segments != segments;
}
