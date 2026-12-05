package com.hill.stride.ui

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
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.Overlay

/**
 * OpenStreetMap view showing a route. With [follow] the map keeps centered on the
 * latest point (live run); otherwise it zooms to fit the whole route once.
 */
@Composable
fun RouteMap(
    points: List<TrackPoint>,
    modifier: Modifier = Modifier,
    follow: Boolean,
    fallbackCenter: GeoPoint? = null,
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
            controller.setZoom(16.5)
            controller.setCenter(GeoPoint(51.5074, -0.1278))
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
            map.overlays.removeAll { it is Polyline || it is PositionDot }
            points.groupBy { it.segment }.values.forEach { seg ->
                if (seg.size >= 2) {
                    map.overlays.add(Polyline(map).apply {
                        setPoints(seg.map { GeoPoint(it.lat, it.lon) })
                        outlinePaint.color = AndroidColor.rgb(0xFF, 0x5A, 0x1F)
                        outlinePaint.strokeWidth = 12f
                        outlinePaint.isAntiAlias = true
                    })
                }
            }
            if (points.isNotEmpty()) {
                val last = points.last()
                map.overlays.add(PositionDot(GeoPoint(last.lat, last.lon)))
            }

            if (follow) {
                if (points.isNotEmpty()) {
                    val last = points.last()
                    map.controller.animateTo(GeoPoint(last.lat, last.lon))
                } else if (fallbackCenter != null && !holder.centeredOnFallback) {
                    map.controller.setCenter(fallbackCenter)
                    holder.centeredOnFallback = true
                }
            } else if (!holder.fitted && points.size >= 2) {
                holder.fitted = true
                val box = BoundingBox.fromGeoPointsSafe(points.map { GeoPoint(it.lat, it.lon) })
                val fit = { map.zoomToBoundingBox(box.increaseByScale(1.3f), false) }
                if (map.width > 0 && map.height > 0) fit()
                else map.addOnFirstLayoutListener { _, _, _, _, _ -> fit() }
            } else if (!holder.fitted && points.size == 1) {
                holder.fitted = true
                map.controller.setCenter(GeoPoint(points[0].lat, points[0].lon))
            }
            map.invalidate()
        },
    )
}

private class MapHolder {
    var fitted = false
    var centeredOnFallback = false
}

/** White dot with an orange ring marking the latest position. */
private class PositionDot(private val point: GeoPoint) : Overlay() {
    private val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
    }
    private val ring = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(0xFF, 0x5A, 0x1F)
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 8f
    }
    private val tmp = android.graphics.Point()

    override fun draw(canvas: android.graphics.Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        mapView.projection.toPixels(point, tmp)
        canvas.drawCircle(tmp.x.toFloat(), tmp.y.toFloat(), 18f, fill)
        canvas.drawCircle(tmp.x.toFloat(), tmp.y.toFloat(), 18f, ring)
    }
}
