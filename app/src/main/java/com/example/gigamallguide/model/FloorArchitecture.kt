package com.example.gigamallguide.model

// Polyline or closed loop for static architectural floor vectors.
data class ArchPolyline(
    val points: List<MapPoint>,
    val closed: Boolean
)

// Types of facility markers rendered on the architectural floor base.
enum class FacilityMarkerType {
    ELEVATOR,
    ESCALATOR,
    TOILET,
    EXIT
}

// Icon anchor extracted from the official SVG floor plan.
data class FacilityMarker(
    val type: FacilityMarkerType,
    val x: Float,
    val y: Float
)

// Static map text label for outdoor roads and entrances.
data class MapAnnotation(
    val text: String,
    val x: Float,
    val y: Float,
    val angle: Float = 0f
)

// Static architectural vector layers rendered underneath and around interactive booths.
data class FloorArchitecture(
    val outerRoads: List<ArchPolyline> = emptyList(),
    val voids: List<List<MapPoint>> = emptyList(),
    val rooms: List<List<MapPoint>> = emptyList(),
    val walls: List<ArchPolyline> = emptyList(),
    val details: List<ArchPolyline> = emptyList(),
    val markers: List<FacilityMarker> = emptyList(),
    val annotations: List<MapAnnotation> = emptyList()
)
