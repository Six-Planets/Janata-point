package com.janata.servicepoint.ui.screens.worker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.data.ApiException
import com.janata.servicepoint.data.BookingItem
import com.janata.servicepoint.data.Paged
import com.janata.servicepoint.data.UserMe
import com.janata.servicepoint.data.WorkerEarnings
import com.janata.servicepoint.data.parseBooking
import com.janata.servicepoint.data.parsePaged
import com.janata.servicepoint.data.parseSettlement
import com.janata.servicepoint.ui.components.BentoStatTile
import com.janata.servicepoint.ui.components.BookingStepper
import com.janata.servicepoint.ui.components.EmptyStateBox
import com.janata.servicepoint.ui.components.ErrorBanner
import com.janata.servicepoint.ui.components.HeroMeshCard
import com.janata.servicepoint.ui.components.InfoBanner
import com.janata.servicepoint.ui.components.JanataCard
import com.janata.servicepoint.ui.components.MapPin
import com.janata.servicepoint.ui.components.OrderChatBox
import com.janata.servicepoint.ui.components.OsmMapCard
import com.janata.servicepoint.ui.components.PagerBar
import com.janata.servicepoint.ui.components.PhotoGalleryStrip
import com.janata.servicepoint.ui.components.ScreenBackHeader
import com.janata.servicepoint.ui.components.SegmentedPills
import com.janata.servicepoint.ui.components.ShimmerListPlaceholder
import com.janata.servicepoint.ui.components.StatusPill
import com.janata.servicepoint.ui.components.getDeviceLocation
import com.janata.servicepoint.ui.screens.customer.TimelineCard
import com.janata.servicepoint.ui.theme.HeroEmeraldBrush
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.Royal600
import com.janata.servicepoint.ui.theme.Saffron500
import com.janata.servicepoint.ui.theme.Slate700
import com.janata.servicepoint.ui.theme.Slate900
import com.janata.servicepoint.ui.theme.formatMoney
import com.janata.servicepoint.ui.theme.formatPriceRule
import com.janata.servicepoint.ui.theme.formatWhen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun WorkerJobsScreen(
    me: UserMe,
    onReloadMe: suspend () -> Unit,
    onOpenJob: (String) -> Unit,
    previewJobs: List<BookingItem>? = null,
) {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf("active") }
    var page by remember { mutableIntStateOf(1) }
    var paged by remember {
        mutableStateOf(previewJobs?.let { Paged(it, 1, 20, it.size) })
    }
    var loading by remember { mutableStateOf(previewJobs == null) }
    var availBusy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        if (previewJobs != null) return
        try {
            paged = parsePaged(
                ApiClient.getObj("/worker/jobs${ApiClient.qs("status" to tab, "page" to page)}"),
                ::parseBooking
            )
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    LaunchedEffect(tab, page) {
        loading = true
        load()
    }

    LaunchedEffect(tab) {
        if (previewJobs != null || tab != "active") return@LaunchedEffect
        while (true) {
            delay(20_000)
            load()
        }
    }

    val available = me.worker?.isAvailable ?: false
    val isActiveAccount = me.worker?.isActive ?: true
    val heroBrush = if (available) HeroEmeraldBrush else Brush.linearGradient(listOf(Slate900, Slate700))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Availability Hero Card
        HeroMeshCard(brush = heroBrush) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (available) i18n.t("You are Online & Available", "আপনি কাজের জন্য প্রস্তুত")
                        else i18n.t("You are Offline", "আপনি এখন ব্যস্ত / অফলাইন"),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    val jobsDone = me.worker?.completedJobs ?: 0
                    val rating = me.worker?.avgRating?.toDoubleOrNull() ?: 0.0
                    Text(
                        text = buildString {
                            append("$jobsDone ${i18n.t("jobs completed", "টি কাজ সম্পন্ন")}")
                            if (rating > 0.0) append(" · ★ ${String.format("%.1f", rating)}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f)
                    )
                }
                Switch(
                    checked = available,
                    enabled = !availBusy && isActiveAccount,
                    onCheckedChange = { checked ->
                        scope.launch {
                            availBusy = true
                            try {
                                ApiClient.patchObj("/worker/availability", JSONObject().put("is_available", checked))
                                onReloadMe()
                            } catch (e: Exception) {
                                error = e.message
                            } finally {
                                availBusy = false
                            }
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color.White.copy(alpha = 0.35f)
                    )
                )
            }
            if (!isActiveAccount) {
                Spacer(Modifier.height(10.dp))
                ErrorBanner(i18n.t("Your worker account is inactive. Contact the admin.", "আপনার অ্যাকাউন্ট নিষ্ক্রিয়। অ্যাডমিনের সাথে যোগাযোগ করুন।"))
            }
        }

        SegmentedPills(
            options = listOf(
                "active" to i18n.t("Active Jobs", "চলমান কাজ"),
                "completed" to i18n.t("Completed", "সম্পন্ন"),
                "cancelled" to i18n.t("Cancelled", "বাতিল")
            ),
            selected = tab,
            onSelect = { tab = it; page = 1 }
        )

        ErrorBanner(error)

        when {
            loading && paged == null -> ShimmerListPlaceholder(3)
            paged != null && paged!!.data.isEmpty() -> EmptyStateBox(
                icon = Icons.Rounded.WorkOutline,
                title = if (tab == "active") i18n.t("No active jobs right now", "এখন কোনো চলমান কাজ নেই")
                else i18n.t("Nothing here", "এখানে কিছু নেই"),
                subtitle = if (tab == "active") i18n.t("Keep your availability switch ON to receive new assignments.", "নতুন কাজ পেতে উপরের সুইচটি চালু রাখুন।") else null
            )
            paged != null -> {
                paged!!.data.forEach { j ->
                    JanataCard(onClick = { onOpenJob(j.id) }, padding = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = j.serviceName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusPill(status = j.status)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(text = "📍 ${j.address}", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${j.code} · ${j.areaName} · ${j.scheduledFor?.let(::formatWhen) ?: i18n.t("ASAP", "যত দ্রুত সম্ভব")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                PagerBar(page = paged!!.page, perPage = paged!!.perPage, total = paged!!.total, onPage = { page = it })
            }
        }
    }
}

@Composable
fun WorkerJobDetailScreen(
    jobId: String,
    workerName: String = "Worker",
    onBack: () -> Unit,
    previewJob: BookingItem? = null,
) {
    val i18n = LocalI18n.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var job by remember { mutableStateOf(previewJob) }
    var cashAmount by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var gpsSharedTime by remember { mutableStateOf<String?>(null) }
    var gpsError by remember { mutableStateOf<String?>(null) }
    var hasLocPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        hasLocPermission = res.values.any { it }
    }

    LaunchedEffect(jobId) {
        if (previewJob != null) return@LaunchedEffect
        try {
            val loaded = parseBooking(ApiClient.getObj("/worker/jobs/$jobId"))
            job = loaded
            if (loaded.priceType == "fixed") {
                cashAmount = loaded.priceMin.substringBefore(".00")
            }
        } catch (e: Exception) {
            error = e.message
        }
    }

    val shareActive = job?.status == "on_the_way" || job?.status == "in_progress"

    LaunchedEffect(shareActive, hasLocPermission) {
        if (previewJob != null || !shareActive) return@LaunchedEffect
        if (!hasLocPermission) {
            permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            return@LaunchedEffect
        }
        while (true) {
            val loc = getDeviceLocation(context)
            if (loc != null) {
                try {
                    ApiClient.postObj(
                        "/worker/location",
                        JSONObject().put("lat", loc.lat).put("lng", loc.lng).put("accuracy_m", 15.0)
                    )
                    gpsSharedTime = LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm:ss a"))
                    gpsError = null
                } catch (e: ApiException) {
                    if (e.code != "LOCATION_RATE_LIMITED") gpsError = e.message
                } catch (e: Exception) {
                    gpsError = e.message
                }
            }
            delay(15_000)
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
            title = job?.serviceName ?: i18n.t("Job Details", "কাজের বিবরণ"),
            subtitle = job?.code,
            onBack = onBack
        )
        ErrorBanner(error)

        val j = job
        if (j == null && error == null) {
            ShimmerListPlaceholder(3)
        } else if (j != null) {
            JanataCard(padding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = j.serviceName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    StatusPill(status = j.status)
                }
                Spacer(Modifier.height(12.dp))
                BookingStepper(status = j.status)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "${j.customer?.name ?: i18n.t("Customer", "গ্রাহক")} — ${j.address}, ${j.areaName}",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = j.scheduledFor?.let(::formatWhen) ?: i18n.t("As soon as possible", "যত দ্রুত সম্ভব"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!j.note.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    InfoBanner("📝 ${j.note}")
                }
                if (j.photos.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    PhotoGalleryStrip(urls = j.photos)
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = buildString {
                        append("${i18n.t("Price", "দাম")}: ")
                        append(j.finalAmount?.let(::formatMoney) ?: formatPriceRule(j.priceType, j.priceMin, j.priceMax, i18n))
                        if (j.commissionAmount != null && j.status == "completed") {
                            append(" · ${i18n.t("commission", "কমিশন")} ${formatMoney(j.commissionAmount)}")
                        }
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    j.customer?.phone?.let { ph ->
                        Button(
                            onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$ph"))) } },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(i18n.t("Call Customer", "গ্রাহককে কল"))
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            val u = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${j.location.lat},${j.location.lng}")
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, u)) }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(i18n.t("Directions", "দিকনির্দেশ"))
                    }
                }

                Spacer(Modifier.height(12.dp))
                OsmMapCard(
                    pins = listOf(MapPin(j.location.lat, j.location.lng, color = Royal600, label = i18n.t("Customer", "গ্রাহক"))),
                    height = 200.dp
                )
            }

            // Live GPS broadcast indicator
            if (shareActive) {
                if (gpsError != null) {
                    ErrorBanner("📡 ${i18n.t("GPS not shared", "অবস্থান শেয়ার হচ্ছে না")}: $gpsError")
                } else {
                    InfoBanner(
                        if (gpsSharedTime != null) {
                            "📡 ${i18n.t("Sharing live GPS with customer", "গ্রাহকের সাথে লাইভ অবস্থান শেয়ার হচ্ছে")} ($gpsSharedTime)"
                        } else {
                            "📡 ${i18n.t("Starting live GPS sharing…", "লাইভ অবস্থান শেয়ার শুরু হচ্ছে…")}"
                        }
                    )
                }
            }

            // 3-step Tactile Worker Action Card
            fun transitionTo(target: String) {
                scope.launch {
                    busy = true
                    error = null
                    try {
                        val updated = parseBooking(
                            ApiClient.postObj("/worker/jobs/$jobId/status", JSONObject().put("to", target))
                        )
                        job = updated
                        if (updated.priceType == "fixed") cashAmount = updated.priceMin.substringBefore(".00")
                    } catch (e: Exception) {
                        error = e.message
                    } finally {
                        busy = false
                    }
                }
            }

            when (j.status) {
                "assigned" -> JanataCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    borderColor = MaterialTheme.colorScheme.primary,
                    padding = 18.dp
                ) {
                    Text(
                        text = "${i18n.t("NEXT STEP", "পরের ধাপ")} 1/3",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { transitionTo("on_the_way") },
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.DirectionsBike, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(i18n.t("Start Trip (On the Way)", "রওনা দিন"), style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = i18n.t("Can't take this job? Call the admin to reassign.", "কাজটি করতে না পারলে অ্যাডমিনকে কল করুন।"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                "on_the_way" -> JanataCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    borderColor = MaterialTheme.colorScheme.primary,
                    padding = 18.dp
                ) {
                    Text(
                        text = "${i18n.t("NEXT STEP", "পরের ধাপ")} 2/3",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { transitionTo("in_progress") },
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Build, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(i18n.t("I Have Arrived — Start Work", "পৌঁছেছি — কাজ শুরু"), style = MaterialTheme.typography.titleMedium)
                    }
                }

                "in_progress" -> JanataCard(padding = 18.dp, borderColor = MaterialTheme.colorScheme.primary) {
                    Text(
                        text = "${i18n.t("FINAL STEP", "শেষ ধাপ")} 3/3",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(text = i18n.t("Collect Cash & Finish Job", "নগদ টাকা গ্রহণ ও কাজ সম্পন্ন"), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = cashAmount,
                        onValueChange = { if (j.priceType != "fixed") cashAmount = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        readOnly = j.priceType == "fixed",
                        label = { Text(i18n.t("Cash collected (৳)", "নগদ গ্রহণ (৳)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when (j.priceType) {
                            "range" -> i18n.t(
                                "Allowed range: ${formatMoney(j.priceMin)} – ${formatMoney(j.priceMax)}",
                                "${formatMoney(j.priceMin)} থেকে ${formatMoney(j.priceMax)} এর মধ্যে হতে হবে"
                            )
                            "inspection" -> i18n.t(
                                "Include visit charge of ${formatMoney(j.priceMin)}",
                                "ভিজিট চার্জ ${formatMoney(j.priceMin)} সহ লিখুন"
                            )
                            else -> i18n.t("Fixed service price.", "নির্ধারিত সেবার দাম।")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    job = parseBooking(
                                        ApiClient.postObj(
                                            "/worker/jobs/$jobId/complete",
                                            JSONObject().put("final_amount", cashAmount.trim())
                                        )
                                    )
                                } catch (e: Exception) {
                                    error = e.message
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy && cashAmount.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(i18n.t("Complete Job", "কাজ সম্পন্ন"), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            OrderChatBox(
                threadType = "booking",
                threadId = j.id,
                counterpartName = j.customer?.name ?: i18n.t("Customer", "গ্রাহক"),
                counterpartRoleLabel = i18n.t("Customer", "গ্রাহক"),
                counterpartPhone = j.customer?.phone,
                myRole = "worker",
                myName = workerName,
                initialGreeting = null,
                enableDemoAutoReply = false
            )

            TimelineCard(history = j.history)
        }
    }
}

@Composable
fun WorkerEarningsScreen() {
    val i18n = LocalI18n.current
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var earnings by remember { mutableStateOf<WorkerEarnings?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(from, to) {
        loading = true
        try {
            val o = ApiClient.getObj("/worker/earnings${ApiClient.qs("from" to from, "to" to to)}")
            val sArr = o.optJSONArray("settlements") ?: JSONArray()
            earnings = WorkerEarnings(
                jobs = o.optInt("jobs", 0),
                grossCollected = o.optString("gross_collected", "0"),
                commission = o.optString("commission", "0"),
                net = o.optString("net", "0"),
                due = o.optString("due", "0"),
                settlements = List(sArr.length()) { parseSettlement(sArr.getJSONObject(it)) }
            )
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
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(text = i18n.t("Earnings & Dues", "আমার আয় ও হিসাব"), style = MaterialTheme.typography.headlineMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = from,
                onValueChange = { from = it },
                label = { Text(i18n.t("From (YYYY-MM-DD)", "থেকে")) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = to,
                onValueChange = { to = it },
                label = { Text(i18n.t("To (YYYY-MM-DD)", "পর্যন্ত")) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
        }

        ErrorBanner(error)

        val e = earnings
        if (loading && e == null) {
            ShimmerListPlaceholder(3)
        } else if (e != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BentoStatTile(label = i18n.t("Jobs Done", "সম্পন্ন কাজ"), value = "${e.jobs}", modifier = Modifier.weight(1f))
                BentoStatTile(label = i18n.t("Cash Collected", "নগদ গ্রহণ"), value = formatMoney(e.grossCollected), modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BentoStatTile(label = i18n.t("Commission", "কমিশন"), value = formatMoney(e.commission), modifier = Modifier.weight(1f))
                BentoStatTile(
                    label = i18n.t("Your Net Income", "আপনার নিট আয়"),
                    value = formatMoney(e.net),
                    accent = true,
                    icon = Icons.Rounded.AccountBalanceWallet,
                    modifier = Modifier.weight(1f)
                )
            }

            val duePositive = (e.due.toDoubleOrNull() ?: 0.0) > 0.0
            JanataCard(
                containerColor = if (duePositive) Saffron500.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                borderColor = if (duePositive) Saffron500 else MaterialTheme.colorScheme.outline,
                padding = 18.dp
            ) {
                Text(
                    text = i18n.t("Commission Owed to Admin", "অ্যাডমিনকে প্রদেয় বাকি কমিশন"),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = formatMoney(e.due),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (duePositive) Saffron500 else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = i18n.t("Settle by cash, bKash, or Nagad — the admin records each payment.", "নগদ বা বিকাশ/নগদে পরিশোধ করুন — অ্যাডমিন রেকর্ড করবেন।"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(text = i18n.t("Payments to Admin", "অ্যাডমিনকে পরিশোধের তালিকা"), style = MaterialTheme.typography.titleLarge)
            if (e.settlements.isEmpty()) {
                EmptyStateBox(
                    icon = Icons.Rounded.Payments,
                    title = i18n.t("No settlements recorded yet", "এখনো কোনো পরিশোধ নেই")
                )
            } else {
                e.settlements.forEach { s ->
                    JanataCard(padding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${s.method.uppercase()}${s.reference?.let { " ($it)" } ?: ""}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = formatWhen(s.createdAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(text = formatMoney(s.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
