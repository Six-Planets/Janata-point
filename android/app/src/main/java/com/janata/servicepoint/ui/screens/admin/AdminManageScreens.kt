package com.janata.servicepoint.ui.screens.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.janata.servicepoint.data.AdminUserRow
import com.janata.servicepoint.data.AdminWorkerItem
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.data.AreaItem
import com.janata.servicepoint.data.CategoryItem
import com.janata.servicepoint.data.ChatAndMessageStore
import com.janata.servicepoint.data.ComplaintItem
import com.janata.servicepoint.data.Paged
import com.janata.servicepoint.data.RentListing
import com.janata.servicepoint.data.ServiceItem
import com.janata.servicepoint.data.WorkerBalance
import com.janata.servicepoint.data.parseAdminWorker
import com.janata.servicepoint.data.parseArea
import com.janata.servicepoint.data.parseCategory
import com.janata.servicepoint.data.parsePaged
import com.janata.servicepoint.data.parseRentListing
import com.janata.servicepoint.data.parseService
import com.janata.servicepoint.data.parseSettlement
import com.janata.servicepoint.data.str
import com.janata.servicepoint.data.toStringList
import com.janata.servicepoint.ui.components.AvatarBadge
import com.janata.servicepoint.ui.components.BentoStatTile
import com.janata.servicepoint.ui.components.EmptyStateBox
import com.janata.servicepoint.ui.components.ErrorBanner
import com.janata.servicepoint.ui.components.JanataCard
import com.janata.servicepoint.ui.components.PagerBar
import com.janata.servicepoint.ui.components.PhotoGalleryStrip
import com.janata.servicepoint.ui.components.ScreenBackHeader
import com.janata.servicepoint.ui.components.SegmentedPills
import com.janata.servicepoint.ui.components.ShimmerListPlaceholder
import com.janata.servicepoint.ui.components.SinglePhotoField
import com.janata.servicepoint.ui.components.StarRatingRow
import com.janata.servicepoint.ui.components.StatusPill
import com.janata.servicepoint.ui.components.SuccessBanner
import com.janata.servicepoint.ui.theme.DangerRed
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.formatMoney
import com.janata.servicepoint.ui.theme.formatPriceRule
import com.janata.servicepoint.ui.theme.formatWhen
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

// ---------------- WORKERS & SETTLEMENTS ----------------

