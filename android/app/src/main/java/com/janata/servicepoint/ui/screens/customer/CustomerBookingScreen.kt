package com.janata.servicepoint.ui.screens.customer

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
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
import androidx.compose.ui.unit.dp
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.data.ApiException
import com.janata.servicepoint.data.AppEventHub
import com.janata.servicepoint.data.AreaItem
import com.janata.servicepoint.data.BookingItem
import com.janata.servicepoint.data.ChatAndMessageStore
import com.janata.servicepoint.data.DEFAULT_DHAKA
import com.janata.servicepoint.data.DeliveryStore
import com.janata.servicepoint.data.LatLng
import com.janata.servicepoint.data.Paged
import com.janata.servicepoint.data.RentStore
import com.janata.servicepoint.data.ServiceItem
import com.janata.servicepoint.data.ServiceWorkStore
import com.janata.servicepoint.data.StatusEvent
import com.janata.servicepoint.data.WorkerLocationFix
import com.janata.servicepoint.data.parseArea
import com.janata.servicepoint.data.parseBooking
import com.janata.servicepoint.data.parsePaged
import com.janata.servicepoint.data.parseService
import com.janata.servicepoint.ui.components.AvatarBadge
import com.janata.servicepoint.ui.components.BookingStepper
import com.janata.servicepoint.ui.components.EmptyStateBox
import com.janata.servicepoint.ui.components.ErrorBanner
import com.janata.servicepoint.ui.components.InfoBanner
import com.janata.servicepoint.ui.components.InteractiveStarPicker
import com.janata.servicepoint.ui.components.JanataCard
import com.janata.servicepoint.ui.components.MapPin
import com.janata.servicepoint.ui.components.MessageOrdersList
import com.janata.servicepoint.ui.components.MultiPhotoPicker
import com.janata.servicepoint.ui.components.OrderChatBox
import com.janata.servicepoint.ui.components.OsmMapCard
import com.janata.servicepoint.ui.components.PagerBar
import com.janata.servicepoint.ui.components.PhotoGalleryStrip
import com.janata.servicepoint.ui.components.ScreenBackHeader
import com.janata.servicepoint.ui.components.SegmentedPills
import com.janata.servicepoint.ui.components.StitchOrderCard
import com.janata.servicepoint.ui.components.ShimmerListPlaceholder
import com.janata.servicepoint.ui.components.StarRatingRow
import com.janata.servicepoint.ui.components.StatusPill
import com.janata.servicepoint.ui.components.StepBadgeTitle
import com.janata.servicepoint.ui.components.SuccessBanner
import com.janata.servicepoint.ui.components.getDeviceLocation
import com.janata.servicepoint.ui.screens.delivery.DeliveryOrdersList
import com.janata.servicepoint.ui.screens.rent.RentBookingsList
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.Royal600
import com.janata.servicepoint.ui.theme.SuccessGreen
import com.janata.servicepoint.ui.theme.formatMoney
import com.janata.servicepoint.ui.theme.formatPriceRule
import com.janata.servicepoint.ui.theme.formatWhen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class BookingPrefill(
    val areaId: String? = null,
    val address: String? = null,
    val location: LatLng? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookServiceScreen(
    serviceId: String,
    prefill: BookingPrefill? = null,
    onBack: () -> Unit,
    onBooked: (String) -> Unit,
) {
    val i18n = LocalI18n.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var svc by remember { mutableStateOf<ServiceItem?>(null) }
    var areas by remember { mutableStateOf<List<AreaItem>>(emptyList()) }
    var pastBookings by remember { mutableStateOf<List<BookingItem>>(emptyList()) }

    var areaId by remember { mutableStateOf(prefill?.areaId ?: "") }
    var areaExpanded by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf(prefill?.location ?: DEFAULT_DHAKA) }
    var address by remember { mutableStateOf(prefill?.address ?: "") }

    var scheduleMode by remember { mutableStateOf("now") } // "now" | "later"
    var scheduleDate by remember {
        mutableStateOf(LocalDateTime.now().plusDays(1).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")))
    }
    var scheduleTime by remember { mutableStateOf("10:00") }

    var note by remember { mutableStateOf("") }
    var photos by remember { mutableStateOf<List<String>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(serviceId) {
        runCatching { svc = parseService(ApiClient.getObj("/services/$serviceId")) }
        runCatching {
            val arr = ApiClient.getArr("/areas")
            areas = List(arr.length()) { parseArea(arr.getJSONObject(it)) }
            if (areaId.isBlank() && areas.isNotEmpty()) areaId = areas.first().id
        }
        runCatching {
            val pg = parsePaged(ApiClient.getObj("/bookings${ApiClient.qs("per_page" to 25)}"), ::parseBooking)
            val distinct = mutableListOf<BookingItem>()
            for (b in pg.data) {
                if (distinct.none { it.address == b.address }) distinct.add(b)
            }
            pastBookings = distinct.take(4)
        }
        if (prefill?.location == null) {
            getDeviceLocation(context)?.let { pin = it }
        }
    }

    val selectedAreaName = areas.firstOrNull { it.id == areaId }?.name ?: i18n.t("Select your area", "এলাকা নির্বাচন করুন")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenBackHeader(
            title = svc?.name ?: i18n.t("Book Service", "সেবা বুকিং"),
            subtitle = svc?.let { formatPriceRule(it.priceType, it.priceMin, it.priceMax, i18n) },
            onBack = onBack
        )

        // Step 1: Location
        JanataCard(padding = 18.dp) {
            StepBadgeTitle(
                step = 1,
                title = i18n.t("Where do you need help?", "কোথায় সেবা লাগবে?"),
                subtitle = i18n.t("Choose your town area and mark your home pin", "এলাকা বেছে ম্যাপে বাসা চিহ্নিত করুন")
            )

            if (pastBookings.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = i18n.t("Saved recent addresses", "আগের ঠিকানা ব্যবহার করুন"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pastBookings.forEach { pb ->
                        FilterChip(
                            selected = address == pb.address,
                            onClick = {
                                areaId = pb.areaId
                                address = pb.address
                                pin = pb.location
                            },
                            leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(pb.address, maxLines = 1) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            ExposedDropdownMenuBox(
                expanded = areaExpanded,
                onExpandedChange = { areaExpanded = !areaExpanded }
            ) {
                OutlinedTextField(
                    value = selectedAreaName,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(i18n.t("Town Area", "এলাকা")) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = areaExpanded) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = areaExpanded, onDismissRequest = { areaExpanded = false }) {
                    areas.forEach { a ->
                        DropdownMenuItem(
                            text = { Text(a.name) },
                            onClick = {
                                areaId = a.id
                                areaExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            OsmMapCard(
                pins = listOf(MapPin(pin.lat, pin.lng, color = Royal600, label = i18n.t("Your home", "আপনার বাসা"))),
                center = pin,
                onPick = { pin = it },
                showMyLocationButton = true,
                height = 210.dp
            )

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(i18n.t("House, road & landmark", "বাসা, রোড ও পরিচিত স্থান")) },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Step 2: When
        JanataCard(padding = 18.dp) {
            StepBadgeTitle(step = 2, title = i18n.t("When?", "কখন দরকার?"))
            Spacer(Modifier.height(10.dp))
            SegmentedPills(
                options = listOf(
                    "now" to "⚡ ${i18n.t("As soon as possible", "যত দ্রুত সম্ভব")}",
                    "later" to "🗓️ ${i18n.t("Schedule time", "সময় নির্ধারণ")}"
                ),
                selected = scheduleMode,
                onSelect = { scheduleMode = it }
            )
            AnimatedVisibility(visible = scheduleMode == "later") {
                Row(
                    modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = scheduleDate,
                        onValueChange = { scheduleDate = it },
                        label = { Text(i18n.t("Date (YYYY-MM-DD)", "তারিখ")) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = scheduleTime,
                        onValueChange = { scheduleTime = it },
                        label = { Text(i18n.t("Time (HH:MM)", "সময়")) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Step 3: Details & Photos
        JanataCard(padding = 18.dp) {
            StepBadgeTitle(
                step = 3,
                title = i18n.t("Problem details & photos (optional)", "সমস্যার বিবরণ ও ছবি (ঐচ্ছিক)"),
                subtitle = i18n.t("Photos help the technician bring the right spare parts", "ছবি দিলে কর্মী সঠিক যন্ত্রপাতি আনতে পারবেন")
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text(i18n.t("e.g. Kitchen tap is leaking…", "যেমন: রান্নাঘরের কল দিয়ে পানি পড়ছে…")) },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            MultiPhotoPicker(urls = photos, onChange = { photos = it }, max = 3)
        }

        InfoBanner(i18n.t("You pay the worker in cash after the job is done.", "কাজ শেষে কর্মীকে নগদে পরিশোধ করবেন।"))
        ErrorBanner(error)

        Button(
            onClick = {
                if (areaId.isBlank() || address.isBlank()) {
                    error = i18n.t("Please select your area and enter your address.", "এলাকা ও ঠিকানা পূরণ করুন।")
                    return@Button
                }
                scope.launch {
                    busy = true
                    error = null
                    try {
                        val scheduledIso = if (scheduleMode == "later") {
                            runCatching {
                                val dt = LocalDateTime.parse("${scheduleDate.trim()}T${scheduleTime.trim()}")
                                dt.atZone(ZoneId.systemDefault()).toInstant().toString()
                            }.getOrNull()
                        } else null

                        val body = JSONObject()
                            .put("service_id", serviceId)
                            .put("area_id", areaId)
                            .put("address", address.trim())
                            .put("location", JSONObject().put("lat", pin.lat).put("lng", pin.lng))
                            .put("scheduled_for", scheduledIso ?: JSONObject.NULL)
                            .put("note", note.trim())
                            .put("photo_urls", JSONArray(photos))

                        val created = parseBooking(ApiClient.postObj("/bookings", body))
                        onBooked(created.id)
                    } catch (e: Exception) {
                        error = e.message
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy,
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(i18n.t("Confirm Booking", "বুকিং নিশ্চিত করুন"), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun MyBookingsScreen(
    onOpenBooking: (String) -> Unit,
    onFindServices: () -> Unit,
    onOpenDeliveryOrder: (String) -> Unit = {},
    onOpenFood: () -> Unit = {},
    onOpenWorkJob: (String) -> Unit = {},
    onOpenRentBooking: (String) -> Unit = {},
    onOpenRent: () -> Unit = {},
) {
    val i18n = LocalI18n.current
    var orderTab by remember { mutableStateOf("services") }
    var page by remember { mutableIntStateOf(1) }
    var paged by remember { mutableStateOf<Paged<BookingItem>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(page) {
        loading = true
        error = null
        try {
            paged = parsePaged(ApiClient.getObj("/bookings${ApiClient.qs("page" to page)}"), ::parseBooking)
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
        Text(text = i18n.t("My Orders & Bookings", "আমার অর্ডার ও বুকিং"), style = MaterialTheme.typography.headlineLarge)

        SegmentedPills(
            options = listOf(
                "services" to i18n.t("Services", "সার্ভিস"),
                "food" to "${i18n.t("Food", "খাবার")} (${DeliveryStore.orders.size})",
                "rent" to "${i18n.t("Rentals", "ভাড়া")} (${RentStore.bookings.size})",
                "messages" to "${i18n.t("Msgs", "মেসেজ")} (${ChatAndMessageStore.messageOrders.size})"
            ),
            selected = orderTab,
            onSelect = { orderTab = it }
        )

        if (orderTab == "messages") {
            LaunchedEffect(Unit) { runCatching { ChatAndMessageStore.refreshMessageOrders() } }
            MessageOrdersList(
                onOpenFloatingSheet = { AppEventHub.openFloatingMessage(tab = "order") }
            )
            return@Column
        }

        if (orderTab == "food") {
            DeliveryOrdersList(
                onOpenOrder = onOpenDeliveryOrder,
                onBrowseFood = onOpenFood
            )
            return@Column
        }

        if (orderTab == "rent") {
            RentBookingsList(
                onOpenBooking = onOpenRentBooking,
                onBrowseRent = onOpenRent
            )
            return@Column
        }

        ErrorBanner(error)

        if (ServiceWorkStore.jobs.isNotEmpty()) {
            ServiceWorkStore.jobs.forEach { j ->
                val steps = listOf(i18n.t("Requested", "অনুরোধ"), i18n.t("Assigned", "নিয়োগ"), i18n.t("On the way", "পথে"), i18n.t("Working", "কাজ চলছে"), i18n.t("Done", "সম্পন্ন"))
                val cur = listOf("requested", "assigned", "on_the_way", "in_progress", "completed").indexOf(j.status).coerceAtLeast(0)
                StitchOrderCard(
                    code = j.code,
                    status = j.status,
                    title = j.workTitle,
                    sub = "${j.prepTools.size} ${i18n.t("prep tools", "প্রস্তুতি টুল")} · ${formatWhen(j.createdAt)}",
                    amount = formatMoney(j.total),
                    onClick = { onOpenWorkJob(j.id) },
                    steps = if (j.status != "completed") steps else null,
                    currentStep = cur,
                    action = if (j.status == "completed") i18n.t("Details", "বিস্তারিত") else i18n.t("Track", "ট্র্যাক"),
                    actionPrimary = j.status != "completed"
                )
            }
        }

        when {
            loading && paged == null -> ShimmerListPlaceholder(4)
            paged != null && paged!!.data.isEmpty() && ServiceWorkStore.jobs.isEmpty() -> EmptyStateBox(
                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                title = i18n.t("No bookings yet", "এখনো কোনো বুকিং নেই"),
                subtitle = i18n.t("Book a home repair, cleaning, or paperwork service in seconds.", "ঘরের যেকোনো কাজের জন্য সহজেই বুকিং দিন।"),
                actionLabel = i18n.t("Browse services", "সেবা খুঁজুন"),
                onAction = onFindServices
            )
            paged != null -> {
                paged!!.data.forEach { b ->
                    val live = b.status in listOf("requested", "assigned", "on_the_way", "in_progress")
                    StitchOrderCard(
                        code = b.code,
                        status = b.status,
                        title = b.serviceName,
                        sub = "${b.areaName} · ${formatWhen(b.createdAt)}",
                        amount = null,
                        onClick = { onOpenBooking(b.id) },
                        steps = if (live) listOf(i18n.t("Requested", "অনুরোধ"), i18n.t("Assigned", "নিয়োগ"), i18n.t("On the way", "পথে"), i18n.t("Working", "কাজ চলছে"), i18n.t("Done", "সম্পন্ন")) else null,
                        currentStep = listOf("requested", "assigned", "on_the_way", "in_progress", "completed").indexOf(b.status).coerceAtLeast(0),
                        action = when (b.status) {
                            "on_the_way", "in_progress" -> i18n.t("Track", "ট্র্যাক")
                            "completed", "cancelled" -> i18n.t("Book Again", "আবার বুক করুন")
                            else -> i18n.t("Details", "বিস্তারিত")
                        },
                        actionPrimary = b.status == "on_the_way" || b.status == "in_progress"
                    )
                }
                PagerBar(page = paged!!.page, perPage = paged!!.perPage, total = paged!!.total, onPage = { page = it })
            }
        }
    }
}

@Composable
fun CustomerBookingDetailScreen(
    bookingId: String,
    justBooked: Boolean = false,
    customerName: String = "Customer",
    onBack: () -> Unit,
    onBookAgain: (serviceId: String, prefill: BookingPrefill) -> Unit,
    previewBooking: BookingItem? = null,
    previewWorkerLoc: WorkerLocationFix? = null,
) {
    val i18n = LocalI18n.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var booking by remember { mutableStateOf(previewBooking) }
    var workerLoc by remember { mutableStateOf(previewWorkerLoc) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        if (previewBooking != null) return
        try {
            booking = parseBooking(ApiClient.getObj("/bookings/$bookingId"))
        } catch (e: Exception) {
            error = e.message
        }
    }

    LaunchedEffect(bookingId) { reload() }

    val status = booking?.status
    val isTracking = status == "on_the_way" || status == "in_progress"
    val isActive = status in listOf("requested", "assigned", "on_the_way", "in_progress")

    LaunchedEffect(bookingId, isActive) {
        if (previewBooking != null || !isActive) return@LaunchedEffect
        while (true) {
            delay(15_000)
            reload()
        }
    }

    LaunchedEffect(bookingId, isTracking) {
        if (previewBooking != null || !isTracking) return@LaunchedEffect
        while (true) {
            runCatching {
                val tr = ApiClient.getObj("/bookings/$bookingId/tracking")
                val wl = tr.optJSONObject("worker_location")
                workerLoc = wl?.let {
                    WorkerLocationFix(
                        lat = it.optDouble("lat"),
                        lng = it.optDouble("lng"),
                        updatedAt = it.optString("updated_at")
                    )
                }
            }
            delay(10_000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenBackHeader(
            title = booking?.serviceName ?: i18n.t("Booking Details", "বুকিং বিবরণ"),
            subtitle = booking?.code,
            onBack = onBack
        )

        ErrorBanner(error)

        val b = booking
        if (b == null && error == null) {
            ShimmerListPlaceholder(3)
        } else if (b != null) {
            if (justBooked && b.status == "requested") {
                SuccessBanner(i18n.t("Booking received! We'll assign a verified worker shortly.", "বুকিং পেয়েছি! শীঘ্রই একজন কর্মী নিয়োগ দেওয়া হবে।"))
            }

            // Main status + progress card
            JanataCard(padding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = b.serviceName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    StatusPill(status = b.status)
                }
                Spacer(Modifier.height(14.dp))
                BookingStepper(status = b.status)
                Spacer(Modifier.height(14.dp))
                Text(text = "📍 ${b.address}, ${b.areaName}", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "${i18n.t("Price", "দাম")}:", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = b.finalAmount?.let(::formatMoney) ?: formatPriceRule(b.priceType, b.priceMin, b.priceMax, i18n),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    if (b.finalAmount != null) {
                        Text(
                            text = "· ${i18n.t("paid in cash", "নগদে পরিশোধিত")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (b.scheduledFor != null) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Event, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(text = "${i18n.t("Scheduled", "নির্ধারিত সময়")}: ${formatWhen(b.scheduledFor)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (!b.note.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    InfoBanner("📝 ${b.note}")
                }
                if (b.photos.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    PhotoGalleryStrip(urls = b.photos)
                }
            }

            if (b.status == "requested") {
                InfoBanner(i18n.t("Our town desk is assigning the closest skilled worker. You'll get an alert.", "আপনার এলাকার নিকটস্থ দক্ষ কর্মী খোঁজা হচ্ছে। নিয়োগ হলেই বার্তা পাবেন।"))
            }

            // Assigned worker card
            b.worker?.let { w ->
                JanataCard(padding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            AvatarBadge(url = w.photoUrl, name = w.name, size = 50.dp)
                            Column {
                                Text(
                                    text = i18n.t("Assigned Technician", "আপনার কর্মী"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(text = w.name, style = MaterialTheme.typography.titleMedium)
                                StarRatingRow(rating = w.avgRating)
                            }
                        }
                        if (!w.phone.isNullOrBlank()) {
                            Button(
                                onClick = {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${w.phone}"))) }
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(i18n.t("Call", "কল"))
                            }
                        }
                    }
                }

                OrderChatBox(
                    threadType = "booking",
                    threadId = b.id,
                    counterpartName = w.name,
                    counterpartRoleLabel = i18n.t("Assigned Technician", "নিযুক্ত কর্মী"),
                    counterpartPhone = w.phone,
                    myRole = "customer",
                    myName = customerName,
                    initialGreeting = null,
                    enableDemoAutoReply = false
                )
            }

            // Live Radar Tracking Map
            if (isTracking) {
                JanataCard(padding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = i18n.t("Live Technician Radar", "কর্মীর লাইভ অবস্থান"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = workerLoc?.let { "${i18n.t("Updated", "আপডেট")} ${formatWhen(it.updatedAt)}" }
                                ?: i18n.t("Waiting for GPS…", "অবস্থানের অপেক্ষা…"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    val mapPins = buildList {
                        add(MapPin(b.location.lat, b.location.lng, color = Royal600, label = i18n.t("You", "আপনি")))
                        workerLoc?.let { wl ->
                            add(
                                MapPin(
                                    wl.lat,
                                    wl.lng,
                                    color = SuccessGreen,
                                    label = b.worker?.name ?: i18n.t("Worker", "কর্মী"),
                                    pulse = true
                                )
                            )
                        }
                    }
                    OsmMapCard(pins = mapPins, height = 250.dp)
                }
            }

            // Cancel box (requested / assigned)
            if (b.status == "requested" || b.status == "assigned") {
                CancelBookingSection(bookingId = b.id, onCancelled = { scope.launch { reload() } })
            }

            // Rating box (completed)
            if (b.status == "completed") {
                ReviewBookingSection(bookingId = b.id)
            }

            // Book again shortcut
            if (b.status == "completed" || b.status == "cancelled") {
                OutlinedButton(
                    onClick = {
                        onBookAgain(
                            b.serviceId,
                            BookingPrefill(areaId = b.areaId, address = b.address, location = b.location)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 13.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(i18n.t("Book Again at This Address", "একই ঠিকানায় আবার বুক করুন"))
                }
            }

            // History timeline
            TimelineCard(history = b.history)

            // Complaint box
            if (b.status != "requested") {
                ComplaintSection(bookingId = b.id)
            }
        }
    }
}

@Composable
fun TimelineCard(history: List<StatusEvent>) {
    val i18n = LocalI18n.current
    var expanded by remember { mutableStateOf(false) }
    JanataCard(onClick = { expanded = !expanded }, padding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text = i18n.t("Status History", "অগ্রগতির ইতিহাস"), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = if (expanded) i18n.t("Hide", "লুকান") else "${history.size} ${i18n.t("events", "ধাপ")}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                history.forEach { h ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            StatusPill(status = h.to)
                            if (!h.note.isNullOrBlank()) {
                                Text(text = h.note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                        Text(
                            text = formatWhen(h.at),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CancelBookingSection(bookingId: String, onCancelled: () -> Unit) {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    if (!open) {
        OutlinedButton(
            onClick = { open = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(i18n.t("Cancel Booking", "বুকিং বাতিল করুন"))
        }
    } else {
        JanataCard(padding = 16.dp) {
            Text(text = i18n.t("Why are you cancelling?", "কেন বাতিল করছেন?"), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            ErrorBanner(error)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            busy = true
                            error = null
                            try {
                                ApiClient.postObj("/bookings/$bookingId/cancel", JSONObject().put("reason", reason.trim()))
                                open = false
                                onCancelled()
                            } catch (e: Exception) {
                                error = e.message
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy && reason.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(i18n.t("Confirm Cancel", "বাতিল নিশ্চিত করুন"))
                }
                OutlinedButton(onClick = { open = false }, shape = RoundedCornerShape(12.dp)) {
                    Text(i18n.t("Keep booking", "রেখে দিন"))
                }
            }
        }
    }
}

@Composable
private fun ReviewBookingSection(bookingId: String) {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()
    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    if (done) {
        SuccessBanner(i18n.t("Thank you for rating your worker!", "রেটিং দেওয়ার জন্য ধন্যবাদ!"))
        return
    }

    JanataCard(padding = 18.dp) {
        Text(text = i18n.t("Rate your technician", "কর্মীকে রেটিং দিন"), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        InteractiveStarPicker(value = rating, onChange = { rating = it })
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = comment,
            onValueChange = { comment = it },
            placeholder = { Text(i18n.t("Write a quick comment (optional)", "মন্তব্য লিখুন (ঐচ্ছিক)")) },
            minLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        ErrorBanner(error)
        Button(
            onClick = {
                scope.launch {
                    busy = true
                    error = null
                    val payload = JSONObject().put("rating", rating).put("comment", comment.trim())
                    try {
                        try {
                            ApiClient.postObj("/bookings/$bookingId/review", payload)
                        } catch (e: ApiException) {
                            if (e.code == "REVIEW_EXISTS") {
                                ApiClient.patchObj("/bookings/$bookingId/review", payload)
                            } else throw e
                        }
                        done = true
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
            Text(i18n.t("Submit Rating", "রেটিং জমা দিন"))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComplaintSection(bookingId: String) {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf("late") }
    var typeExpanded by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf("") }
    var photos by remember { mutableStateOf<List<String>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val types = listOf(
        "late" to i18n.t("Worker was late", "কর্মী দেরি করেছেন"),
        "poor_work" to i18n.t("Poor work quality", "কাজ ভালো হয়নি"),
        "overcharge" to i18n.t("Overcharged", "বেশি টাকা নিয়েছেন"),
        "behaviour" to i18n.t("Bad behaviour", "খারাপ ব্যবহার"),
        "other" to i18n.t("Other issue", "অন্যান্য")
    )

    if (sent) {
        SuccessBanner(i18n.t("Complaint sent. The admin will review and contact you.", "অভিযোগ পাঠানো হয়েছে। অ্যাডমিন যোগাযোগ করবেন।"))
        return
    }
    if (!open) {
        OutlinedButton(
            onClick = { open = true },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(i18n.t("Report a problem", "সমস্যা জানান"))
        }
        return
    }

    JanataCard(padding = 16.dp) {
        Text(text = i18n.t("Report an issue", "অভিযোগ জানান"), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = !typeExpanded }) {
            OutlinedTextField(
                value = types.first { it.first == type }.second,
                onValueChange = {},
                readOnly = true,
                label = { Text(i18n.t("Issue type", "সমস্যার ধরন")) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                types.forEach { (k, v) ->
                    DropdownMenuItem(text = { Text(v) }, onClick = { type = k; typeExpanded = false })
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text(i18n.t("What happened?", "কী হয়েছে বিস্তারিত লিখুন")) },
            minLines = 3,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        MultiPhotoPicker(urls = photos, onChange = { photos = it }, max = 3)
        Spacer(Modifier.height(10.dp))
        ErrorBanner(error)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        try {
                            ApiClient.postObj(
                                "/bookings/$bookingId/complaints",
                                JSONObject()
                                    .put("type", type)
                                    .put("description", description.trim())
                                    .put("photo_urls", JSONArray(photos))
                            )
                            sent = true
                        } catch (e: Exception) {
                            error = e.message
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = !busy && description.trim().isNotEmpty(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(i18n.t("Submit Complaint", "অভিযোগ পাঠান"))
            }
            OutlinedButton(onClick = { open = false }, shape = RoundedCornerShape(12.dp)) {
                Text(i18n.t("Cancel", "বাতিল"))
            }
        }
    }
}
