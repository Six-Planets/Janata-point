package com.janata.servicepoint.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.LocationManager
import android.net.Uri
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.data.DEFAULT_DHAKA
import com.janata.servicepoint.data.LatLng
import com.janata.servicepoint.ui.theme.Emerald600
import com.janata.servicepoint.ui.theme.LocalI18n
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

data class MapPin(
    val lat: Double,
    val lng: Double,
    val color: Color = Emerald600,
    val label: String? = null,
    val pulse: Boolean = false,
)

private val tileCache = object : LruCache<String, ImageBitmap>(96) {}

private fun lonToTileX(lon: Double, zoom: Int): Double =
    ((lon + 180.0) / 360.0) * (1 shl zoom)

private fun latToTileY(lat: Double, zoom: Int): Double {
    val rad = lat.coerceIn(-85.05, 85.05) * PI / 180.0
    return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * (1 shl zoom)
}

private fun tileXToLon(x: Double, zoom: Int): Double =
    x / (1 shl zoom) * 360.0 - 180.0

private fun tileYToLat(y: Double, zoom: Int): Double {
    val n = PI - 2.0 * PI * y / (1 shl zoom)
    return 180.0 / PI * atan(sinh(n))
}

/**
 * Pure Jetpack Compose OpenStreetMap view with pan/zoom, tap-to-pick pin, live pulsing markers,
 * GPS location button, Google Maps directions handoff, and rich offline / @Preview street canvas.
 */