@Composable
fun AdminWorkersScreen(
    onAddWorker: () -> Unit,
    onOpenWorker: (String) -> Unit,
) {
    val i18n = LocalI18n.current
    var q by remember { mutableStateOf("") }
    var submittedQ by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(1) }
    var paged by remember { mutableStateOf<Paged<AdminWorkerItem>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(submittedQ, page) {
        loading = true
        try {
            paged = parsePaged(ApiClient.getObj("/admin/workers${ApiClient.qs("q" to submittedQ, "page" to page)}"), ::parseAdminWorker)
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(text = i18n.t("Workers", "কর্মী তালিকা"), style = MaterialTheme.typography.headlineMedium)
            Button(onClick = onAddWorker, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(i18n.t("Add Worker", "নতুন কর্মী"))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it; if (it.isBlank()) submittedQ = "" },
                placeholder = { Text(i18n.t("Name, phone or NID", "নাম, ফোন বা এনআইডি")) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { submittedQ = q.trim(); page = 1 }, shape = RoundedCornerShape(12.dp)) {
                Text(i18n.t("Search", "খুঁজুন"))
            }
        }
        ErrorBanner(error)

        when {
            loading && paged == null -> ShimmerListPlaceholder(3)
            paged != null && paged!!.data.isEmpty() -> EmptyStateBox(
                icon = Icons.Rounded.Engineering,
                title = i18n.t("No workers registered yet", "এখনো কোনো কর্মী নেই")
            )
            paged != null -> {
                paged!!.data.forEach { w ->
                    JanataCard(onClick = { onOpenWorker(w.id) }, padding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                                AvatarBadge(url = w.photoUrl, name = w.name, size = 44.dp)
                                Column {
                                    Text(text = w.name, style = MaterialTheme.typography.titleMedium)
                                    Text(text = w.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            StatusPill(status = if (!w.isActive) "cancelled" else if (w.isAvailable) "active" else "requested")
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "${w.completedJobs} ${i18n.t("jobs", "কাজ")}", style = MaterialTheme.typography.bodySmall)
                                StarRatingRow(rating = w.avgRating, count = w.ratingCount)
                            }
                            val dueVal = w.due.toDoubleOrNull() ?: 0.0
                            Text(
                                text = "${i18n.t("Due", "বাকি")}: ${formatMoney(w.due)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (dueVal > 0) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                PagerBar(page = paged!!.page, perPage = paged!!.perPage, total = paged!!.total, onPage = { page = it })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AdminWorkerFormScreen(
    workerId: String? = null,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    onSeeJobs: ((String) -> Unit)? = null,
) {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()

    var services by remember { mutableStateOf<List<ServiceItem>>(emptyList()) }
    var areas by remember { mutableStateOf<List<AreaItem>>(emptyList()) }

    var phone by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var nidNumber by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var homeAreaId by remember { mutableStateOf("") }
    var areaExpanded by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    var isActive by remember { mutableStateOf(true) }
    var skillIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var photo by remember { mutableStateOf<String?>(null) }
    var nidPhoto by remember { mutableStateOf<String?>(null) }

    var balance by remember { mutableStateOf<WorkerBalance?>(null) }
    var settleAmount by remember { mutableStateOf("") }
    var settleMethod by remember { mutableStateOf("cash") }
    var settleRef by remember { mutableStateOf("") }

    var busy by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun loadBalance() {
        if (workerId == null) return
        runCatching {
            val b = ApiClient.getObj("/admin/workers/$workerId/balance")
            val sArr = b.optJSONArray("settlements") ?: JSONArray()
            balance = WorkerBalance(
                commissionEarned = b.optString("commission_earned", "0"),
                settled = b.optString("settled", "0"),
                due = b.optString("due", "0"),
                settlements = List(sArr.length()) { parseSettlement(sArr.getJSONObject(it)) }
            )
        }
    }

    LaunchedEffect(workerId) {
        runCatching {
            val sArr = ApiClient.getArr("/admin/services")
            services = List(sArr.length()) { parseService(sArr.getJSONObject(it)) }
        }
        runCatching {
            val aArr = ApiClient.getArr("/admin/areas")
            areas = List(aArr.length()) { parseArea(aArr.getJSONObject(it)) }
        }
        if (workerId != null) {
            runCatching {
                val w = parseAdminWorker(ApiClient.getObj("/admin/workers/$workerId"))
                phone = w.phone
                name = w.name
                nidNumber = w.nidNumber
                address = w.address
                homeAreaId = w.homeAreaId ?: ""
                notes = w.notes
                isActive = w.isActive
                skillIds = w.serviceIds.toSet()
                photo = w.photoUrl
                nidPhoto = w.nidPhotoUrl
            }
            loadBalance()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenBackHeader(
            title = if (workerId == null) i18n.t("Register Worker", "কর্মী নিবন্ধন") else name.ifBlank { i18n.t("Worker Profile", "কর্মীর তথ্য") },
            subtitle = if (workerId != null) phone else null,
            onBack = onBack
        )

        // Commission Balance & Settlement Box (Edit mode)
        balance?.let { bal ->
            val duePos = (bal.due.toDoubleOrNull() ?: 0.0) > 0.0
            JanataCard(padding = 16.dp) {
                Text(text = i18n.t("Commission Ledger", "কমিশন হিসাব"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    BentoStatTile(label = i18n.t("Earned", "অর্জিত"), value = formatMoney(bal.commissionEarned), modifier = Modifier.weight(1f))
                    BentoStatTile(label = i18n.t("Paid", "পরিশোধিত"), value = formatMoney(bal.settled), modifier = Modifier.weight(1f))
                    BentoStatTile(label = i18n.t("Due", "বাকি"), value = formatMoney(bal.due), warn = duePos, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = settleAmount,
                        onValueChange = { settleAmount = it.filter { c -> c.isDigit() || c == '-' || c == '.' } },
                        label = { Text(i18n.t("Amount ৳", "প্রাপ্ত টাকা ৳")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = settleRef,
                        onValueChange = { settleRef = it },
                        label = { Text("TrxID / Ref") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                SegmentedPills(
                    options = listOf("cash" to "Cash", "bkash" to "bKash", "nagad" to "Nagad", "bank" to "Bank"),
                    selected = settleMethod,
                    onSelect = { settleMethod = it }
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                ApiClient.postObj(
                                    "/admin/workers/$workerId/settlements",
                                    JSONObject()
                                        .put("amount", settleAmount.trim())
                                        .put("method", settleMethod)
                                        .put("reference", settleRef.trim())
                                )
                                settleAmount = ""
                                settleRef = ""
                                loadBalance()
                            } catch (e: Exception) {
                                error = e.message
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy && settleAmount.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(i18n.t("Record Commission Payment", "পরিশোধ রেকর্ড করুন"))
                }
            }
        }

        if (workerId != null && onSeeJobs != null) {
            OutlinedButton(
                onClick = { onSeeJobs(workerId) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(i18n.t("See This Worker's Jobs", "এই কর্মীর সকল কাজ দেখুন"))
            }
        }

        // Worker Profile Form
        JanataCard(padding = 18.dp) {
            SinglePhotoField(
                value = photo,
                onChange = { photo = it },
                label = i18n.t("Worker photo (shown to customers)", "কর্মীর ছবি (গ্রাহকরা দেখবেন)"),
                round = true
            )
            Spacer(Modifier.height(10.dp))
            SinglePhotoField(
                value = nidPhoto,
                onChange = { nidPhoto = it },
                label = i18n.t("NID Card Photo (admin only)", "এনআইডি কার্ডের ছবি (শুধু অ্যাডমিন)")
            )

            if (workerId != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = i18n.t("Active (can receive jobs)", "সক্রিয় (কাজ দেওয়া যাবে)"), style = MaterialTheme.typography.titleSmall)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }

            if (workerId == null) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(i18n.t("Mobile number (login)", "মোবাইল নম্বর (লগইনের জন্য)")) },
                    placeholder = { Text("01XXXXXXXXX") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(i18n.t("Full Name", "পূর্ণ নাম")) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = nidNumber,
                onValueChange = { nidNumber = it },
                label = { Text(i18n.t("NID Number", "এনআইডি নম্বর")) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(i18n.t("Address", "ঠিকানা")) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            ExposedDropdownMenuBox(expanded = areaExpanded, onExpandedChange = { areaExpanded = !areaExpanded }) {
                OutlinedTextField(
                    value = areas.firstOrNull { it.id == homeAreaId }?.let { if (i18n.lang == "en") it.nameEn else it.nameBn } ?: "—",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(i18n.t("Home Area", "বাসার এলাকা")) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = areaExpanded) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = areaExpanded, onDismissRequest = { areaExpanded = false }) {
                    DropdownMenuItem(text = { Text("—") }, onClick = { homeAreaId = ""; areaExpanded = false })
                    areas.forEach { a ->
                        DropdownMenuItem(
                            text = { Text(if (i18n.lang == "en") a.nameEn else a.nameBn) },
                            onClick = { homeAreaId = a.id; areaExpanded = false }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(text = i18n.t("Skills (tap to toggle)", "দক্ষতা নির্বাচন করুন"), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                services.forEach { s ->
                    val on = s.id in skillIds
                    FilterChip(
                        selected = on,
                        onClick = { skillIds = if (on) skillIds - s.id else skillIds + s.id },
                        label = { Text(if (i18n.lang == "en") s.nameEn else s.nameBn) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(i18n.t("Admin notes", "অ্যাডমিন নোট")) },
                minLines = 2,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            ErrorBanner(error)
            if (savedBanner) {
                SuccessBanner(i18n.t("Saved!", "সংরক্ষিত হয়েছে!"))
                Spacer(Modifier.height(8.dp))
            }

            Button(
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        savedBanner = false
                        try {
                            val body = JSONObject()
                                .put("name", name.trim())
                                .put("nid_number", nidNumber.trim())
                                .put("address", address.trim())
                                .put("home_area_id", homeAreaId.ifBlank { JSONObject.NULL })
                                .put("notes", notes.trim())
                                .put("service_ids", JSONArray(skillIds.toList()))
                                .put("photo_url", photo ?: JSONObject.NULL)
                                .put("nid_photo_url", nidPhoto ?: JSONObject.NULL)

                            if (workerId == null) {
                                body.put("phone", phone.trim())
                                val created = parseAdminWorker(ApiClient.postObj("/admin/workers", body))
                                onSaved(created.id)
                            } else {
                                body.put("is_active", isActive)
                                ApiClient.patchObj("/admin/workers/$workerId", body)
                                savedBanner = true
                            }
                        } catch (e: Exception) {
                            error = e.message
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = !busy && name.isNotBlank() && (workerId != null || phone.isNotBlank()),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (workerId == null) i18n.t("Register Worker", "কর্মী নিবন্ধন করুন") else i18n.t("Save Changes", "পরিবর্তন সংরক্ষণ"))
            }
        }
    }
}

// ---------------- CATALOG (SERVICES, CATEGORIES, AREAS) ----------------

@Composable
fun AdminCatalogScreen() {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf("services") }

    var services by remember { mutableStateOf<List<ServiceItem>>(emptyList()) }
    var categories by remember { mutableStateOf<List<CategoryItem>>(emptyList()) }
    var areas by remember { mutableStateOf<List<AreaItem>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    // New item quick forms
    var addingService by remember { mutableStateOf(false) }
    var svcNameBn by remember { mutableStateOf("") }
    var svcNameEn by remember { mutableStateOf("") }
    var svcPriceType by remember { mutableStateOf("fixed") }
    var svcMin by remember { mutableStateOf("") }
    var svcMax by remember { mutableStateOf("") }
    var svcCatId by remember { mutableStateOf("") }
    var svcImage by remember { mutableStateOf<String?>(null) }

    var catNameBn by remember { mutableStateOf("") }
    var catNameEn by remember { mutableStateOf("") }
    var catCommVal by remember { mutableStateOf("10") }

    var areaNameBn by remember { mutableStateOf("") }
    var areaNameEn by remember { mutableStateOf("") }

    suspend fun reloadAll() {
        try {
            val cArr = ApiClient.getArr("/admin/categories")
            categories = List(cArr.length()) { parseCategory(cArr.getJSONObject(it)) }
            if (svcCatId.isBlank() && categories.isNotEmpty()) svcCatId = categories.first().id

            val sArr = ApiClient.getArr("/admin/services")
            services = List(sArr.length()) { parseService(sArr.getJSONObject(it)) }

            val aArr = ApiClient.getArr("/admin/areas")
            areas = List(aArr.length()) { parseArea(aArr.getJSONObject(it)) }
        } catch (e: Exception) {
            error = e.message
        }
    }

    LaunchedEffect(Unit) { reloadAll() }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = i18n.t("Catalog & Areas", "সেবা ও এলাকা"), style = MaterialTheme.typography.headlineMedium)

        SegmentedPills(
            options = listOf(
                "services" to i18n.t("Services", "সেবা"),
                "categories" to i18n.t("Categories", "বিভাগ ও কমিশন"),
                "areas" to i18n.t("Areas", "এলাকা")
            ),
            selected = tab,
            onSelect = { tab = it }
        )

        ErrorBanner(error)

        when (tab) {
            "services" -> {
                if (!addingService) {
                    Button(onClick = { addingService = true }, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(i18n.t("Add Service", "নতুন সেবা যোগ"))
                    }
                } else {
                    JanataCard(padding = 16.dp) {
                        Text(text = i18n.t("New Service", "নতুন সেবা"), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        SinglePhotoField(value = svcImage, onChange = { svcImage = it }, label = i18n.t("Service image", "সেবার ছবি"))
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            categories.forEach { c ->
                                FilterChip(
                                    selected = svcCatId == c.id,
                                    onClick = { svcCatId = c.id },
                                    label = { Text(if (i18n.lang == "en") c.nameEn else c.nameBn) }
                                )
                            }
                        }
                        OutlinedTextField(value = svcNameBn, onValueChange = { svcNameBn = it }, label = { Text("নাম (বাংলা)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = svcNameEn, onValueChange = { svcNameEn = it }, label = { Text("Name (English)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        SegmentedPills(
                            options = listOf("fixed" to "Fixed", "range" to "Range", "inspection" to "Inspection"),
                            selected = svcPriceType,
                            onSelect = { svcPriceType = it }
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = svcMin,
                                onValueChange = { svcMin = it.filter(Char::isDigit) },
                                label = { Text(if (svcPriceType == "fixed") "Price ৳" else "Min / Visit ৳") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            if (svcPriceType == "range") {
                                OutlinedTextField(
                                    value = svcMax,
                                    onValueChange = { svcMax = it.filter(Char::isDigit) },
                                    label = { Text("Max ৳") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        try {
                                            ApiClient.postObj(
                                                "/admin/services",
                                                JSONObject()
                                                    .put("category_id", svcCatId)
                                                    .put("name_bn", svcNameBn.trim())
                                                    .put("name_en", svcNameEn.trim())
                                                    .put("description_bn", "")
                                                    .put("description_en", "")
                                                    .put("included_bn", JSONArray())
                                                    .put("included_en", JSONArray())
                                                    .put("price_type", svcPriceType)
                                                    .put("price_min", svcMin.trim())
                                                    .put("price_max", if (svcPriceType == "range") svcMax.trim() else JSONObject.NULL)
                                                    .put("price_unit_bn", "")
                                                    .put("price_unit_en", "")
                                                    .put("image_url", svcImage ?: JSONObject.NULL)
                                            )
                                            svcNameBn = ""; svcNameEn = ""; svcMin = ""; svcMax = ""; svcImage = null
                                            addingService = false
                                            reloadAll()
                                        } catch (e: Exception) {
                                            error = e.message
                                        }
                                    }
                                },
                                enabled = svcNameBn.isNotBlank() && svcNameEn.isNotBlank() && svcMin.isNotBlank(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(i18n.t("Save", "সংরক্ষণ"))
                            }
                            OutlinedButton(onClick = { addingService = false }, shape = RoundedCornerShape(12.dp)) {
                                Text(i18n.t("Cancel", "বাতিল"))
                            }
                        }
                    }
                }

                services.forEach { s ->
                    JanataCard(padding = 14.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "${s.nameBn} / ${s.nameEn}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = formatPriceRule(s.priceType, s.priceMin, s.priceMax, i18n),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Switch(
                                checked = s.isActive,
                                onCheckedChange = {
                                    scope.launch {
                                        runCatching {
                                            ApiClient.patchObj("/admin/services/${s.id}", JSONObject().put("is_active", !s.isActive))
                                            reloadAll()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            "categories" -> {
                categories.forEach { c ->
                    JanataCard(padding = 14.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "${c.nameBn} / ${c.nameEn}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${i18n.t("Commission", "কমিশন")}: ${c.commissionValue.substringBefore(".00")}${if (c.commissionType == "percent") "%" else "৳"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = c.isActive,
                                onCheckedChange = {
                                    scope.launch {
                                        runCatching {
                                            ApiClient.patchObj("/admin/categories/${c.id}", JSONObject().put("is_active", !c.isActive))
                                            reloadAll()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
                JanataCard(padding = 16.dp) {
                    Text(text = i18n.t("Add Category", "নতুন বিভাগ"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = catNameBn, onValueChange = { catNameBn = it }, label = { Text("নাম (বাংলা)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = catNameEn, onValueChange = { catNameEn = it }, label = { Text("Name (English)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = catCommVal, onValueChange = { catCommVal = it.filter(Char::isDigit) }, label = { Text("Commission %") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                val slug = catNameEn.lowercase().trim().replace(Regex("[^a-z0-9]+"), "-")
                                runCatching {
                                    ApiClient.postObj(
                                        "/admin/categories",
                                        JSONObject()
                                            .put("slug", slug)
                                            .put("name_bn", catNameBn.trim())
                                            .put("name_en", catNameEn.trim())
                                            .put("commission_type", "percent")
                                            .put("commission_value", catCommVal.ifBlank { "10" })
                                    )
                                    catNameBn = ""; catNameEn = ""
                                    reloadAll()
                                }.onFailure { error = it.message }
                            }
                        },
                        enabled = catNameBn.isNotBlank() && catNameEn.isNotBlank(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(i18n.t("Create Category", "বিভাগ যোগ করুন"))
                    }
                }
            }

            "areas" -> {
                areas.forEach { a ->
                    JanataCard(padding = 14.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "${a.nameBn} / ${a.nameEn}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Switch(
                                checked = a.isActive,
                                onCheckedChange = {
                                    scope.launch {
                                        runCatching {
                                            ApiClient.patchObj("/admin/areas/${a.id}", JSONObject().put("is_active", !a.isActive))
                                            reloadAll()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
                JanataCard(padding = 16.dp) {
                    Text(text = i18n.t("Add Town Area", "নতুন এলাকা যোগ"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = areaNameBn, onValueChange = { areaNameBn = it }, label = { Text("নাম (বাংলা)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = areaNameEn, onValueChange = { areaNameEn = it }, label = { Text("Name (English)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                runCatching {
                                    ApiClient.postObj("/admin/areas", JSONObject().put("name_bn", areaNameBn.trim()).put("name_en", areaNameEn.trim()))
                                    areaNameBn = ""; areaNameEn = ""
                                    reloadAll()
                                }.onFailure { error = it.message }
                            }
                        },
                        enabled = areaNameBn.isNotBlank() && areaNameEn.isNotBlank(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(i18n.t("Add Area", "এলাকা যোগ করুন"))
                    }
                }
            }
        }
    }
}

// ---------------- ADMIN RENTALS, COMPLAINTS, USERS ----------------

@Composable
fun AdminRentalsScreen(onOpenListing: (String) -> Unit) {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("pending") }
    var page by remember { mutableIntStateOf(1) }
    var paged by remember { mutableStateOf<Paged<RentListing>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        loading = true
        try {
            paged = parsePaged(ApiClient.getObj("/admin/rentals${ApiClient.qs("status" to status, "page" to page)}"), ::parseRentListing)
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    LaunchedEffect(status, page) { load() }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = i18n.t("Rental Moderation", "বাসা ভাড়ার বিজ্ঞাপন যাচাই"), style = MaterialTheme.typography.headlineMedium)

        SegmentedPills(
            options = listOf(
                "pending" to i18n.statusLabel("pending"),
                "approved" to i18n.statusLabel("approved"),
                "rejected" to i18n.statusLabel("rejected"),
                "" to i18n.t("All", "সব")
            ),
            selected = status,
            onSelect = { status = it; page = 1 }
        )

        ErrorBanner(error)

        when {
            loading && paged == null -> ShimmerListPlaceholder(3)
            paged != null && paged!!.data.isEmpty() -> EmptyStateBox(
                icon = Icons.Rounded.HomeWork,
                title = if (status == "pending") i18n.t("Nothing waiting for review!", "যাচাইয়ের জন্য কিছু নেই!") else i18n.t("No listings", "কোনো বিজ্ঞাপন নেই")
            )
            paged != null -> {
                paged!!.data.forEach { l ->
                    var rejectOpen by remember(l.id) { mutableStateOf(false) }
                    var reason by remember(l.id) { mutableStateOf("") }
                    JanataCard(onClick = { onOpenListing(l.id) }, padding = 16.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(text = l.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusPill(status = l.status)
                        }
                        Spacer(Modifier.height(6.dp))
                        PhotoGalleryStrip(urls = l.photos)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${formatMoney(l.rentAmount)}/${i18n.t("mo", "মাস")} · ${i18n.rentTypeLabel(l.propertyType)} · ${l.bedrooms} bed · ${l.areaName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${i18n.t("Owner", "মালিক")}: ${l.ownerName ?: "—"} · ${l.contactPhone ?: ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (l.status == "pending") {
                            Spacer(Modifier.height(10.dp))
                            if (!rejectOpen) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                runCatching { ApiClient.postObj("/admin/rentals/${l.id}/approve"); load() }
                                                    .onFailure { error = it.message }
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(i18n.t("Approve", "অনুমোদন"))
                                    }
                                    OutlinedButton(
                                        onClick = { rejectOpen = true },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(i18n.t("Reject", "প্রত্যাখ্যান"))
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = reason,
                                    onValueChange = { reason = it },
                                    placeholder = { Text(i18n.t("What should the owner fix?", "মালিককে কী ঠিক করতে হবে?")) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                runCatching {
                                                    ApiClient.postObj("/admin/rentals/${l.id}/reject", JSONObject().put("reason", reason.trim()))
                                                    load()
                                                }.onFailure { error = it.message }
                                            }
                                        },
                                        enabled = reason.isNotBlank(),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(i18n.t("Send Back", "ফেরত পাঠান"))
                                    }
                                    OutlinedButton(onClick = { rejectOpen = false }, shape = RoundedCornerShape(10.dp)) {
                                        Text(i18n.t("Cancel", "বাতিল"))
                                    }
                                }
                            }
                        }
                    }
                }
                PagerBar(page = paged!!.page, perPage = paged!!.perPage, total = paged!!.total, onPage = { page = it })
            }
        }
    }
}

@Composable
fun AdminComplaintsScreen(onOpenBooking: (String) -> Unit) {
    val i18n = LocalI18n.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("open") }
    var page by remember { mutableIntStateOf(1) }
    var paged by remember { mutableStateOf<Paged<ComplaintItem>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        loading = true
        try {
            paged = parsePaged(ApiClient.getObj("/admin/complaints${ApiClient.qs("status" to status, "page" to page)}")) { o ->
                ComplaintItem(
                    id = o.optString("id"),
                    bookingId = o.optString("booking_id"),
                    bookingCode = o.optString("booking_code"),
                    type = o.optString("type"),
                    status = o.optString("status"),
                    description = o.optString("description"),
                    resolutionNote = o.str("resolution_note") ?: "",
                    photoUrls = o.optJSONArray("photo_urls").toStringList(),
                    customerName = o.optString("customer_name"),
                    customerPhone = o.optString("customer_phone"),
                    createdAt = o.optString("created_at")
                )
            }
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    LaunchedEffect(status, page) { load() }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = i18n.t("Complaints", "অভিযোগসমূহ"), style = MaterialTheme.typography.headlineMedium)

        SegmentedPills(
            options = listOf(
                "open" to i18n.statusLabel("open"),
                "in_progress" to i18n.t("Handling", "প্রক্রিয়াধীন"),
                "resolved" to i18n.statusLabel("resolved"),
                "" to i18n.t("All", "সব")
            ),
            selected = status,
            onSelect = { status = it; page = 1 }
        )
        ErrorBanner(error)

        when {
            loading && paged == null -> ShimmerListPlaceholder(3)
            paged != null && paged!!.data.isEmpty() -> EmptyStateBox(
                icon = Icons.Rounded.ReportProblem,
                title = i18n.t("No complaints here", "এখানে কোনো অভিযোগ নেই")
            )
            paged != null -> {
                paged!!.data.forEach { c ->
                    var nextStatus by remember(c.id, c.status) { mutableStateOf(c.status) }
                    var note by remember(c.id) { mutableStateOf(c.resolutionNote) }
                    JanataCard(padding = 16.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${c.type.uppercase()} · ${c.bookingCode}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            StatusPill(status = c.status)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(text = c.description, style = MaterialTheme.typography.bodyMedium)
                        PhotoGalleryStrip(urls = c.photoUrls)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${c.customerName} · ${c.customerPhone}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { onOpenBooking(c.bookingId) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Text(i18n.t("Booking", "বুকিং"))
                                }
                                OutlinedButton(
                                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${c.customerPhone}"))) } },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("📞")
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        SegmentedPills(
                            options = listOf(
                                "open" to i18n.t("Open", "খোলা"),
                                "in_progress" to i18n.t("Handling", "চলমান"),
                                "resolved" to i18n.t("Resolved", "সমাধান"),
                                "rejected" to i18n.t("Rejected", "বাতিল")
                            ),
                            selected = nextStatus,
                            onSelect = { nextStatus = it }
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            placeholder = { Text(i18n.t("Resolution note (sent to customer)", "সমাধান নোট")) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        ApiClient.patchObj(
                                            "/admin/complaints/${c.id}",
                                            JSONObject().put("status", nextStatus).put("resolution_note", note.trim())
                                        )
                                        load()
                                    }.onFailure { error = it.message }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(i18n.t("Update Complaint", "হালনাগাদ করুন"))
                        }
                    }
                }
                PagerBar(page = paged!!.page, perPage = paged!!.perPage, total = paged!!.total, onPage = { page = it })
            }
        }
    }
}

@Composable
fun AdminUsersScreen() {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()
    var role by remember { mutableStateOf("") }
    var q by remember { mutableStateOf("") }
    var submittedQ by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(1) }
    var paged by remember { mutableStateOf<Paged<AdminUserRow>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        loading = true
        try {
            paged = parsePaged(ApiClient.getObj("/admin/users${ApiClient.qs("role" to role, "q" to submittedQ, "page" to page)}")) { o ->
                AdminUserRow(
                    id = o.optString("id"),
                    name = o.str("name"),
                    phone = o.optString("phone"),
                    role = o.optString("role"),
                    status = o.optString("status")
                )
            }
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    LaunchedEffect(role, submittedQ, page) { load() }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = i18n.t("Users", "ব্যবহারকারী"), style = MaterialTheme.typography.headlineMedium)

        SegmentedPills(
            options = listOf(
                "" to i18n.t("All", "সব"),
                "customer" to i18n.t("Customers", "গ্রাহক"),
                "worker" to i18n.t("Workers", "কর্মী"),
                "admin" to i18n.t("Admins", "অ্যাডমিন")
            ),
            selected = role,
            onSelect = { role = it; page = 1 }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it; if (it.isBlank()) submittedQ = "" },
                placeholder = { Text(i18n.t("Name or phone", "নাম বা ফোন")) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { submittedQ = q.trim(); page = 1 }, shape = RoundedCornerShape(12.dp)) {
                Text(i18n.t("Search", "খুঁজুন"))
            }
        }

        ErrorBanner(error)

        when {
            loading && paged == null -> ShimmerListPlaceholder(3)
            paged != null && paged!!.data.isEmpty() -> EmptyStateBox(icon = Icons.Rounded.Group, title = i18n.t("No users found", "কোনো ব্যবহারকারী নেই"))
            paged != null -> {
                paged!!.data.forEach { u ->
                    JanataCard(padding = 14.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = u.name ?: "—", style = MaterialTheme.typography.titleMedium)
                                Text(text = "${u.phone} · ${u.role.uppercase()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusPill(status = u.status)
                                if (u.role != "admin") {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val next = if (u.status == "active") "blocked" else "active"
                                                runCatching {
                                                    ApiClient.patchObj("/admin/users/${u.id}", JSONObject().put("status", next))
                                                    load()
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(if (u.status == "active") i18n.t("Block", "ব্লক") else i18n.t("Unblock", "আনব্লক"))
                                    }
                                }
                            }
                        }
                    }
                }
                PagerBar(page = paged!!.page, perPage = paged!!.perPage, total = paged!!.total, onPage = { page = it })
            }
        }
    }
}

@Composable
fun AdminMessageOrdersScreen() {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()
    var sourceFilter by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        loading = true
        error = null
        try {
            ChatAndMessageStore.refreshMessageOrders(sourceFilter.ifBlank { null })
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    LaunchedEffect(sourceFilter) { reload() }

    val visibleItems = ChatAndMessageStore.messageOrders.filter {
        sourceFilter.isBlank() || it.source == sourceFilter
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = i18n.t("Message Orders & FB Inbox", "মেসেজ অর্ডার ও ফেসবুক ইনবক্স"),
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = i18n.t(
                "Orders typed in the app message box or received via your Facebook Page Messenger webhook.",
                "অ্যাপের মেসেজ বক্স বা আপনার ফেসবুক পেজ থেকে আসা সব অর্ডার মেসেজ এখানে দেখা যাবে।"
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SegmentedPills(
            options = listOf(
                "" to i18n.t("All", "সব"),
                "app" to "📱 ${i18n.t("App", "অ্যাপ")}",
                "facebook_page" to "📘 ${i18n.t("FB Page", "ফেসবুক পেজ")}"
            ),
            selected = sourceFilter,
            onSelect = { sourceFilter = it }
        )

        ErrorBanner(error)

        when {
            loading && visibleItems.isEmpty() -> ShimmerListPlaceholder(3)
            visibleItems.isEmpty() -> EmptyStateBox(
                icon = Icons.AutoMirrored.Rounded.Chat,
                title = i18n.t("No message orders yet", "এখনো কোনো মেসেজ অর্ডার নেই"),
                subtitle = i18n.t(
                    "Send one from the Home message box or connect your Facebook Page webhook.",
                    "হোম স্ক্রিনের মেসেজ বক্স বা ফেসবুক পেজ থেকে মেসেজ পাঠালে এখানে দেখাবে।"
                )
            )
            else -> visibleItems.forEach { item ->
                var selectedStatus by remember(item.id, item.status) { mutableStateOf(item.status) }
                var replyText by remember(item.id, item.adminReply) { mutableStateOf(item.adminReply ?: "") }
                var saving by remember(item.id) { mutableStateOf(false) }

                JanataCard(padding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (item.source == "facebook_page") "📘" else "📱",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${item.code} · ${if (item.source == "facebook_page") "Facebook Page" else "App"}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        StatusPill(status = item.status)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append(item.senderName.ifBlank { "Guest" })
                            if (item.senderPhone.isNotBlank()) append(" (${item.senderPhone})")
                            if (!item.externalSenderId.isNullOrBlank()) append(" · PSID ${item.externalSenderId}")
                            append(" · ${item.category.uppercase()}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(text = item.messageText, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatWhen(item.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("new", "reviewing", "converted", "closed").forEach { st ->
                            FilterChip(
                                selected = selectedStatus == st,
                                onClick = { selectedStatus = st },
                                label = { Text(st) }
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            label = {
                                Text(
                                    if (item.source == "facebook_page") {
                                        i18n.t("Reply (dispatched to FB Page)", "উত্তর (ফেসবুক পেজে যাবে)")
                                    } else {
                                        i18n.t("Admin reply to customer", "গ্রাহককে উত্তর")
                                    }
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    saving = true
                                    try {
                                        ChatAndMessageStore.adminUpdateMessageOrder(item.id, selectedStatus, replyText)
                                    } catch (e: Exception) {
                                        error = e.message
                                    } finally {
                                        saving = false
                                    }
                                }
                            },
                            enabled = !saving,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
