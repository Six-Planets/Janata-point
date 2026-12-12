package com.janata.servicepoint.ui.screens.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.data.BookingItem
import com.janata.servicepoint.data.Paged
import com.janata.servicepoint.data.SuggestedWorker
import com.janata.servicepoint.data.parseBooking
import com.janata.servicepoint.data.parsePaged
import com.janata.servicepoint.ui.components.BentoStatTile
import com.janata.servicepoint.ui.components.EmptyStateBox
import com.janata.servicepoint.ui.components.ErrorBanner
import com.janata.servicepoint.ui.components.HeroMeshCard
import com.janata.servicepoint.ui.components.InfoBanner
import com.janata.servicepoint.ui.components.JanataCard
import com.janata.servicepoint.ui.components.MapPin
import com.janata.servicepoint.ui.components.OsmMapCard
import com.janata.servicepoint.ui.components.PagerBar
import com.janata.servicepoint.ui.components.PhotoGalleryStrip
import com.janata.servicepoint.ui.components.ScreenBackHeader
import com.janata.servicepoint.ui.components.SegmentedPills
import com.janata.servicepoint.ui.components.ShimmerListPlaceholder
import com.janata.servicepoint.ui.components.StarRatingRow
import com.janata.servicepoint.ui.components.StatusPill
import com.janata.servicepoint.ui.screens.customer.TimelineCard
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.Royal600
import com.janata.servicepoint.ui.theme.formatMoney
import com.janata.servicepoint.ui.theme.formatPriceRule
import com.janata.servicepoint.ui.theme.formatWhen
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private val BOOKING_STATUSES = listOf("requested", "assigned", "on_the_way", "in_progress", "completed", "cancelled")

data class AdminDashboardSnapshot(
    val statusCounts: Map<String, Int>,
    val openComplaints: Int,
    val activeWorkers: Int,
    val pendingListings: Int,
    val waitingBookings: List<BookingItem>,
)

