package com.hill.stride.ui

import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Point
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hill.stride.data.TrackPoint
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline

/**
 * Dark-styled OpenStreetMap view showing a route. With [follow] the map glides to
 * the latest point (live run); otherwise it zooms once to fit the whole route.
 * Only new points are added on each update, so the live map stays smooth.
 */
@Composable
fun RouteMap(
    points: List<TrackPoint>,
    modifier: Modifier = Modifier,
    follow: Boolean,
    fallbackCenter: GeoPoint? = null,
    /** Shifts the followed point up by this many pixels (e.g. to sit above a bottom panel). */
    centerOffsetYPx: Int = 0,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val holder = remember { MapHolder() }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            isHorizontalMapRepetitionEnabled = false
            isVerticalMapRepetitionEnabled = false
            setBackgroundColor(AndroidColor.rgb(10, 12, 18))
            overlayManager.tilesOverlay.setColorFilter(darkMapFilter())
            overlayManager.tilesOverlay.setLoadingBackgroundColor(AndroidColor.rgb(236, 234, 228))
            overlayManager.tilesOverlay.setLoadingLineColor(AndroidColor.rgb(228, 226, 220))
            controller.setZoom(16.5)
            controller.setCenter(GeoPoint(51.5074, -0.1278))
            overlays.add(holder.dot)
        }
    }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        mapView.onResume()
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { mapView },
        update = { map ->
            if (holder.offsetY != centerOffsetYPx) {
                holder.offsetY = centerOffsetYPx
                map.setMapCenterOffset(0, centerOffsetYPx)
            }
            if (points.size < holder.drawnCount) {
                // A new run started: clear the old route.
                holder.lines.values.forEach { map.overlays.remove(it) }
                holder.lines.clear()
                holder.drawnCount = 0
                holder.fitted = false
            }
            if (points.size != holder.drawnCount) {
                for (i in holder.drawnCount until points.size) {
                    val p = points[i]
                    val line = holder.lines.getOrPut(p.segment) {
                        routeLine(map).also { map.overlays.add(map.overlays.size - 1, it) }
                    }
                    line.addPoint(GeoPoint(p.lat, p.lon))
                }
                holder.drawnCount = points.size
                val last = points.last()
                val lastGeo = GeoPoint(last.lat, last.lon)
                holder.dot.point = lastGeo

                if (follow) {
                    map.controller.animateTo(lastGeo, null, 900L)
                } else if (!holder.fitted) {
                    holder.fitted = true
                    if (points.size >= 2) {
                        val box = BoundingBox.fromGeoPointsSafe(points.map { GeoPoint(it.lat, it.lon) })
                        val fit = { map.zoomToBoundingBox(box.increaseByScale(1.35f), false) }
                        if (map.width > 0 && map.height > 0) fit()
                        else map.addOnFirstLayoutListener { _, _, _, _, _ -> fit() }
                    } else {
                        map.controller.setCenter(lastGeo)
                    }
                }
                map.invalidate()
            } else if (points.isEmpty() && follow && fallbackCenter != null && !holder.centeredOnFallback) {
                holder.centeredOnFallback = true
                map.controller.setCenter(fallbackCenter)
            }
        },
    )
}

private fun routeLine(map: MapView) = Polyline(map).apply {
    outlinePaint.apply {
        color = AndroidColor.rgb(0xFF, 0x6A, 0x3D)
        strokeWidth = 14f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isAntiAlias = true
        setShadowLayer(18f, 0f, 0f, AndroidColor.argb(170, 0xFF, 0x3D, 0x8B))
    }
}

/** Inverts and cools the standard OSM tiles into a dark map that suits the glass UI. */
private fun darkMapFilter(): ColorMatrixColorFilter {
    val invert = ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f,
        )
    )
    val desaturate = ColorMatrix().apply { setSaturation(0.25f) }
    val dim = ColorMatrix(
        floatArrayOf(
            0.72f, 0f, 0f, 0f, 0f,
            0f, 0.76f, 0f, 0f, 2f,
            0f, 0f, 0.88f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f,
        )
    )
    invert.postConcat(desaturate)
    invert.postConcat(dim)
    return ColorMatrixColorFilter(invert)
}

private class MapHolder {
    val lines = LinkedHashMap<Int, Polyline>()
    var drawnCount = 0
    var fitted = false
    var centeredOnFallback = false
    var offsetY = 0
    val dot = PositionDot()
}

/** Glowing dot marking the latest position. */
private class PositionDot : Overlay() {
    var point: GeoPoint? = null
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(70, 0xFF, 0x6A, 0x3D) }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(0xFF, 0x6A, 0x3D) }
    private val tmp = Point()

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        val p = point ?: return
        if (shadow) return
        mapView.projection.toPixels(p, tmp)
        val x = tmp.x.toFloat()
        val y = tmp.y.toFloat()
        canvas.drawCircle(x, y, 44f, halo)
        canvas.drawCircle(x, y, 20f, ring)
        canvas.drawCircle(x, y, 14f, core)
    }
}
