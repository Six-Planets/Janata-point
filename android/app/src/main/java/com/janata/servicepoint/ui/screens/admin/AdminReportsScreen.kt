package com.janata.servicepoint.ui.screens.admin

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.data.DailyReportPoint
import com.janata.servicepoint.data.ReportSummary
import com.janata.servicepoint.data.str
import com.janata.servicepoint.ui.components.BentoStatTile
import com.janata.servicepoint.ui.components.ErrorBanner
import com.janata.servicepoint.ui.components.JanataCard
import com.janata.servicepoint.ui.components.ShimmerListPlaceholder
import com.janata.servicepoint.ui.components.StarRatingRow
import com.janata.servicepoint.ui.theme.DangerRed
import com.janata.servicepoint.ui.theme.Emerald500
import com.janata.servicepoint.ui.theme.Emerald800
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.Royal600
import com.janata.servicepoint.ui.theme.formatMoney
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

@Composable
fun AdminReportsScreen(
    previewSummary: ReportSummary? = null,
    previewDaily: List<DailyReportPoint>? = null,
) {
    val i18n = LocalI18n.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val today = remember { LocalDate.now() }
    var from by remember { mutableStateOf(today.minusDays(29).toString()) }
    var to by remember { mutableStateOf(today.toString()) }

    var summary by remember { mutableStateOf(previewSummary) }
    var daily by remember { mutableStateOf(previewDaily ?: emptyList()) }
    var serviceRows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var workerRows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var cancelRows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(previewSummary == null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(from, to) {
        if (previewSummary != null) return@LaunchedEffect
        loading = true
        error = null
        try {
            val q = ApiClient.qs("from" to from, "to" to to)
            coroutineScope {
                val sumDef = async { ApiClient.getObj("/admin/reports/summary$q") }
                val dayDef = async { ApiClient.getArr("/admin/reports/daily$q") }
                val svcDef = async { ApiClient.getArr("/admin/reports/services$q") }
                val wrkDef = async { ApiClient.getArr("/admin/reports/workers$q") }
                val canDef = async { ApiClient.getArr("/admin/reports/cancellations$q") }

                val s = sumDef.await()
                summary = ReportSummary(
                    bookings = s.optInt("bookings"),
                    requested = s.optInt("requested"),
                    assigned = s.optInt("assigned"),
                    onTheWay = s.optInt("on_the_way"),
                    inProgress = s.optInt("in_progress"),
                    completed = s.optInt("completed"),
                    cancelled = s.optInt("cancelled"),
                    gross = s.optString("gross", "0"),
                    commission = s.optString("commission", "0"),
                    outstandingDues = s.optString("outstanding_dues", "0"),
                    newCustomers = s.optInt("new_customers"),
                    openComplaints = s.optInt("open_complaints"),
                    pendingListings = s.optInt("pending_listings"),
                    avgRating = s.str("avg_rating")
                )
                val dArr = dayDef.await()
                daily = List(dArr.length()) { idx ->
                    val r = dArr.getJSONObject(idx)
                    DailyReportPoint(
                        day = r.optString("day"),
                        bookings = r.optInt("bookings"),
                        completed = r.optInt("completed"),
                        gross = r.optString("gross", "0").toDoubleOrNull() ?: 0.0,
                        commission = r.optString("commission", "0").toDoubleOrNull() ?: 0.0
                    )
                }
                fun toList(a: JSONArray) = List(a.length()) { a.getJSONObject(it) }
                serviceRows = toList(svcDef.await())
                workerRows = toList(wrkDef.await())
                cancelRows = toList(canDef.await())
            }
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    fun shareCsv(kind: String) {
        scope.launch {
            try {
                val q = ApiClient.qs("from" to from, "to" to to)
                ApiClient.downloadAndShareCsv(context, "/admin/reports/$kind.csv$q", "janata-$kind-$from-to-$to.csv")
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    val presets = listOf(
        i18n.t("Today", "আজ") to (today.toString() to today.toString()),
        i18n.t("7 days", "৭ দিন") to (today.minusDays(6).toString() to today.toString()),
        i18n.t("30 days", "৩০ দিন") to (today.minusDays(29).toString() to today.toString()),
        i18n.t("This month", "এই মাস") to (today.withDayOfMonth(1).toString() to today.toString())
    )

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(text = i18n.t("Analytics & Reports", "আয় ও রিপোর্ট"), style = MaterialTheme.typography.headlineMedium)
            FilledTonalButton(onClick = { shareCsv("summary") }, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("CSV")
            }
        }

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { (label, pair) ->
                FilterChip(
                    selected = from == pair.first && to == pair.second,
                    onClick = { from = pair.first; to = pair.second },
                    label = { Text(label) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = from, onValueChange = { from = it }, label = { Text(i18n.t("From", "থেকে")) }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
            OutlinedTextField(value = to, onValueChange = { to = it }, label = { Text(i18n.t("To", "পর্যন্ত")) }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
        }

        ErrorBanner(error)

        val s = summary
        if (loading && s == null) {
            ShimmerListPlaceholder(4)
        } else if (s != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BentoStatTile(label = i18n.t("Your Commission", "আপনার কমিশন"), value = formatMoney(s.commission), accent = true, modifier = Modifier.weight(1f))
                BentoStatTile(label = i18n.t("Gross Job Value", "কাজের মোট মূল্য"), value = formatMoney(s.gross), modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BentoStatTile(
                    label = i18n.t("Workers Owe You", "কর্মীদের কাছে পাওনা"),
                    value = formatMoney(s.outstandingDues),
                    warn = (s.outstandingDues.toDoubleOrNull() ?: 0.0) > 0.0,
                    modifier = Modifier.weight(1f)
                )
                BentoStatTile(label = i18n.t("Bookings / Done", "বুকিং / সম্পন্ন"), value = "${s.bookings} / ${s.completed}", modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BentoStatTile(label = i18n.t("New Customers", "নতুন গ্রাহক"), value = "${s.newCustomers}", modifier = Modifier.weight(1f))
                BentoStatTile(label = i18n.t("Avg Rating", "গড় রেটিং"), value = s.avgRating?.let { "★ $it" } ?: "—", modifier = Modifier.weight(1f))
            }

            // Interactive Daily Canvas Chart
            JanataCard(padding = 16.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(text = i18n.t("Daily Revenue & Bookings", "দৈনিক আয় ও বুকিং চার্ট"), style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { shareCsv("daily") }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("⬇ CSV")
                    }
                }
                Spacer(Modifier.height(8.dp))
                InteractiveDailyChart(points = daily)
            }

            // Service Breakdown
            JanataCard(padding = 16.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(text = i18n.t("Top Services", "সেবা অনুযায়ী হিসাব"), style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { shareCsv("services") }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("⬇ CSV")
                    }
                }
                Spacer(Modifier.height(8.dp))
                serviceRows.forEach { r ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = r.optString("service"), style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${r.optInt("completed")}/${r.optInt("bookings")} ${i18n.t("done", "সম্পন্ন")} · ${formatMoney(r.optString("gross"))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(text = formatMoney(r.optString("commission")), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            StarRatingRow(rating = r.optDouble("avg_rating", 0.0))
                        }
                    }
                }
            }

            // Worker Breakdown
            JanataCard(padding = 16.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(text = i18n.t("Worker Performance", "কর্মীদের পারফরম্যান্স"), style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { shareCsv("workers") }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("⬇ CSV")
                    }
                }
                Spacer(Modifier.height(8.dp))
                workerRows.forEach { r ->
                    val due = r.optString("due", "0").toDoubleOrNull() ?: 0.0
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = r.optString("worker"), style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${r.optInt("jobs_completed")} ${i18n.t("jobs", "কাজ")} · ${formatMoney(r.optString("gross"))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${i18n.t("Due", "বাকি")} ${formatMoney(r.optString("due"))}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (due > 0) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                            StarRatingRow(rating = r.optDouble("avg_rating", 0.0))
                        }
                    }
                }
            }

            if (cancelRows.isNotEmpty()) {
                JanataCard(padding = 16.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(text = i18n.t("Cancellation Reasons", "বাতিলের কারণসমূহ"), style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { shareCsv("cancellations") }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("⬇ CSV")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    cancelRows.forEach { r ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = "${r.optString("cancelled_by")}: ${r.optString("reason")}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text(text = "${r.optInt("count")}", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InteractiveDailyChart(points: List<DailyReportPoint>) {
    val i18n = LocalI18n.current
    if (points.isEmpty()) {
        Text(text = i18n.t("No daily data for this range.", "এই সময়ের কোনো ডেটা নেই।"), style = MaterialTheme.typography.bodySmall)
        return
    }
    var selectedIdx by remember(points) { mutableStateOf<Int?>(points.lastIndex) }
    var animTarget by remember { mutableStateOf(0f) }
    LaunchedEffect(points) { animTarget = 1f }
    val growth by animateFloatAsState(animTarget, tween(650, easing = FastOutSlowInEasing), label = "barGrowth")

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Legend
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(Emerald500))
                Text(i18n.t("Completed Value (৳)", "সম্পন্ন মূল্য (৳)"), style = MaterialTheme.typography.labelSmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Royal600))
                Text(i18n.t("New Bookings", "নতুন বুকিং"), style = MaterialTheme.typography.labelSmall)
            }
        }

        val maxGross = (points.maxOfOrNull { it.gross } ?: 1.0).coerceAtLeast(1.0)
        val maxBookings = (points.maxOfOrNull { it.bookings } ?: 1).coerceAtLeast(1)
        val axisColor = MaterialTheme.colorScheme.outlineVariant

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .pointerInput(points) {
                    detectTapGestures { tap ->
                        val bw = size.width / points.size.toFloat()
                        val idx = (tap.x / bw).toInt().coerceIn(0, points.lastIndex)
                        selectedIdx = idx
                    }
                }
        ) {
            val topPad = 14.dp.toPx()
            val botPad = 10.dp.toPx()
            val chartH = size.height - topPad - botPad
            val bw = size.width / points.size.toFloat()

            // Horizontal grid lines
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                val y = topPad + chartH * frac
                drawLine(axisColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }

            // Bars for Gross Value
            points.forEachIndexed { idx, p ->
                val frac = (p.gross / maxGross).toFloat() * growth
                val barH = (chartH * frac).coerceAtLeast(if (p.gross > 0) 4.dp.toPx() else 0f)
                val barW = (bw * 0.65f).coerceAtLeast(3.dp.toPx())
                val x = idx * bw + (bw - barW) / 2f
                val y = topPad + chartH - barH
                drawRoundRect(
                    color = if (selectedIdx == idx) Emerald800 else Emerald500,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
            }

            // Smooth connecting line + dots for New Bookings
            val linePath = Path()
            points.forEachIndexed { idx, p ->
                val cx = idx * bw + bw / 2f
                val cy = topPad + chartH * (1f - (p.bookings.toFloat() / maxBookings) * growth)
                if (idx == 0) linePath.moveTo(cx, cy) else linePath.lineTo(cx, cy)
            }
            drawPath(linePath, color = Royal600.copy(alpha = 0.7f), style = Stroke(width = 2.dp.toPx()))
            points.forEachIndexed { idx, p ->
                val cx = idx * bw + bw / 2f
                val cy = topPad + chartH * (1f - (p.bookings.toFloat() / maxBookings) * growth)
                drawCircle(color = Royal600, radius = if (selectedIdx == idx) 5.dp.toPx() else 3.dp.toPx(), center = Offset(cx, cy))
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = points.first().day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = points.last().day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        selectedIdx?.let { idx ->
            val p = points.getOrNull(idx)
            if (p != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${p.day}: ${p.bookings} ${i18n.t("bookings", "বুকিং")}, ${p.completed} ${i18n.t("done", "সম্পন্ন")} · ${formatMoney(p.gross)} (${i18n.t("comm.", "কমিশন")} ${formatMoney(p.commission)})",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
