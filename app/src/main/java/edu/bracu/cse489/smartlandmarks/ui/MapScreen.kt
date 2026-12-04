package edu.bracu.cse489.smartlandmarks.ui

import android.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import edu.bracu.cse489.smartlandmarks.MainViewModel
import edu.bracu.cse489.smartlandmarks.R
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun MapScreen(
    viewModel: MainViewModel,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val landmarks by viewModel.landmarks.collectAsStateWithLifecycle()
    val mapHolder = remember { mutableStateOf<MapView?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapHolder.value?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapHolder.value?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapHolder.value?.onDetach()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                MapView(context).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    minZoomLevel = 4.0
                    maxZoomLevel = 20.0
                    controller.setZoom(7.0)
                    controller.setCenter(GeoPoint(23.6850, 90.3563))
                    mapHolder.value = this
                }
            },
            update = { map ->
                map.overlays.removeAll { it is Marker }

                val minScore = landmarks.minOfOrNull { it.score } ?: 0.0
                val maxScore = landmarks.maxOfOrNull { it.score } ?: 1.0

                landmarks.forEach { landmark ->
                    val ratio = if (maxScore > minScore) {
                        ((landmark.score - minScore) / (maxScore - minScore)).coerceIn(0.0, 1.0)
                    } else {
                        0.5
                    }
                    val hue = (120.0 * ratio).toFloat() // red -> yellow -> green
                    val tint = Color.HSVToColor(floatArrayOf(hue, 0.88f, 0.9f))
                    val icon = ContextCompat.getDrawable(context, R.drawable.ic_location_marker)
                        ?.let { DrawableCompat.wrap(it).mutate() }
                        ?.also { DrawableCompat.setTint(it, tint) }

                    Marker(map).apply {
                        position = GeoPoint(landmark.lat, landmark.lon)
                        title = landmark.title
                        snippet = buildString {
                            append("Score: ${"%.1f".format(landmark.score)}")
                            append("\nVisits: ${landmark.visitCount}")
                            landmark.avgDistance?.let { append("\nAvg distance: ${"%.1f m".format(it)}") }
                        }
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        if (icon != null) this.icon = icon
                    }.also(map.overlays::add)
                }
                map.invalidate()
            },
        )

        Text(
            text = "© OpenStreetMap contributors",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                    shape = MaterialTheme.shapes.small,
                )
                .padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}