@Composable
fun OsmMapCard(
    pins: List<MapPin>,
    modifier: Modifier = Modifier,
    center: LatLng? = null,
    height: Dp = 230.dp,
    onPick: ((LatLng) -> Unit)? = null,
    showMyLocationButton: Boolean = onPick != null,
    directionsTarget: LatLng? = null,
) {
    val i18n = LocalI18n.current
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val scope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()

    var zoom by remember { mutableIntStateOf(15) }
    var viewCenter by remember {
        mutableStateOf(center ?: pins.firstOrNull()?.let { LatLng(it.lat, it.lng) } ?: DEFAULT_DHAKA)
    }
    var canvasSize by remember { mutableStateOf(IntSize(800, 500)) }
    var tileTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(center?.lat, center?.lng) {
        if (center != null) viewCenter = center
    }

    LaunchedEffect(pins.size) {
        if (pins.size >= 2) {
            val avgLat = pins.map { it.lat }.average()
            val avgLng = pins.map { it.lng }.average()
            viewCenter = LatLng(avgLat, avgLng)
            val span = maxOf(
                pins.maxOf { it.lat } - pins.minOf { it.lat },
                pins.maxOf { it.lng } - pins.minOf { it.lng }
            )
            zoom = when {
                span > 0.08 -> 12
                span > 0.03 -> 13
                span > 0.012 -> 14
                else -> 15
            }
        } else if (pins.size == 1 && center == null) {
            viewCenter = LatLng(pins[0].lat, pins[0].lng)
        }
    }

    // Fetch visible OSM tiles into LruCache when live
    LaunchedEffect(viewCenter, zoom, canvasSize, isPreview) {
        if (isPreview || canvasSize.width <= 0) return@LaunchedEffect
        val tilePx = 256.0
        val cx = lonToTileX(viewCenter.lng, zoom)
        val cy = latToTileY(viewCenter.lat, zoom)
        val halfCols = (canvasSize.width / tilePx / 2.0).toInt() + 1
        val halfRows = (canvasSize.height / tilePx / 2.0).toInt() + 1
        val maxIdx = (1 shl zoom) - 1
        for (dx in -halfCols..halfCols) {
            for (dy in -halfRows..halfRows) {
                val tx = (floor(cx).toInt() + dx).coerceIn(0, maxIdx)
                val ty = (floor(cy).toInt() + dy).coerceIn(0, maxIdx)
                val key = "$zoom/$tx/$ty"
                if (tileCache.get(key) == null) {
                    launch(Dispatchers.IO) {
                        runCatching {
                            val req = Request.Builder()
                                .url("https://tile.openstreetmap.org/$key.png")
                                .header("User-Agent", "JanataServicePointAndroid/1.0")
                                .build()
                            ApiClient.httpClient.newCall(req).execute().use { r ->
                                if (r.isSuccessful) {
                                    val bytes = r.body?.bytes()
                                    if (bytes != null) {
                                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                        if (bmp != null) {
                                            tileCache.put(key, bmp)
                                            withContext(Dispatchers.Main) { tileTick++ }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { res ->
        if (res.values.any { it }) {
            scope.launch {
                getDeviceLocation(context)?.let { loc ->
                    viewCenter = loc
                    onPick?.invoke(loc)
                }
            }
        }
    }

    val pulseTrans = rememberInfiniteTransition(label = "pinPulse")
    val pulseRadius by pulseTrans.animateFloat(
        initialValue = 12f,
        targetValue = 28f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulseR"
    )
    val pulseAlpha by pulseTrans.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulseA"
    )

    val isDark = i18n.isDark
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(18.dp))
            .onSizeChanged { canvasSize = it }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(zoom) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val tilePx = 256.0
                        val cx = lonToTileX(viewCenter.lng, zoom) - dragAmount.x / tilePx
                        val cy = latToTileY(viewCenter.lat, zoom) - dragAmount.y / tilePx
                        viewCenter = LatLng(
                            lat = tileYToLat(cy, zoom).coerceIn(-84.0, 84.0),
                            lng = tileXToLon(cx, zoom).coerceIn(-179.9, 179.9)
                        )
                    }
                }
                .pointerInput(zoom, onPick != null) {
                    if (onPick != null) {
                        detectTapGestures { tap ->
                            val tilePx = 256.0
                            val cx = lonToTileX(viewCenter.lng, zoom) + (tap.x - size.width / 2f) / tilePx
                            val cy = latToTileY(viewCenter.lat, zoom) + (tap.y - size.height / 2f) / tilePx
                            onPick(LatLng(tileYToLat(cy, zoom), tileXToLon(cx, zoom)))
                        }
                    }
                }
        ) {
            // Read tileTick so newly fetched tiles trigger redraw
            val unusedTick = tileTick
            if (unusedTick < 0) return@Canvas

            // 1. Stylized architectural vector background (always looks crisp in @Preview & while tiles stream)
            val landColor = if (isDark) Color(0xFF10201E) else Color(0xFFEAF2EF)
            val blockColor = if (isDark) Color(0xFF152926) else Color(0xFFF4F8F6)
            val roadMajor = if (isDark) Color(0xFF24423E) else Color(0xFFD5E4DF)
            val roadMinor = if (isDark) Color(0xFF1B3330) else Color(0xFFE1ECE8)
            val parkTint = if (isDark) Color(0xFF123027) else Color(0xFFD9F2E6)

            drawRect(color = landColor)
            val step = 64.dp.toPx()
            var gx = (-(lonToTileX(viewCenter.lng, zoom) * 256.0) % step).toFloat()
            while (gx < size.width) {
                drawLine(roadMinor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 2.dp.toPx())
                gx += step
            }
            var gy = (-(latToTileY(viewCenter.lat, zoom) * 256.0) % step).toFloat()
            while (gy < size.height) {
                drawLine(roadMinor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 2.dp.toPx())
                gy += step
            }
            // Park & boulevard accents for offline/preview elegance
            drawCircle(color = parkTint, radius = size.minDimension * 0.28f, center = Offset(size.width * 0.22f, size.height * 0.72f))
            drawCircle(color = blockColor, radius = size.minDimension * 0.18f, center = Offset(size.width * 0.78f, size.height * 0.25f))
            drawLine(roadMajor, Offset(0f, size.height * 0.62f), Offset(size.width, size.height * 0.28f), strokeWidth = 6.dp.toPx())
            drawLine(roadMajor, Offset(size.width * 0.34f, 0f), Offset(size.width * 0.58f, size.height), strokeWidth = 5.dp.toPx())

            // 2. Real OpenStreetMap tiles
            val tilePx = 256.0
            val cx = lonToTileX(viewCenter.lng, zoom)
            val cy = latToTileY(viewCenter.lat, zoom)
            val halfCols = (size.width / tilePx / 2.0).toInt() + 1
            val halfRows = (size.height / tilePx / 2.0).toInt() + 1
            val maxIdx = (1 shl zoom) - 1
            for (dx in -halfCols..halfCols) {
                for (dy in -halfRows..halfRows) {
                    val tx = floor(cx).toInt() + dx
                    val ty = floor(cy).toInt() + dy
                    if (tx in 0..maxIdx && ty in 0..maxIdx) {
                        val bmp = tileCache.get("$zoom/$tx/$ty")
                        if (bmp != null) {
                            val px = (size.width / 2.0 + (tx - cx) * tilePx).roundToInt()
                            val py = (size.height / 2.0 + (ty - cy) * tilePx).roundToInt()
                            drawImage(
                                image = bmp,
                                dstOffset = IntOffset(px, py),
                                dstSize = IntSize(256, 256),
                                alpha = if (isDark) 0.78f else 1f
                            )
                        }
                    }
                }
            }

            // Route dashed line if 2 pins (e.g. Customer + Live Worker)
            if (pins.size == 2) {
                val p0 = pins[0]
                val p1 = pins[1]
                val x0 = (size.width / 2.0 + (lonToTileX(p0.lng, zoom) - cx) * tilePx).toFloat()
                val y0 = (size.height / 2.0 + (latToTileY(p0.lat, zoom) - cy) * tilePx).toFloat()
                val x1 = (size.width / 2.0 + (lonToTileX(p1.lng, zoom) - cx) * tilePx).toFloat()
                val y1 = (size.height / 2.0 + (latToTileY(p1.lat, zoom) - cy) * tilePx).toFloat()
                drawLine(
                    color = Emerald600.copy(alpha = 0.75f),
                    start = Offset(x0, y0),
                    end = Offset(x1, y1),
                    strokeWidth = 3.5.dp.toPx()
                )
            }

            // 3. Pins + pulsing radar + labels
            pins.forEach { pin ->
                val px = (size.width / 2.0 + (lonToTileX(pin.lng, zoom) - cx) * tilePx).toFloat()
                val py = (size.height / 2.0 + (latToTileY(pin.lat, zoom) - cy) * tilePx).toFloat()
                if (px in -40f..(size.width + 40f) && py in -40f..(size.height + 40f)) {
                    if (pin.pulse) {
                        drawCircle(
                            color = pin.color.copy(alpha = pulseAlpha),
                            radius = pulseRadius.dp.toPx(),
                            center = Offset(px, py)
                        )
                    }
                    // Drop shadow
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.22f),
                        radius = 11.dp.toPx(),
                        center = Offset(px, py + 3.dp.toPx())
                    )
                    // Teardrop pointer
                    val tip = Path().apply {
                        moveTo(px - 8.dp.toPx(), py - 4.dp.toPx())
                        lineTo(px + 8.dp.toPx(), py - 4.dp.toPx())
                        lineTo(px, py + 8.dp.toPx())
                        close()
                    }
                    drawPath(tip, color = pin.color)
                    drawCircle(color = Color.White, radius = 11.dp.toPx(), center = Offset(px, py - 8.dp.toPx()))
                    drawCircle(color = pin.color, radius = 8.dp.toPx(), center = Offset(px, py - 8.dp.toPx()))
                    drawCircle(color = Color.White, radius = 3.dp.toPx(), center = Offset(px, py - 8.dp.toPx()))

                    if (!pin.label.isNullOrBlank()) {
                        val layout = textMeasurer.measure(
                            text = pin.label,
                            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        )
                        val bw = layout.size.width + 14.dp.toPx()
                        val bh = layout.size.height + 6.dp.toPx()
                        val bx = (px - bw / 2f).coerceIn(4f, (size.width - bw - 4f).coerceAtLeast(4f))
                        val by = (py - 26.dp.toPx() - bh).coerceAtLeast(4f)
                        drawRoundRect(
                            color = Color(0xD90F172A),
                            topLeft = Offset(bx, by),
                            size = androidx.compose.ui.geometry.Size(bw, bh),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx())
                        )
                        drawText(layout, topLeft = Offset(bx + 7.dp.toPx(), by + 3.dp.toPx()))
                    }
                }
            }
        }

        // Top-left interactive hint or coordinate badge
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            shadowElevation = 2.dp
        ) {
            Text(
                text = if (onPick != null) {
                    i18n.t("Tap map to place pin", "ম্যাপে ট্যাপ করে পিন বসান")
                } else {
                    "© OpenStreetMap"
                },
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Top-right GPS or Google Maps action
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showMyLocationButton) {
                FilledTonalButton(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED ||
                            ContextCompat.checkSelfPermission(
                                context, Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            scope.launch {
                                getDeviceLocation(context)?.let { loc ->
                                    viewCenter = loc
                                    onPick?.invoke(loc)
                                }
                            }
                        } else {
                            permLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(15.dp))
                    Text(
                        text = " " + i18n.t("My GPS", "আমার অবস্থান"),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            if (directionsTarget != null) {
                FilledTonalButton(
                    onClick = {
                        val uri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${directionsTarget.lat},${directionsTarget.lng}")
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(15.dp))
                    Text(" " + i18n.t("Maps", "দিকনির্দেশ"), style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Bottom-right Zoom +/- pill
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shadowElevation = 3.dp
        ) {
            Column {
                IconButton(
                    onClick = { zoom = (zoom + 1).coerceAtMost(18) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Zoom in", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { zoom = (zoom - 1).coerceAtLeast(10) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Zoom out", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
suspend fun getDeviceLocation(context: Context): LatLng? = withContext(Dispatchers.IO) {
    runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        val best = providers.mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time }
        best?.let { LatLng(it.latitude, it.longitude) }
    }.getOrNull()
}
