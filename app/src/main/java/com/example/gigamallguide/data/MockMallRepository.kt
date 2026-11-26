package com.example.gigamallguide.data

import android.content.Context
import com.example.gigamallguide.model.ArchPolyline
import com.example.gigamallguide.model.Booth
import com.example.gigamallguide.model.BoothCategory
import com.example.gigamallguide.model.BoothStatus
import com.example.gigamallguide.model.FacilityMarker
import com.example.gigamallguide.model.FacilityMarkerType
import com.example.gigamallguide.model.FloorArchitecture
import com.example.gigamallguide.model.FloorMap
import com.example.gigamallguide.model.FloorZone
import com.example.gigamallguide.model.MallFloor
import com.example.gigamallguide.model.MapAnnotation
import com.example.gigamallguide.model.MapPoint
import org.json.JSONArray
import org.json.JSONObject

// Loads and caches GigaMall floor layouts, architecture vectors, and booth data from bundled JSON assets.
object MockMallRepository {

    private const val FLOORS_ASSET_FILE = "mall_floors.json"
    private const val ARCH_ASSET_FILE = "mall_architecture.json"
    private var cachedFloors: List<FloorMap>? = null

    fun getAllFloorMaps(context: Context): List<FloorMap> {
        cachedFloors?.let { return it }

        val archByFloor = loadArchitectureMap(context)
        val jsonText = context.assets.open(FLOORS_ASSET_FILE).bufferedReader().use { it.readText() }
        val floorsArray = JSONObject(jsonText).getJSONArray("floors")
        val floors = ArrayList<FloorMap>(floorsArray.length())

        for (i in 0 until floorsArray.length()) {
            floors.add(parseFloor(floorsArray.getJSONObject(i), archByFloor))
        }

        cachedFloors = floors
        return floors
    }

    private fun loadArchitectureMap(context: Context): Map<MallFloor, FloorArchitecture> {
        val text = context.assets.open(ARCH_ASSET_FILE).bufferedReader().use { it.readText() }
        val array = JSONObject(text).getJSONArray("floors")
        val result = HashMap<MallFloor, FloorArchitecture>(array.length())

        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val floor = MallFloor.valueOf(obj.getString("floor"))
            result[floor] = FloorArchitecture(
                outerRoads = parseArchPolylines(obj.optJSONArray("outerRoads")),
                voids = parsePolygonList(obj.optJSONArray("voids")),
                rooms = parsePolygonList(obj.optJSONArray("rooms")),
                walls = parseArchPolylines(obj.optJSONArray("walls")),
                details = parseArchPolylines(obj.optJSONArray("details")),
                markers = parseMarkers(obj.optJSONArray("markers")),
                annotations = parseAnnotations(obj.optJSONArray("annotations"))
            )
        }
        return result
    }

    private fun parseFloor(
        obj: JSONObject,
        archByFloor: Map<MallFloor, FloorArchitecture>
    ): FloorMap {
        val floor = MallFloor.valueOf(obj.getString("floor"))
        val width = obj.getDouble("width").toFloat()
        val height = obj.getDouble("height").toFloat()
        val outline = if (obj.has("outline")) parsePolygon(obj.getJSONArray("outline")) else emptyList()
        val boothsArray = obj.getJSONArray("booths")
        val booths = ArrayList<Booth>(boothsArray.length())

        for (i in 0 until boothsArray.length()) {
            booths.add(parseBooth(boothsArray.getJSONObject(i), floor))
        }

        return FloorMap(
            floor = floor,
            width = width,
            height = height,
            outline = outline,
            architecture = archByFloor[floor] ?: FloorArchitecture(),
            booths = booths
        )
    }

    private fun parseBooth(obj: JSONObject, floor: MallFloor): Booth {
        val category = BoothCategory.valueOf(obj.getString("category"))
        val polygon = parsePolygon(obj.getJSONArray("polygon"))
        val labelAnchor = if (obj.has("labelAnchor")) {
            val pt = obj.getJSONArray("labelAnchor")
            MapPoint(pt.getDouble(0).toFloat(), pt.getDouble(1).toFloat())
        } else {
            null
        }

        return Booth(
            id = obj.getString("id"),
            code = obj.getString("code"),
            name = obj.getString("name"),
            floor = floor,
            zone = FloorZone.valueOf(obj.getString("zone")),
            category = category,
            status = BoothStatus.valueOf(obj.getString("status")),
            isInteractiveStore = obj.optBoolean("isInteractiveStore", category != BoothCategory.UTILITY),
            description = obj.getString("description"),
            openingHours = obj.optString("openingHours", "09:30 - 22:00"),
            keywords = parseStringList(obj.optJSONArray("keywords")),
            polygon = polygon,
            labelAnchor = labelAnchor
        )
    }

    private fun parseArchPolylines(array: JSONArray?): List<ArchPolyline> {
        if (array == null) return emptyList()
        val list = ArrayList<ArchPolyline>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val pts = parsePolygon(obj.getJSONArray("pts"))
            if (pts.size >= 2) {
                list.add(ArchPolyline(pts, obj.optBoolean("closed", false)))
            }
        }
        return list
    }

    private fun parsePolygonList(array: JSONArray?): List<List<MapPoint>> {
        if (array == null) return emptyList()
        val list = ArrayList<List<MapPoint>>(array.length())
        for (i in 0 until array.length()) {
            val poly = parsePolygon(array.getJSONArray(i))
            if (poly.size >= 3) list.add(poly)
        }
        return list
    }

    private fun parseMarkers(array: JSONArray?): List<FacilityMarker> {
        if (array == null) return emptyList()
        val list = ArrayList<FacilityMarker>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(
                FacilityMarker(
                    type = FacilityMarkerType.valueOf(obj.getString("type")),
                    x = obj.getDouble("x").toFloat(),
                    y = obj.getDouble("y").toFloat()
                )
            )
        }
        return list
    }

    private fun parseAnnotations(array: JSONArray?): List<MapAnnotation> {
        if (array == null) return emptyList()
        val list = ArrayList<MapAnnotation>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(
                MapAnnotation(
                    text = obj.getString("text"),
                    x = obj.getDouble("x").toFloat(),
                    y = obj.getDouble("y").toFloat(),
                    angle = obj.optDouble("angle", 0.0).toFloat()
                )
            )
        }
        return list
    }

    private fun parsePolygon(array: JSONArray): List<MapPoint> {
        val points = ArrayList<MapPoint>(array.length())
        for (i in 0 until array.length()) {
            val pt = array.getJSONArray(i)
            points.add(MapPoint(pt.getDouble(0).toFloat(), pt.getDouble(1).toFloat()))
        }
        return points
    }

    private fun parseStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val list = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            list.add(array.getString(i))
        }
        return list
    }
}