@Composable
fun AdminDashboardScreen(
    onOpenBookingsWithStatus: (String) -> Unit,
    onOpenBooking: (String) -> Unit,
    onNavigateTab: (String) -> Unit,
    previewSnapshot: AdminDashboardSnapshot? = null,
) {
    val i18n = LocalI18n.current
    var snap by remember { mutableStateOf(previewSnapshot) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        if (previewSnapshot != null) return
        try {
            coroutineScope {
                val statusJobs = BOOKING_STATUSES.associateWith { s ->
                    async { ApiClient.getObj("/admin/bookings${ApiClient.qs("status" to s, "per_page" to 1)}").optInt("total", 0) }
                }
                val compDef = async { ApiClient.getObj("/admin/complaints${ApiClient.qs("status" to "open", "per_page" to 1)}").optInt("total", 0) }
                val workDef = async { ApiClient.getObj("/admin/workers${ApiClient.qs("active" to true, "per_page" to 1)}").optInt("total", 0) }
                val rentDef = async { ApiClient.getObj("/admin/rentals${ApiClient.qs("status" to "pending", "per_page" to 1)}").optInt("total", 0) }
                val waitDef = async {
                    parsePaged(ApiClient.getObj("/admin/bookings${ApiClient.qs("status" to "requested", "per_page" to 10)}"), ::parseBooking).data
                }
                snap = AdminDashboardSnapshot(
                    statusCounts = statusJobs.mapValues { it.value.await() },
                    openComplaints = compDef.await(),
                    activeWorkers = workDef.await(),
                    pendingListings = rentDef.await(),
                    waitingBookings = waitDef.await()
                )
            }
        } catch (e: Exception) {
            error = e.message
        }
    }

    LaunchedEffect(Unit) {
        if (previewSnapshot != null) return@LaunchedEffect
        while (true) {
            load()
            delay(20_000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HeroMeshCard(modifier = Modifier.clickable { onNavigateTab("admin/reports") }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = i18n.t("Town Operations Command", "টাউন অপারেশন ড্যাশবোর্ড"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = i18n.t("Tap to view revenue analytics & CSV exports", "আয়, কমিশন ও চার্ট দেখতে ট্যাপ করুন"),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f)
                    )
                }
                Icon(Icons.Rounded.BarChart, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }

        JanataCard(
            onClick = { onNavigateTab("admin/post-suggestions") },
            padding = 14.dp,
            borderColor = Royal600.copy(alpha = 0.3f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Royal600, modifier = Modifier.size(22.dp))
                    Column {
                        Text(
                            text = i18n.t("Facebook Post Suggestions", "ফেসবুক পোস্ট সাজেশন"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Royal600
                        )
                        Text(
                            text = i18n.t(
                                "Today's orders, deals, promos, notices & occasions → Post to FB Page",
                                "আজকের অর্ডার, ডিল, প্রোমো ও বিশেষ উপলক্ষ্য থেকে ফেসবুক পোস্ট"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Royal600, modifier = Modifier.size(18.dp))
            }
        }

        ErrorBanner(error)

        val s = snap
        if (s == null && error == null) {
            ShimmerListPlaceholder(4)
        } else if (s != null) {
            // 2-column Bento KPI grid
            val reqCount = s.statusCounts["requested"] ?: 0
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BentoStatTile(
                    label = i18n.statusLabel("requested"),
                    value = "$reqCount",
                    warn = reqCount > 0,
                    icon = Icons.Rounded.PendingActions,
                    onClick = { onOpenBookingsWithStatus("requested") },
                    modifier = Modifier.weight(1f)
                )
                BentoStatTile(
                    label = i18n.statusLabel("in_progress"),
                    value = "${(s.statusCounts["assigned"] ?: 0) + (s.statusCounts["on_the_way"] ?: 0) + (s.statusCounts["in_progress"] ?: 0)}",
                    accent = true,
                    onClick = { onOpenBookingsWithStatus("in_progress") },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BentoStatTile(
                    label = i18n.t("Open Complaints", "খোলা অভিযোগ"),
                    value = "${s.openComplaints}",
                    warn = s.openComplaints > 0,
                    icon = Icons.Rounded.ReportProblem,
                    onClick = { onNavigateTab("admin/complaints") },
                    modifier = Modifier.weight(1f)
                )
                BentoStatTile(
                    label = i18n.t("Rentals to Review", "যাচাইয়ের বিজ্ঞাপন"),
                    value = "${s.pendingListings}",
                    warn = s.pendingListings > 0,
                    icon = Icons.Rounded.HomeWork,
                    onClick = { onNavigateTab("admin/rentals") },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BentoStatTile(
                    label = i18n.t("Active Workers", "সক্রিয় কর্মী"),
                    value = "${s.activeWorkers}",
                    icon = Icons.Rounded.Engineering,
                    onClick = { onNavigateTab("admin/workers") },
                    modifier = Modifier.weight(1f)
                )
                BentoStatTile(
                    label = i18n.statusLabel("completed"),
                    value = "${s.statusCounts["completed"] ?: 0}",
                    icon = Icons.Rounded.CheckCircle,
                    onClick = { onOpenBookingsWithStatus("completed") },
                    modifier = Modifier.weight(1f)
                )
            }

            Text(text = i18n.t("Waiting for Worker Assignment", "কর্মী নিয়োগের অপেক্ষায়"), style = MaterialTheme.typography.titleLarge)
            if (s.waitingBookings.isEmpty()) {
                EmptyStateBox(
                    icon = Icons.Rounded.CheckCircle,
                    title = i18n.t("All bookings are assigned!", "সব বুকিংয়ে কর্মী নিয়োগ দেওয়া হয়েছে!")
                )
            } else {
                s.waitingBookings.forEach { b ->
                    AdminBookingCard(b = b, onClick = { onOpenBooking(b.id) })
                }
            }
        }
    }
}

@Composable
fun AdminBookingCard(b: BookingItem, onClick: () -> Unit) {
    JanataCard(onClick = onClick, padding = 15.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "${b.code} · ${b.serviceName}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            StatusPill(status = b.status)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${b.customer?.name ?: "—"} (${b.customer?.phone ?: ""}) · ${b.areaName}",
            style = MaterialTheme.typography.bodyMedium
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = b.worker?.let { "👷 ${it.name}" } ?: "⚠️ Unassigned",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatWhen(b.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AdminBookingsScreen(
    initialStatus: String = "",
    workerFilterId: String = "",
    onOpenBooking: (String) -> Unit,
) {
    val i18n = LocalI18n.current
    var status by remember(initialStatus) { mutableStateOf(initialStatus) }
    var q by remember { mutableStateOf("") }
    var submittedQ by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(1) }
    var paged by remember { mutableStateOf<Paged<BookingItem>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(status, submittedQ, workerFilterId, page) {
        loading = true
        try {
            val query = ApiClient.qs("status" to status, "q" to submittedQ, "worker_id" to workerFilterId, "page" to page)
            paged = parsePaged(ApiClient.getObj("/admin/bookings$query"), ::parseBooking)
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = i18n.t("All Bookings", "সকল বুকিং"), style = MaterialTheme.typography.headlineMedium)

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = status.isEmpty(),
                onClick = { status = ""; page = 1 },
                label = { Text(i18n.t("All", "সব")) }
            )
            BOOKING_STATUSES.forEach { st ->
                FilterChip(
                    selected = status == st,
                    onClick = { status = if (status == st) "" else st; page = 1 },
                    label = { Text(i18n.statusLabel(st)) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it; if (it.isBlank()) submittedQ = "" },
                placeholder = { Text(i18n.t("Booking code or customer phone", "কোড বা গ্রাহকের ফোন")) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { submittedQ = q.trim(); page = 1 }, shape = RoundedCornerShape(12.dp)) {
                Text(i18n.t("Find", "খুঁজুন"))
            }
        }

        ErrorBanner(error)

        when {
            loading && paged == null -> ShimmerListPlaceholder(4)
            paged != null && paged!!.data.isEmpty() -> EmptyStateBox(
                icon = Icons.Rounded.PendingActions,
                title = i18n.t("No bookings match", "কোনো বুকিং পাওয়া যায়নি")
            )
            paged != null -> {
                paged!!.data.forEach { b ->
                    AdminBookingCard(b = b, onClick = { onOpenBooking(b.id) })
                }
                PagerBar(page = paged!!.page, perPage = paged!!.perPage, total = paged!!.total, onPage = { page = it })
            }
        }
    }
}

@Composable
fun AdminBookingDetailScreen(
    bookingId: String,
    onBack: () -> Unit,
    onOpenWorker: (String) -> Unit,
) {
    val i18n = LocalI18n.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var booking by remember { mutableStateOf<BookingItem?>(null) }
    var suggested by remember { mutableStateOf<List<SuggestedWorker>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var overrideMode by remember { mutableStateOf("") } // "" | "cancel" | "complete"
    var overrideNote by remember { mutableStateOf("") }
    var overrideAmount by remember { mutableStateOf("") }

    var payAmount by remember { mutableStateOf("") }
    var payStatus by remember { mutableStateOf("paid") }

    suspend fun reload() {
        try {
            val loaded = parseBooking(ApiClient.getObj("/admin/bookings/$bookingId"))
            booking = loaded
            payAmount = loaded.finalAmount?.substringBefore(".00") ?: "0"
            payStatus = loaded.paymentStatus
            if (loaded.status in listOf("requested", "assigned", "on_the_way")) {
                val arr = ApiClient.getArr("/admin/bookings/$bookingId/suggested-workers")
                suggested = List(arr.length()) { idx ->
                    val w = arr.getJSONObject(idx)
                    SuggestedWorker(
                        id = w.optString("id"),
                        name = w.optString("name"),
                        isAvailable = w.optBoolean("is_available", false),
                        openJobs = w.optInt("open_jobs", 0),
                        avgRating = w.optDouble("avg_rating", 0.0).let { if (it.isNaN()) 0.0 else it },
                        ratingCount = w.optInt("rating_count", 0),
                        distanceM = if (w.has("distance_m") && !w.isNull("distance_m")) w.optDouble("distance_m") else null
                    )
                }
            } else {
                suggested = emptyList()
            }
        } catch (e: Exception) {
            error = e.message
        }
    }

    LaunchedEffect(bookingId) { reload() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenBackHeader(
            title = booking?.let { "${it.code} · ${it.serviceName}" } ?: i18n.t("Booking", "বুকিং"),
            onBack = onBack
        )
        ErrorBanner(error)

        val b = booking
        if (b == null && error == null) {
            ShimmerListPlaceholder(3)
        } else if (b != null) {
            JanataCard(padding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = b.serviceName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    StatusPill(status = b.status)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "👤 ${b.customer?.name ?: "—"} (${b.customer?.phone ?: ""})",
                        style = MaterialTheme.typography.titleSmall
                    )
                    b.customer?.phone?.let { ph ->
                        OutlinedButton(
                            onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$ph"))) } },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("📞 ${i18n.t("Call", "কল")}")
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(text = "📍 ${b.address}, ${b.areaName}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "${i18n.t("When", "কখন")}: ${b.scheduledFor?.let(::formatWhen) ?: i18n.t("ASAP", "যত দ্রুত সম্ভব")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = buildString {
                        append("${i18n.t("Price", "দাম")}: ${formatPriceRule(b.priceType, b.priceMin, b.priceMax, i18n)}")
                        if (b.finalAmount != null) {
                            append(" · ${i18n.t("Final", "চূড়ান্ত")} ${formatMoney(b.finalAmount)}")
                            append(" · ${i18n.t("Comm.", "কমিশন")} ${formatMoney(b.commissionAmount)}")
                        }
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                b.worker?.let { w ->
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.clickable { onOpenWorker(w.id) }
                    ) {
                        Text(
                            text = "👷 ${i18n.t("Worker", "কর্মী")}: ${w.name}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }

                if (!b.note.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    InfoBanner("📝 ${b.note}")
                }
                if (!b.cancelReason.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    ErrorBanner("${i18n.t("Cancel reason", "বাতিলের কারণ")}: ${b.cancelReason}")
                }
                if (b.photos.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    PhotoGalleryStrip(urls = b.photos)
                }
                Spacer(Modifier.height(10.dp))
                OsmMapCard(pins = listOf(MapPin(b.location.lat, b.location.lng, color = Royal600)), height = 190.dp)
            }

            // Smart Suggested Workers Card
            if (b.status in listOf("requested", "assigned", "on_the_way")) {
                JanataCard(padding = 16.dp) {
                    Text(
                        text = if (b.worker != null) i18n.t("Reassign Worker", "কর্মী পরিবর্তন") else i18n.t("Smart Suggested Workers", "উপযুক্ত কর্মী নিয়োগ দিন"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    if (suggested.isEmpty()) {
                        Text(
                            text = i18n.t("No active worker has this skill yet. Add one in Workers.", "এই দক্ষতার কোনো সক্রিয় কর্মী নেই।"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        suggested.forEach { w ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(text = w.name, style = MaterialTheme.typography.titleSmall)
                                        if (w.ratingCount > 0) StarRatingRow(rating = w.avgRating)
                                    }
                                    Text(
                                        text = buildString {
                                            append(if (w.isAvailable) i18n.t("Available", "প্রস্তুত") else i18n.t("Busy", "ব্যস্ত"))
                                            append(" · ${w.openJobs} ${i18n.t("open jobs", "চলমান")}")
                                            w.distanceM?.let { append(" · ${String.format("%.1f", it / 1000.0)} km") }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val already = b.worker?.id == w.id
                                Button(
                                    onClick = {
                                        scope.launch {
                                            busy = true
                                            error = null
                                            try {
                                                ApiClient.postObj("/admin/bookings/$bookingId/assign", JSONObject().put("worker_id", w.id))
                                                reload()
                                            } catch (e: Exception) {
                                                error = e.message
                                            } finally {
                                                busy = false
                                            }
                                        }
                                    },
                                    enabled = !busy && !already,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(if (already) i18n.t("Assigned", "নিয়োগকৃত") else i18n.t("Assign", "নিয়োগ"))
                                }
                            }
                        }
                    }
                }
            }

            // Admin Override Box
            if (b.status !in listOf("completed", "cancelled")) {
                JanataCard(padding = 16.dp) {
                    Text(text = i18n.t("Admin Override", "অ্যাডমিন ওভাররাইড"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { overrideMode = if (overrideMode == "cancel") "" else "cancel" },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(i18n.t("Cancel Booking", "বুকিং বাতিল"))
                        }
                        if (b.status == "in_progress") {
                            OutlinedButton(
                                onClick = { overrideMode = if (overrideMode == "complete") "" else "complete" },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(i18n.t("Mark Completed", "সম্পন্ন করুন"))
                            }
                        }
                    }
                    if (overrideMode.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        if (overrideMode == "complete") {
                            OutlinedTextField(
                                value = overrideAmount,
                                onValueChange = { overrideAmount = it.filter(Char::isDigit) },
                                label = { Text(i18n.t("Cash collected ৳", "নগদ গ্রহণ ৳")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        OutlinedTextField(
                            value = overrideNote,
                            onValueChange = { overrideNote = it },
                            label = { Text(i18n.t("Reason / Note", "নোট / কারণ")) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    busy = true
                                    error = null
                                    try {
                                        val payload = if (overrideMode == "cancel") {
                                            JSONObject().put("to", "cancelled").put("note", overrideNote.trim())
                                        } else {
                                            JSONObject()
                                                .put("to", "completed")
                                                .put("final_amount", overrideAmount.trim())
                                                .put("note", overrideNote.trim())
                                        }
                                        ApiClient.postObj("/admin/bookings/$bookingId/status", payload)
                                        overrideMode = ""
                                        reload()
                                    } catch (e: Exception) {
                                        error = e.message
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            enabled = !busy && (overrideMode != "cancel" || overrideNote.isNotBlank()),
                            colors = if (overrideMode == "cancel") ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            else ButtonDefaults.buttonColors(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(i18n.t("Confirm Override", "নিশ্চিত করুন"))
                        }
                    }
                }
            }

            // Payment correction (completed)
            if (b.status == "completed") {
                JanataCard(padding = 16.dp) {
                    Text(text = i18n.t("Payment Correction", "পেমেন্ট সংশোধন"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = payAmount,
                        onValueChange = { payAmount = it.filter(Char::isDigit) },
                        label = { Text(i18n.t("Final Amount ৳", "টাকা ৳")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    SegmentedPills(
                        options = listOf("paid" to i18n.t("Paid", "পরিশোধিত"), "unpaid" to i18n.t("Unpaid", "অপরিশোধিত")),
                        selected = payStatus,
                        onSelect = { payStatus = it }
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    ApiClient.patchObj(
                                        "/admin/bookings/$bookingId/payment",
                                        JSONObject().put("final_amount", payAmount.trim()).put("payment_status", payStatus)
                                    )
                                    reload()
                                } catch (e: Exception) {
                                    error = e.message
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(i18n.t("Save Correction", "সংশোধন সংরক্ষণ"))
                    }
                }
            }

            TimelineCard(history = b.history)

            if (b.audit.isNotEmpty()) {
                JanataCard(padding = 16.dp) {
                    Text(text = i18n.t("Admin Audit Log", "অ্যাডমিন অডিট লগ"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    b.audit.forEach { a ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(text = "${a.action} · ${formatWhen(a.createdAt)}", style = MaterialTheme.typography.labelMedium)
                            Text(text = a.afterJson, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
