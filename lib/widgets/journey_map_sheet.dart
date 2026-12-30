import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_map_cancellable_tile_provider/flutter_map_cancellable_tile_provider.dart';
import 'package:http/http.dart' as http;
import 'package:latlong2/latlong.dart';
import '../models/regularization_models.dart';
import '../theme/app_theme.dart';

Future<void> showJourneyMapSheet(
  BuildContext context, {
  required RegularizationRecord record,
}) {
  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    backgroundColor: Colors.transparent,
    builder: (_) => _JourneyMapSheet(record: record),
  );
}

class _JourneyMapSheet extends StatefulWidget {
  final RegularizationRecord record;

  const _JourneyMapSheet({required this.record});

  @override
  State<_JourneyMapSheet> createState() => _JourneyMapSheetState();
}

class _JourneyMapSheetState extends State<_JourneyMapSheet>
    with TickerProviderStateMixin {
  final MapController _mapController = MapController();
  AnimationController? _flyController;
  List<LatLng> _routePoints = [];
  double _zoom = 15;

  @override
  void dispose() {
    _flyController?.dispose();
    super.dispose();
  }

  void _animateTo(LatLng dest, double destZoom) {
    _flyController?.stop();
    _flyController?.dispose();
    final latTween = Tween<double>(
        begin: _mapController.camera.center.latitude, end: dest.latitude);
    final lngTween = Tween<double>(
        begin: _mapController.camera.center.longitude, end: dest.longitude);
    final zoomTween =
        Tween<double>(begin: _mapController.camera.zoom, end: destZoom);

    final controller = AnimationController(
        duration: const Duration(milliseconds: 650), vsync: this);
    _flyController = controller;
    final animation =
        CurvedAnimation(parent: controller, curve: Curves.easeInOutCubic);

    controller.addListener(() {
      _mapController.move(
        LatLng(latTween.evaluate(animation), lngTween.evaluate(animation)),
        zoomTween.evaluate(animation),
      );
    });
    controller.forward();
  }

  List<LatLng> get _waypoints {
    final r = widget.record;
    if (r.journeyBreadcrumbs.length >= 2) {
      return r.journeyBreadcrumbs
          .map((p) => LatLng(p['lat']!, p['lng']!))
          .toList();
    }
    final pts = <LatLng>[];
    if (r.startLat != null && r.startLng != null) {
      pts.add(LatLng(r.startLat!, r.startLng!));
    }
    if (r.endLat != null && r.endLng != null) {
      pts.add(LatLng(r.endLat!, r.endLng!));
    }
    return pts;
  }

  @override
  void initState() {
    super.initState();
    _routePoints = _waypoints;
    _fetchRoadRoute();
  }

  Future<void> _fetchRoadRoute() async {
    final pts = _waypoints;
    if (pts.length < 2) return;
    try {
      final coords = pts.map((p) => '${p.longitude},${p.latitude}').join(';');
      final uri = Uri.parse(
        'https://router.project-osrm.org/route/v1/driving/$coords?overview=full&geometries=geojson',
      );
      final res = await http.get(uri).timeout(const Duration(seconds: 6));
      if (res.statusCode == 200) {
        final data = jsonDecode(res.body) as Map<String, dynamic>;
        final routes = data['routes'] as List?;
        if (routes != null && routes.isNotEmpty) {
          final rawCoords = routes[0]['geometry']?['coordinates'] as List?;
          if (rawCoords != null && rawCoords.length >= 2 && mounted) {
            final loaded = rawCoords
                .map((c) => LatLng((c[1] as num).toDouble(), (c[0] as num).toDouble()))
                .toList();
            setState(() {
              _routePoints = loaded;
            });
            try {
              final bounds = LatLngBounds.fromPoints(loaded);
              if ((bounds.north - bounds.south).abs() > 0.0002 ||
                  (bounds.east - bounds.west).abs() > 0.0002) {
                _mapController.fitCamera(
                  CameraFit.bounds(
                    bounds: bounds,
                    padding: const EdgeInsets.all(40),
                  ),
                );
              }
            } catch (_) {}
          }
        }
      }
    } catch (_) {
      // Keep direct waypoints polyline on network failure
    }
  }

  Widget _buildPin(String label, Color bg) {
    return Container(
      decoration: BoxDecoration(
        color: bg,
        shape: BoxShape.circle,
        border: Border.all(color: Colors.white, width: 2.5),
        boxShadow: const [
          BoxShadow(color: Colors.black38, blurRadius: 6, offset: Offset(0, 2)),
        ],
      ),
      alignment: Alignment.center,
      child: Text(
        label,
        style: const TextStyle(
          color: Colors.white,
          fontWeight: FontWeight.w900,
          fontSize: 12,
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final r = widget.record;
    final pts = _waypoints;
    final center = pts.isNotEmpty
        ? pts.first
        : const LatLng(22.3072, 73.1812);

    final markers = <Marker>[];
    if (r.startLat != null && r.startLng != null) {
      markers.add(
        Marker(
          point: LatLng(r.startLat!, r.startLng!),
          width: 28,
          height: 28,
          child: _buildPin('S', const Color(0xFF16A34A)),
        ),
      );
    }
    if (r.endLat != null && r.endLng != null) {
      markers.add(
        Marker(
          point: LatLng(r.endLat!, r.endLng!),
          width: 28,
          height: 28,
          child: _buildPin('E', const Color(0xFFE11D48)),
        ),
      );
    }

    return Container(
      height: MediaQuery.of(context).size.height * 0.88,
      decoration: const BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
      ),
      child: SafeArea(
        top: false,
        child: Column(
          children: [
            const SizedBox(height: 10),
            Container(
              width: 40,
              height: 4,
              decoration: BoxDecoration(
                color: const Color(0xFFCBD5E1),
                borderRadius: BorderRadius.circular(2),
              ),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(10, 6, 14, 8),
              child: Row(
                children: [
                  IconButton(
                    onPressed: () => Navigator.of(context).pop(),
                    icon: const Icon(Icons.close_rounded),
                  ),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        const Text(
                          'Route Map',
                          style: TextStyle(
                            fontSize: 16,
                            fontWeight: FontWeight.w800,
                            color: AppTheme.textPrimary,
                          ),
                        ),
                        Text(
                          '${r.startDestination.isNotEmpty ? r.startDestination : 'Start'} → ${r.finalDestination.isNotEmpty ? r.finalDestination : 'Destination'}',
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            fontSize: 11.5,
                            color: AppTheme.textSecondary,
                          ),
                        ),
                      ],
                    ),
                  ),
                  if (r.distanceKm != null)
                    Container(
                      padding: const EdgeInsets.symmetric(
                          horizontal: 10, vertical: 5),
                      decoration: BoxDecoration(
                        color: const Color(0xFFF0FDFA),
                        borderRadius: BorderRadius.circular(12),
                        border: Border.all(color: const Color(0xFF99F6E4)),
                      ),
                      child: Text(
                        '${r.distanceKm!.toStringAsFixed(2)} km',
                        style: const TextStyle(
                          fontSize: 11.5,
                          fontWeight: FontWeight.w800,
                          color: Color(0xFF0F766E),
                        ),
                      ),
                    ),
                ],
              ),
            ),
            Expanded(
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 14),
                child: ClipRRect(
                  borderRadius: BorderRadius.circular(16),
                  child: Stack(
                    children: [
                      FlutterMap(
                        mapController: _mapController,
                        options: MapOptions(
                          initialCenter: center,
                          initialZoom: _zoom,
                          onPositionChanged: (pos, _) {
                            _zoom = pos.zoom;
                          },
                        ),
                        children: [
                          TileLayer(
                            tileProvider: CancellableNetworkTileProvider(),
                            urlTemplate:
                                'https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}',
                            userAgentPackageName: 'com.crudex.hr_mobile_app',
                          ),
                          TileLayer(
                            tileProvider: CancellableNetworkTileProvider(),
                            urlTemplate:
                                'https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/{z}/{y}/{x}',
                            userAgentPackageName: 'com.crudex.hr_mobile_app',
                          ),
                          TileLayer(
                            tileProvider: CancellableNetworkTileProvider(),
                            urlTemplate:
                                'https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/{z}/{y}/{x}',
                            userAgentPackageName: 'com.crudex.hr_mobile_app',
                          ),
                          if (_routePoints.length >= 2)
                            PolylineLayer(
                              polylines: [
                                Polyline(
                                  points: _routePoints,
                                  strokeWidth: 4.5,
                                  color: const Color(0xFF0EA5E9),
                                ),
                              ],
                            ),
                          MarkerLayer(markers: markers),
                        ],
                      ),
                      // Zoom +/- Controls
                      Positioned(
                        top: 10,
                        right: 10,
                        child: Column(
                          children: [
                            Material(
                              color: Colors.white,
                              borderRadius: BorderRadius.circular(8),
                              elevation: 2,
                              child: InkWell(
                                borderRadius: BorderRadius.circular(8),
                                onTap: () => _mapController.move(
                                  _mapController.camera.center,
                                  (_zoom + 1).clamp(3, 19),
                                ),
                                child: const Padding(
                                  padding: EdgeInsets.all(6),
                                  child: Icon(Icons.add, size: 18),
                                ),
                              ),
                            ),
                            const SizedBox(height: 6),
                            Material(
                              color: Colors.white,
                              borderRadius: BorderRadius.circular(8),
                              elevation: 2,
                              child: InkWell(
                                borderRadius: BorderRadius.circular(8),
                                onTap: () => _mapController.move(
                                  _mapController.camera.center,
                                  (_zoom - 1).clamp(3, 19),
                                ),
                                child: const Padding(
                                  padding: EdgeInsets.all(6),
                                  child: Icon(Icons.remove, size: 18),
                                ),
                              ),
                            ),
                          ],
                        ),
                      ),
                      // Legend Pill
                      Positioned(
                        bottom: 10,
                        left: 10,
                        child: Container(
                          padding: const EdgeInsets.symmetric(
                              horizontal: 10, vertical: 6),
                          decoration: BoxDecoration(
                            color: Colors.black.withValues(alpha: 0.72),
                            borderRadius: BorderRadius.circular(10),
                          ),
                          child: const Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              CircleAvatar(
                                  radius: 4.5,
                                  backgroundColor: Color(0xFF22C55E)),
                              SizedBox(width: 5),
                              Text('Start',
                                  style: TextStyle(
                                      color: Colors.white,
                                      fontSize: 11,
                                      fontWeight: FontWeight.w700)),
                              SizedBox(width: 10),
                              CircleAvatar(
                                  radius: 4.5,
                                  backgroundColor: Color(0xFFF43F5E)),
                              SizedBox(width: 5),
                              Text('End',
                                  style: TextStyle(
                                      color: Colors.white,
                                      fontSize: 11,
                                      fontWeight: FontWeight.w700)),
                            ],
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
            // Start & End Address Cards
            Padding(
              padding: const EdgeInsets.fromLTRB(14, 10, 14, 12),
              child: Row(
                children: [
                  Expanded(
                    child: InkWell(
                      borderRadius: BorderRadius.circular(12),
                      onTap: (r.startLat != null && r.startLng != null)
                          ? () => _animateTo(LatLng(r.startLat!, r.startLng!), 17)
                          : null,
                      child: Container(
                        padding: const EdgeInsets.all(10),
                        decoration: BoxDecoration(
                          color: const Color(0xFFF0FDF4),
                          borderRadius: BorderRadius.circular(12),
                          border: Border.all(color: const Color(0xFFBBF7D0)),
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            const Text('START',
                                style: TextStyle(
                                    fontSize: 10,
                                    fontWeight: FontWeight.w800,
                                    color: Color(0xFF15803D))),
                            const SizedBox(height: 2),
                            Text(
                              r.startAddress.isNotEmpty
                                  ? r.startAddress
                                  : (r.startDestination.isNotEmpty
                                      ? r.startDestination
                                      : '—'),
                              maxLines: 2,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                  fontSize: 11.5,
                                  fontWeight: FontWeight.w600,
                                  color: AppTheme.textPrimary),
                            ),
                          ],
                        ),
                      ),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: InkWell(
                      borderRadius: BorderRadius.circular(12),
                      onTap: (r.endLat != null && r.endLng != null)
                          ? () => _animateTo(LatLng(r.endLat!, r.endLng!), 17)
                          : null,
                      child: Container(
                        padding: const EdgeInsets.all(10),
                        decoration: BoxDecoration(
                          color: const Color(0xFFFFF1F2),
                          borderRadius: BorderRadius.circular(12),
                          border: Border.all(color: const Color(0xFFFECDD3)),
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            const Text('END',
                                style: TextStyle(
                                    fontSize: 10,
                                    fontWeight: FontWeight.w800,
                                    color: Color(0xFFBE123C))),
                            const SizedBox(height: 2),
                            Text(
                              r.endAddress.isNotEmpty
                                  ? r.endAddress
                                  : (r.finalDestination.isNotEmpty
                                      ? r.finalDestination
                                      : '—'),
                              maxLines: 2,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                  fontSize: 11.5,
                                  fontWeight: FontWeight.w600,
                                  color: AppTheme.textPrimary),
                            ),
                          ],
                        ),
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}
