package com.janata.servicepoint.ui.screens.customer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.data.DEFAULT_DHAKA
import com.janata.servicepoint.data.DeliveryStore
import com.janata.servicepoint.data.OrderedServiceJob
import com.janata.servicepoint.data.SelectedAddOnQty
import com.janata.servicepoint.data.ServiceWorkCatalog
import com.janata.servicepoint.data.ServiceWorkStore
import com.janata.servicepoint.data.parseArea
import com.janata.servicepoint.data.parseBooking
import com.janata.servicepoint.data.parsePaged
import com.janata.servicepoint.data.parseService
import com.janata.servicepoint.ui.components.BookingStepper
import com.janata.servicepoint.ui.components.EmptyStateBox
import com.janata.servicepoint.ui.components.InfoBanner
import com.janata.servicepoint.ui.components.JanataCard
import com.janata.servicepoint.ui.components.MapPin
import com.janata.servicepoint.ui.components.OrderChatBox
import com.janata.servicepoint.ui.components.OsmMapCard
import com.janata.servicepoint.ui.components.ScreenBackHeader
import com.janata.servicepoint.ui.components.SegmentedPills
import com.janata.servicepoint.ui.components.StatusPill
import com.janata.servicepoint.ui.components.StepBadgeTitle
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.Royal600
import com.janata.servicepoint.ui.theme.Saffron500
import com.janata.servicepoint.ui.theme.SuccessGreen
import com.janata.servicepoint.ui.theme.formatMoney
import com.janata.servicepoint.ui.theme.formatWhen
import kotlinx.coroutines.launch
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import com.janata.servicepoint.ui.components.*
import com.janata.servicepoint.ui.theme.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServiceWorkDetailScreen(
    workId: String,
    onBack: () -> Unit,
    onOrderPlaced: (String) -> Unit,
    previewSelectedAddOnIds: List<String> = emptyList(),
) {
    val i18n = LocalI18n.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val work = remember(workId) { ServiceWorkCatalog.workById(workId) }
    if (work == null) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            ScreenBackHeader(title = i18n.t("Service Work", "সেবা"), onBack = onBack)
            EmptyStateBox(icon = Icons.Rounded.Handyman, title = i18n.t("Work not found", "সেবাটি পাওয়া যায়নি"))
        }
        return
    }

    val addOnQtys = remember(workId) {
        mutableStateMapOf<String, Int>().apply {
            previewSelectedAddOnIds.forEach { put(it, 1) }
        }
    }

    var address by remember { mutableStateOf(DeliveryStore.selectedAddress) }
    var pin by remember { mutableStateOf(DeliveryStore.selectedLocation) }
    var scheduleMode by remember { mutableStateOf("now") }
    var scheduleDate by remember {
        mutableStateOf(LocalDateTime.now().plusDays(1).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")))
    }
    var scheduleTime by remember { mutableStateOf("10:00") }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val selectedAddOns = work.addOns.mapNotNull { addOn ->
        val q = addOnQtys[addOn.id] ?: 0
        if (q > 0) SelectedAddOnQty(addOn, q) else null
    }
    val addOnCount = selectedAddOns.sumOf { it.qty }
    val addOnTotal = selectedAddOns.sumOf { it.addOn.price * it.qty }
    val grandTotal = work.basePrice + addOnTotal

    val prepChecklist = remember(addOnQtys.toMap(), i18n.lang) {
        (work.basePrepTools(i18n) + selectedAddOns.map { it.addOn.prepTool(i18n) }).distinct()
    }

    val placeOrder: () -> Unit = {
                        scope.launch {
                            busy = true
                            val scheduledStr = if (scheduleMode == "later") "$scheduleDate $scheduleTime"
                            else i18n.t("As soon as possible", "যত দ্রুত সম্ভব")
                            val scheduledIso = if (scheduleMode == "later") {
                                runCatching {
                                    LocalDateTime.parse("${scheduleDate.trim()}T${scheduleTime.trim()}")
                                        .atZone(ZoneId.systemDefault()).toInstant().toString()
                                }.getOrNull()
                            } else null

                            // Build combined technician preparation note
                            val addOnSummary = selectedAddOns.joinToString(", ") { "${it.qty}× ${it.addOn.nameEn}" }
                            val prepSummary = prepChecklist.joinToString(", ")
                            val combinedNote = buildString {
                                append("[${work.titleEn}]")
                                if (addOnSummary.isNotBlank()) append(" Add-ins: $addOnSummary.")
                                append(" Prep tools: $prepSummary.")
                                if (note.isNotBlank()) append(" Customer note: ${note.trim()}")
                            }

                            // Best-effort sync to live backend if matching service & area exist
                            var backendId: String? = null
                            runCatching {
                                val areasArr = ApiClient.getArr("/areas")
                                val areaId = if (areasArr.length() > 0) parseArea(areasArr.getJSONObject(0)).id else null
                                val svcPaged = parsePaged(
                                    ApiClient.getObj("/services${ApiClient.qs("per_page" to 50)}"),
                                    ::parseService
                                )
                                val matchedSvc = svcPaged.data.firstOrNull {
                                    it.nameEn.contains(work.titleEn.split(" ").first(), ignoreCase = true)
                                } ?: svcPaged.data.firstOrNull()
                                if (areaId != null && matchedSvc != null) {
                                    val body = JSONObject()
                                        .put("service_id", matchedSvc.id)
                                        .put("area_id", areaId)
                                        .put("address", address.trim().ifBlank { DeliveryStore.selectedAddress })
                                        .put("location", JSONObject().put("lat", pin.lat).put("lng", pin.lng))
                                        .put("scheduled_for", scheduledIso ?: JSONObject.NULL)
                                        .put("note", combinedNote)
                                        .put("photo_urls", JSONArray())
                                    backendId = parseBooking(ApiClient.postObj("/bookings", body)).id
                                }
                            }

                            val ordered = ServiceWorkStore.placeJobOrder(
                                work = work,
                                selectedAddOns = selectedAddOns,
                                prepTools = prepChecklist,
                                total = grandTotal,
                                address = address,
                                location = pin,
                                scheduledText = scheduledStr,
                                note = note,
                                i18n = i18n,
                                backendBookingId = backendId
                            )
                            busy = false
                            onOrderPlaced(ordered.id)
                        }
                    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Stitch hero media: forest block with the category icon, back button on top
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .background(ForestDeep)
            ) {
                val heroPhoto = StitchPhotos.forWorkCategory(work.categoryId)
                if (heroPhoto != null) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(heroPhoto),
                        contentDescription = work.title(i18n),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Icon(
                        workCategoryIcon(work.categoryId),
                        contentDescription = null,
                        tint = ElectricLime.copy(alpha = 0.9f),
                        modifier = Modifier.size(96.dp).align(Alignment.Center)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
                    }
                    MintChip(i18n.t("Service Work", "সেবা"), outlined = true)
                }
            }

            // Title, badges and metric strip
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    work.promoBadge(i18n)?.let { PromoBadge(it) }
                    Text(
                        ServiceWorkCatalog.categories.firstOrNull { it.id == work.categoryId }?.label(i18n) ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(text = work.title(i18n), style = MaterialTheme.typography.headlineLarge)
                Text(text = work.subtitle(i18n), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MetricStrip(
                    items = listOf(
                        Triple(Icons.Rounded.Star, "${work.rating}", "${work.ratingCount} ${i18n.t("reviews", "রিভিউ")}"),
                        Triple(Icons.Rounded.AccessTime, "${work.durationMin}–${work.durationMax}", i18n.t("min", "মিনিট")),
                        Triple(null, formatMoney(work.basePrice), work.originalPrice?.let { "${i18n.t("Base", "বেস")} · ${formatMoney(it)}" } ?: i18n.t("Base", "বেস")),
                        Triple(Icons.Rounded.VerifiedUser, "NID", i18n.t("Verified", "যাচাইকৃত")),
                    ),
                    iconTint = { if (it == 0) Saffron500 else Color.Unspecified },
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // What's included in the base job
                JanataCard(padding = 16.dp, containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                    Text(
                        text = i18n.t("Included in Base ${work.titleEn}", "মূল কাজে যা অন্তর্ভুক্ত"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    work.included(i18n).forEach { inc ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 3.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(text = inc, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                // Add-Ins & Extras with round steppers
                StitchSectionTitle(i18n.t("Add-Ins & Extras", "অতিরিক্ত কাজ (Add-Ins)"), action = i18n.t("Tap + to add", "+ চাপুন"))
                work.addOns.forEach { addOn ->
                    val qty = addOnQtys[addOn.id] ?: 0
                    JanataCard(
                        padding = 12.dp,
                        borderColor = if (qty > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StitchPhotos.forAddOn(addOn.id)?.let { ph ->
                                PhotoThumb(photo = ph, modifier = Modifier.size(60.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(text = addOn.name(i18n), style = MaterialTheme.typography.titleMedium)
                                Text(text = addOn.desc(i18n), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(text = "+${formatMoney(addOn.price)}", style = MonoNumbers, color = MaterialTheme.colorScheme.primary)
                            }
                            StitchStepper(
                                qty = qty,
                                onMinus = { if (qty <= 1) addOnQtys.remove(addOn.id) else addOnQtys[addOn.id] = qty - 1 },
                                onPlus = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    addOnQtys[addOn.id] = qty + 1
                                }
                            )
                        }
                    }
                }

                // Technician Preparation Checklist (auto-updates)
                JanataCard(padding = 16.dp) {
                    IconTitleRow(Icons.Rounded.HomeRepairService, i18n.t("Technician Preparation Checklist", "কর্মীর প্রস্তুতি তালিকা"), trailing = i18n.t("Auto-updates", "স্বয়ংক্রিয়"))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = i18n.t(
                            "The technician brings the exact tools & parts for what you picked:",
                            "কর্মী রওনা দেওয়ার আগে এই তালিকা দেখে সঠিক যন্ত্রপাতি সাথে আনবেন:"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    val baseTools = work.basePrepTools(i18n)
                    PrepToolChips(base = baseTools, added = prepChecklist.filter { it !in baseTools })
                }

                // Service Address & Time
                JanataCard(padding = 16.dp) {
                    Text(i18n.t("Service Address & Time", "ঠিকানা ও সময়"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    OsmMapCard(
                        pins = listOf(MapPin(pin.lat, pin.lng, color = Royal600, label = i18n.t("Your home", "আপনার বাসা"))),
                        center = pin,
                        onPick = { pin = it },
                        showMyLocationButton = true,
                        height = 160.dp
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text(i18n.t("House, flat, road", "বাসা, ফ্ল্যাট, রোড")) },
                        leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    SegmentedPills(
                        options = listOf(
                            "now" to i18n.t("As soon as possible", "যত দ্রুত সম্ভব"),
                            "later" to i18n.t("Schedule", "সময় বাছুন")
                        ),
                        selected = scheduleMode,
                        onSelect = { scheduleMode = it }
                    )
                    AnimatedVisibility(visible = scheduleMode == "later") {
                        Row(
                            modifier = Modifier.padding(top = 10.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = scheduleDate,
                                onValueChange = { scheduleDate = it },
                                label = { Text(i18n.t("Date", "তারিখ")) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1.2f)
                            )
                            OutlinedTextField(
                                value = scheduleTime,
                                onValueChange = { scheduleTime = it },
                                label = { Text(i18n.t("Time", "সময়")) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(i18n.t("Extra note (e.g. 1.5 ton split AC in bedroom)", "অতিরিক্ত তথ্য (যেমন: বেডরুমের ১.৫ টন এসি)")) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            i18n.t("Pay the technician in cash after the work is completed.", "কাজ শেষে কর্মীকে নগদে পরিশোধ করবেন।"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Sticky charcoal order dock with lime CTA
        CharcoalDockBar(
            caption = i18n.t("Cash after work", "কাজ শেষে নগদ"),
            amount = formatMoney(grandTotal),
            sub = if (addOnCount > 0) i18n.t("Base + $addOnCount add-in", "মূল + $addOnCount অ্যাড-ইন") else i18n.t("Base job", "মূল কাজ"),
            cta = i18n.t("Order Job", "অর্ডার করুন"),
            icon = Icons.Rounded.ShoppingBag,
            onClick = placeOrder,
            busy = busy,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServiceJobTrackScreen(
    jobId: String,
    customerName: String = "Customer",
    onBack: () -> Unit,
) {
    val i18n = LocalI18n.current
    val job = ServiceWorkStore.jobById(jobId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenBackHeader(
            title = job?.workTitle ?: i18n.t("Job Order", "কাজের অর্ডার"),
            subtitle = job?.code,
            onBack = onBack
        )

        if (job == null) {
            EmptyStateBox(icon = Icons.AutoMirrored.Rounded.ReceiptLong, title = i18n.t("Job order not found", "অর্ডার পাওয়া যায়নি"))
            return
        }

        // Status headline (Stitch: emerald status circle + title)
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier.size(76.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    when (job.status) {
                        "requested" -> Icons.AutoMirrored.Rounded.ReceiptLong
                        "assigned" -> Icons.Rounded.Engineering
                        "on_the_way" -> Icons.Rounded.TwoWheeler
                        "in_progress" -> Icons.Rounded.Handyman
                        else -> Icons.Rounded.CheckCircle
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(i18n.statusLabel(job.status), style = MaterialTheme.typography.headlineMedium)
            Text(
                i18n.t("Live location refreshes every 15 seconds until the job is done", "কাজ শেষ না হওয়া পর্যন্ত প্রতি ১৫ সেকেন্ডে অবস্থান আপডেট হয়"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        JanataCard(padding = 16.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(StitchMint), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.HomeRepairService, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = job.workTitle, style = MaterialTheme.typography.titleMedium)
                    Text(text = job.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PriceText(formatMoney(job.total))
            }
            Spacer(Modifier.height(14.dp))
            BookingStepper(status = job.status)
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${job.scheduledText} · ${formatWhen(job.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (job.note.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                InfoBanner(job.note)
            }
        }

        // Assigned technician (Stitch technician card with photo)
        if (job.status != "requested") {
            JanataCard(padding = 14.dp, containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(StitchPhotos.technician),
                        contentDescription = "Karim Ahmed",
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.size(52.dp).clip(CircleShape)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Karim Ahmed", style = MaterialTheme.typography.titleMedium)
                        Text(i18n.t("Assigned Technician", "নিযুক্ত কর্মী"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = Saffron500, modifier = Modifier.size(15.dp))
                        Text("4.9", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Technician Preparation List
        JanataCard(padding = 16.dp) {
            IconTitleRow(Icons.Rounded.HomeRepairService, i18n.t("Technician Preparation List", "কর্মীর প্রস্তুতি তালিকা"))
            Spacer(Modifier.height(10.dp))
            PrepToolChips(base = emptyList(), added = job.prepTools)
        }

        // Live Radar Map
        val progress = when (job.status) {
            "requested" -> 0.0f
            "assigned" -> 0.25f
            "on_the_way" -> 0.65f
            else -> 1.0f
        }
        val workerStart = com.janata.servicepoint.data.LatLng(job.location.lat - 0.0055, job.location.lng - 0.0045)
        val workerNow = com.janata.servicepoint.data.LatLng(
            workerStart.lat + (job.location.lat - workerStart.lat) * progress,
            workerStart.lng + (job.location.lng - workerStart.lng) * progress
        )

        JanataCard(padding = 16.dp) {
            IconTitleRow(Icons.Rounded.MyLocation, i18n.t("Technician Location Radar", "কর্মীর লাইভ অবস্থান"))
            Spacer(Modifier.height(8.dp))
            val pins = buildList {
                add(MapPin(job.location.lat, job.location.lng, color = Royal600, label = i18n.t("You", "আপনি")))
                if (job.status != "requested") {
                    add(
                        MapPin(
                            workerNow.lat,
                            workerNow.lng,
                            color = SuccessGreen,
                            label = i18n.t("Technician", "কর্মী"),
                            pulse = job.status == "on_the_way" || job.status == "in_progress"
                        )
                    )
                }
            }
            OsmMapCard(pins = pins, height = 210.dp)
        }

        if (job.status != "completed") {
            OutlinedButton(
                onClick = { ServiceWorkStore.advanceJobStatus(job.id) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.AccessTime, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(i18n.t("Simulate Next Job Step", "পরবর্তী কাজের ধাপ দেখুন"))
            }
        }

        if (job.status == "requested") {
            InfoBanner(
                i18n.t(
                    "Matching your work with a technician… Tap 'Simulate Next Job Step' to assign Karim and chat live.",
                    "নিকটস্থ কর্মী খোঁজা হচ্ছে… কর্মীর সাথে চ্যাট করতে 'পরবর্তী কাজের ধাপ দেখুন' বাটনে ট্যাপ করুন।"
                )
            )
        } else {
            OrderChatBox(
                threadType = "service_work",
                threadId = job.id,
                counterpartName = "Karim Ahmed",
                counterpartRoleLabel = i18n.t("Assigned Technician", "নিযুক্ত কর্মী"),
                counterpartPhone = "01712000333",
                myRole = "customer",
                myName = customerName,
                initialGreeting = i18n.t(
                    "Hello! I'm Karim, assigned for ${job.workTitle} (${job.code}). I have noted your ${job.prepTools.size} preparation tools 🧰",
                    "হ্যালো! আমি করিম, ${job.workTitle} (${job.code}) কাজের জন্য আসছি। আপনার প্রস্তুতি তালিকা (${job.prepTools.size} টি) দেখে নিয়েছি 🧰"
                ),
                enableDemoAutoReply = true
            )
        }

        // Job Breakdown (Stitch bill card) + charcoal cash strip
        JanataCard(padding = 16.dp, containerColor = MaterialTheme.colorScheme.surfaceVariant) {
            Text(text = i18n.t("Job Breakdown", "কাজের হিসাব"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            BillLine("${job.workTitle} (${i18n.t("base", "মূল")})", formatMoney(job.basePrice))
            job.selectedAddOns.forEach { sel ->
                BillLine("+ ${sel.qty}× ${sel.addOn.name(i18n)}", formatMoney(sel.addOn.price * sel.qty))
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline)
            BillLine(i18n.t("Total (Cash after job)", "সর্বমোট (কাজ শেষে নগদ)"), formatMoney(job.total), bold = true)
        }
        if (job.status != "completed") {
            CharcoalInfoStrip(
                i18n.t("Pay ${formatMoney(job.total)} cash to the technician after the work", "কাজ শেষে কর্মীকে নগদ ${formatMoney(job.total)} দিন"),
                Icons.Rounded.Payments
            )
        }
    }
}
