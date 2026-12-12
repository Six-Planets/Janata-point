package com.janata.servicepoint.ui.screens.customer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.data.AppEventHub
import com.janata.servicepoint.data.BookingItem
import com.janata.servicepoint.data.CategoryItem
import com.janata.servicepoint.data.DeliveryStore
import com.janata.servicepoint.data.RentStore
import com.janata.servicepoint.data.ReviewItem
import com.janata.servicepoint.data.ServiceItem
import com.janata.servicepoint.data.ServiceWork
import com.janata.servicepoint.data.ServiceWorkCatalog
import com.janata.servicepoint.data.ServiceWorkStore
import com.janata.servicepoint.data.parseBooking
import com.janata.servicepoint.data.parseCategory
import com.janata.servicepoint.data.parsePaged
import com.janata.servicepoint.data.parseReview
import com.janata.servicepoint.data.parseService
import com.janata.servicepoint.ui.components.EmptyStateBox
import com.janata.servicepoint.ui.components.ErrorBanner
import com.janata.servicepoint.ui.components.HeroMeshCard
import com.janata.servicepoint.ui.components.JanataCard
import com.janata.servicepoint.ui.components.MapPin
import com.janata.servicepoint.ui.components.OsmMapCard
import com.janata.servicepoint.ui.components.ScreenBackHeader
import com.janata.servicepoint.ui.components.ShimmerListPlaceholder
import com.janata.servicepoint.ui.components.StarRatingRow
import com.janata.servicepoint.ui.components.StatusPill
import com.janata.servicepoint.ui.theme.ActiveTrackerBrush
import com.janata.servicepoint.ui.theme.Emerald600
import com.janata.servicepoint.ui.theme.HeroEmeraldBrush
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.PromoRose
import com.janata.servicepoint.ui.theme.RentGoldBrush
import com.janata.servicepoint.ui.theme.Royal600
import com.janata.servicepoint.ui.theme.Saffron500
import com.janata.servicepoint.ui.theme.SuccessGreen
import com.janata.servicepoint.ui.theme.formatMoney
import com.janata.servicepoint.ui.theme.formatPriceRule
import com.janata.servicepoint.ui.theme.formatWhen
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.aspectRatio
import com.janata.servicepoint.ui.components.LimeBadge
import com.janata.servicepoint.ui.components.PhotoThumb
import com.janata.servicepoint.ui.components.StitchPhotos
import androidx.compose.material.icons.rounded.*
import com.janata.servicepoint.ui.theme.*

private val ACTIVE_STATUSES = listOf("requested", "assigned", "on_the_way", "in_progress")

private fun categoryIcon(slug: String): Pair<ImageVector, Color> = when (slug) {
    "home-repair" -> Icons.Rounded.Build to Emerald600
    "cleaning" -> Icons.Rounded.CleaningServices to Color(0xFF0284C7)
    "paperwork" -> Icons.Rounded.Description to Color(0xFF7C3AED)
    else -> Icons.Rounded.Handyman to Emerald600
}

@Composable
fun CustomerHomeScreen(
    onOpenCategory: (String) -> Unit,
    onOpenService: (String) -> Unit,
    onOpenBooking: (String) -> Unit,
    onOpenRent: () -> Unit,
    onOpenFood: () -> Unit = {},
    onOpenPostRent: () -> Unit = {},
    onOpenWork: (String) -> Unit = {},
    onOpenWorkJob: (String) -> Unit = {},
    onOpenDeliveryOrder: (String) -> Unit = {},
    onOpenRentBooking: (String) -> Unit = {},
    userName: String = "Customer",
    userPhone: String = "",
    previewCategories: List<CategoryItem>? = null,
    previewActiveBookings: List<BookingItem>? = null,
) {
    val i18n = LocalI18n.current
    var query by remember { mutableStateOf("") }
    var submittedQuery by remember { mutableStateOf("") }
    var selectedWorkCat by remember { mutableStateOf<String?>(null) }
    var addressDialogOpen by remember { mutableStateOf(false) }

    var categories by remember { mutableStateOf(previewCategories) }
    var activeBookings by remember { mutableStateOf(previewActiveBookings ?: emptyList()) }
    var searchResults by remember { mutableStateOf<List<ServiceItem>?>(null) }
    var loading by remember { mutableStateOf(previewCategories == null) }
    var error by remember { mutableStateOf<String?>(null) }

    if (addressDialogOpen) {
        var addr by remember { mutableStateOf(DeliveryStore.selectedAddress) }
        var pin by remember { mutableStateOf(DeliveryStore.selectedLocation) }
        AlertDialog(
            onDismissRequest = { addressDialogOpen = false },
            title = { Text(i18n.t("Service Location", "সেবার ঠিকানা")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OsmMapCard(
                        pins = listOf(MapPin(pin.lat, pin.lng, color = Royal600)),
                        center = pin,
                        onPick = { pin = it },
                        showMyLocationButton = true,
                        height = 170.dp
                    )
                    OutlinedTextField(
                        value = addr,
                        onValueChange = { addr = it },
                        label = { Text(i18n.t("Street / House", "রোড / বাসা")) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = { DeliveryStore.updateAddress(addr, pin); addressDialogOpen = false }) {
                    Text(i18n.t("Save", "সংরক্ষণ"))
                }
            },
            dismissButton = {
                TextButton(onClick = { addressDialogOpen = false }) { Text(i18n.t("Cancel", "বাতিল")) }
            }
        )
    }

    LaunchedEffect(Unit) {
        if (previewCategories != null) return@LaunchedEffect
        try {
            val arr = ApiClient.getArr("/categories")
            categories = List(arr.length()) { parseCategory(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        if (previewActiveBookings != null) return@LaunchedEffect
        while (true) {
            runCatching {
                val pg = parsePaged(ApiClient.getObj("/bookings${ApiClient.qs("per_page" to 10)}"), ::parseBooking)
                activeBookings = pg.data.filter { it.status in ACTIVE_STATUSES }
            }
            delay(20_000)
        }
    }

    LaunchedEffect(submittedQuery) {
        if (submittedQuery.isBlank()) {
            searchResults = null
            return@LaunchedEffect
        }
        runCatching {
            val pg = parsePaged(
                ApiClient.getObj("/services${ApiClient.qs("q" to submittedQuery, "per_page" to 50)}"),
                ::parseService
            )
            searchResults = pg.data
        }
    }

    val filteredWorks = remember(query, selectedWorkCat) {
        val q = query.trim().lowercase()
        ServiceWorkCatalog.works.filter { w ->
            val catOk = selectedWorkCat == null || w.categoryId == selectedWorkCat
            val qOk = q.isEmpty() ||
                w.titleEn.lowercase().contains(q) ||
                w.titleBn.contains(q) ||
                w.subtitleEn.lowercase().contains(q) ||
                w.addOns.any { it.nameEn.lowercase().contains(q) || it.nameBn.contains(q) }
            catOk && qOk
        }
    }

    val activeWorkJobs = ServiceWorkStore.jobs.filter { it.status != "completed" }
    val activeFoodOrders = DeliveryStore.orders.filter { it.status != "delivered" }
    val activeRentBookings = RentStore.bookings.filter { it.status != "active_lease" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Stitch home header: location row + white search pill (light canvas, no gradient)
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    if (it.isBlank()) submittedQuery = ""
                },
                placeholder = {
                    Text(
                        i18n.t("Search AC servicing, cleaning, plumber…", "খুঁজুন: এসি সার্ভিসিং, ফ্যান, প্লাম্বার…"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = ""; submittedQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submittedQuery = query.trim() }),
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Active live bookings, service jobs, food orders & monthly rent (Stitch mint "live" banners)
        if (activeBookings.isNotEmpty() || activeWorkJobs.isNotEmpty() || activeFoodOrders.isNotEmpty() || activeRentBookings.isNotEmpty()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                activeBookings.forEach { b ->
                    LiveBanner(
                        icon = Icons.Rounded.Engineering,
                        label = i18n.t("LIVE BOOKING", "চলমান বুকিং"),
                        title = b.serviceName,
                        sub = i18n.statusLabel(b.status),
                        progress = ACTIVE_STATUSES.indexOf(b.status).coerceAtLeast(0) to ACTIVE_STATUSES.size,
                        action = i18n.t("Track", "ট্র্যাক"),
                        onClick = { onOpenBooking(b.id) }
                    )
                }
                activeWorkJobs.take(2).forEach { j ->
                    LiveBanner(
                        icon = Icons.Rounded.Handyman,
                        label = "${i18n.t("JOB ORDER", "কাজের অর্ডার")} · ${i18n.statusLabel(j.status)}",
                        title = j.workTitle,
                        sub = "${j.code} · ${j.prepTools.size} ${i18n.t("prep tools", "প্রস্তুতি টুল")} · ${formatMoney(j.total)}",
                        action = i18n.t("Track", "ট্র্যাক"),
                        onClick = { onOpenWorkJob(j.id) }
                    )
                }
                activeFoodOrders.take(2).forEach { fo ->
                    LiveBanner(
                        icon = Icons.Rounded.Restaurant,
                        label = "${i18n.t("FOOD DELIVERY", "খাবার ডেলিভারি")} · ${i18n.statusLabel(fo.status)}",
                        title = fo.vendorName,
                        sub = if (fo.status == "placed") "${fo.code} · ${i18n.t("Assigning rider…", "রাইডার খোঁজা হচ্ছে…")}"
                        else "${fo.code} · ${i18n.t("Rider Rafiq · Tap to chat & track", "রাইডার রফিক · চ্যাট ও ট্র্যাক করতে ট্যাপ করুন")}",
                        action = i18n.t("Track", "ট্র্যাক"),
                        onClick = { onOpenDeliveryOrder(fo.id) }
                    )
                }
                activeRentBookings.take(1).forEach { rb ->
                    LiveBanner(
                        icon = Icons.Rounded.HomeWork,
                        label = "${i18n.t("MONTHLY RENT (0% FEE)", "মাসিক ভাড়া (০% ফি)")} · ${i18n.statusLabel(rb.status)}",
                        title = rb.listingTitle,
                        sub = rb.code,
                        action = i18n.t("Open", "দেখুন"),
                        onClick = { onOpenRentBooking(rb.id) }
                    )
                }
            }
        }



        // Stitch quick-access row: 5 square tiles (Auto-Order is the charcoal/lime tile)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            HomeVerticalTile(Icons.Rounded.Handyman, i18n.t("AC & Works", "এসি ও কাজ"), i18n.t("Add-ins", "অ্যাড-ইন"), onClick = { onOpenWork("work_ac_servicing") })
            HomeVerticalTile(Icons.Rounded.Restaurant, i18n.t("Food", "খাবার"), i18n.t("25% off", "-২৫%"), badgeColor = MaterialTheme.colorScheme.error, onClick = onOpenFood)
            HomeVerticalTile(Icons.Rounded.Apartment, i18n.t("Rent", "ভাড়া"), i18n.t("0% Fee", "০% ফি"), style = TileStyle.Mint, badgeColor = MaterialTheme.colorScheme.primary, onClick = onOpenRent)
            HomeVerticalTile(Icons.Rounded.AddBusiness, i18n.t("Rent Out", "ভাড়া দিন"), i18n.t("Free", "ফ্রি"), onClick = onOpenPostRent)
            HomeVerticalTile(Icons.AutoMirrored.Rounded.Chat, i18n.t("Auto-Order", "অটো-অর্ডার"), i18n.t("by Message", "মেসেজে"), style = TileStyle.Charcoal, onClick = { AppEventHub.openFloatingMessage(tab = "order") })
        }

        // Work category circles (Stitch: icon circles, active = filled emerald)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = i18n.t("Home Service Works", "হোম সার্ভিস কাজ"), style = MaterialTheme.typography.headlineMedium)
                if (selectedWorkCat != null) {
                    Text(
                        i18n.t("Show all", "সব দেখুন"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { selectedWorkCat = null }
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CategoryTab(i18n.t("All", "সব"), selectedWorkCat == null) { selectedWorkCat = null }
                ServiceWorkCatalog.categories.forEach { cat ->
                    CategoryTab(cat.label(i18n), selectedWorkCat == cat.id) { selectedWorkCat = if (selectedWorkCat == cat.id) null else cat.id }
                }
            }
        }

        // Service works: two-column photo grid with "Save X%" ribbons (minimal product grid)
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            filteredWorks.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    pair.forEach { w -> ServiceGridTile(work = w, onClick = { onOpenWork(w.id) }, modifier = Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ErrorBanner(error)

            if (submittedQuery.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${i18n.t("Catalog results", "ক্যাটালগ ফলাফল")}: \"$submittedQuery\"",
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(onClick = { query = ""; submittedQuery = "" }) {
                        Text(i18n.t("Clear", "মুছুন"))
                    }
                }
                val res = searchResults
                if (res == null) {
                    ShimmerListPlaceholder(3)
                } else {
                    // Featured Home Rent card (Stitch forest block, lime icon circle, lime 0% Fee pill)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(ForestDeep)
                            .clickable { onOpenRent() }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(ElectricLime),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.HomeWork, contentDescription = null, tint = OnElectricLime, modifier = Modifier.size(22.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = i18n.t("Homes & Shops for Rent", "বাসা ও দোকান ভাড়া"),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = i18n.t("Browse verified flats or post yours free", "যাচাইকৃত বাসা খুঁজুন বা বিনামূল্যে বিজ্ঞাপন দিন"),
                                style = MaterialTheme.typography.bodySmall,
                                color = StitchMint
                            )
                        }
                        LimeBadge(i18n.t("0% Fee", "০% ফি"))
                    }
                }
            }
        }
    }
}

/** Material icon for a work category (Stitch uses icons, not emoji). */
fun workCategoryIcon(id: String): ImageVector = when (id) {
    "ac" -> Icons.Rounded.AcUnit
    "electrical" -> Icons.Rounded.ElectricalServices
    "plumbing" -> Icons.Rounded.Plumbing
    "cleaning" -> Icons.Rounded.CleaningServices
    "appliance" -> Icons.Rounded.Kitchen
    "painting" -> Icons.Rounded.FormatPaint
    "paperwork" -> Icons.Rounded.Description
    else -> Icons.Rounded.Handyman
}

/** Stitch live-activity banner: mint surface, emerald icon circle, primary action pill. */
@Composable
private fun LiveBanner(
    icon: ImageVector,
    label: String,
    title: String,
    sub: String,
    action: String,
    onClick: () -> Unit,
    progress: Pair<Int, Int>? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, style = MonoNumbers.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(action, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary)
            }
        }
        progress?.let { (idx, count) ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                repeat(count) { i ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (i <= idx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                    )
                }
            }
        }
    }
}

/** Stitch horizontal service card: media square, title, mono price, badge, rating · time · add-ins. */
@Composable
private fun ServiceWorkCard(work: ServiceWork, onClick: () -> Unit) {
    val i18n = LocalI18n.current
    JanataCard(onClick = onClick, padding = 12.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PhotoThumb(
                photo = StitchPhotos.forWorkCategory(work.categoryId),
                fallbackIcon = workCategoryIcon(work.categoryId),
                modifier = Modifier.size(80.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Text(
                        text = work.title(i18n),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatMoney(work.basePrice), style = MonoNumbers, color = MaterialTheme.colorScheme.primary)
                        work.originalPrice?.let { orig ->
                            Text(
                                text = formatMoney(orig),
                                style = MonoNumbers.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                                textDecoration = TextDecoration.LineThrough,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                work.promoBadge(i18n)?.let { badge ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.error)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(badge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onError, maxLines = 1)
                    }
                }
                Text(
                    text = work.subtitle(i18n),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = Saffron500, modifier = Modifier.size(15.dp))
                    Text("${work.rating} (${work.ratingCount})", style = MaterialTheme.typography.labelSmall)
                    Text(
                        "· ${work.durationMin}–${work.durationMax} ${i18n.t("min", "মি.")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (work.addOns.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(StitchMint)
                                .padding(horizontal = 7.dp, vertical = 1.dp)
                        ) {
                            Text(
                                "${work.addOns.size} ${i18n.t("add-ins", "অ্যাড-ইন")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnStitchMint,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class TileStyle { Plain, Mint, Charcoal }

/** Stitch quick-access tile: 56dp rounded square + label + small caption. */
@Composable
private fun HomeVerticalTile(
    icon: ImageVector,
    label: String,
    badge: String?,
    onClick: () -> Unit,
    style: TileStyle = TileStyle.Plain,
    badgeColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val (bg, fg) = when (style) {
        TileStyle.Plain -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.primary
        TileStyle.Mint -> StitchMint to OnStitchMint
        TileStyle.Charcoal -> CharcoalDock to ElectricLime
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .width(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        if (badge != null) {
            Text(text = badge, style = MaterialTheme.typography.bodySmall, color = badgeColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun ServiceCardList(items: List<ServiceItem>, onOpenService: (String) -> Unit) {
    val i18n = LocalI18n.current
    if (items.isEmpty()) {
        EmptyStateBox(
            icon = Icons.Rounded.Handyman,
            title = i18n.t("No services found", "কোনো সেবা পাওয়া যায়নি"),
            subtitle = i18n.t("Try another search term or category.", "অন্য শব্দ বা বিভাগ দিয়ে চেষ্টা করুন।")
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { s ->
            JanataCard(onClick = { onOpenService(s.id) }, padding = 14.dp) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!s.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ApiClient.fileUrl(s.imageUrl),
                            contentDescription = s.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(70.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        PhotoThumb(
                            photo = StitchPhotos.forServiceName(s.nameEn),
                            fallbackIcon = Icons.Rounded.Handyman,
                            corner = 14.dp,
                            modifier = Modifier.size(70.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = s.name, style = MaterialTheme.typography.titleMedium)
                        if (s.description.isNotBlank()) {
                            Text(
                                text = s.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatPriceRule(s.priceType, s.priceMin, s.priceMax, i18n),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            StarRatingRow(rating = s.avgRating, count = s.ratingCount)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryServicesScreen(
    categoryId: String,
    onBack: () -> Unit,
    onOpenService: (String) -> Unit,
) {
    val i18n = LocalI18n.current
    var catName by remember { mutableStateOf("") }
    var services by remember { mutableStateOf<List<ServiceItem>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(categoryId) {
        try {
            val cats = ApiClient.getArr("/categories")
            for (i in 0 until cats.length()) {
                val c = parseCategory(cats.getJSONObject(i))
                if (c.id == categoryId) catName = c.name
            }
            val pg = parsePaged(
                ApiClient.getObj("/services${ApiClient.qs("category_id" to categoryId, "per_page" to 100)}"),
                ::parseService
            )
            services = pg.data
        } catch (e: Exception) {
            error = e.message
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenBackHeader(
            title = catName.ifBlank { i18n.t("Services", "সেবাসমূহ") },
            subtitle = i18n.t("Tap a service to view details & book", "বিস্তারিত ও বুকিংয়ের জন্য ট্যাপ করুন"),
            onBack = onBack
        )
        ErrorBanner(error)
        if (services == null && error == null) {
            ShimmerListPlaceholder(4)
        } else {
            ServiceCardList(items = services ?: emptyList(), onOpenService = onOpenService)
        }
    }
}

@Composable
fun ServiceDetailScreen(
    serviceId: String,
    onBack: () -> Unit,
    onBookNow: (String) -> Unit,
) {
    val i18n = LocalI18n.current
    var svc by remember { mutableStateOf<ServiceItem?>(null) }
    var reviews by remember { mutableStateOf<List<ReviewItem>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(serviceId) {
        try {
            svc = parseService(ApiClient.getObj("/services/$serviceId"))
            reviews = parsePaged(ApiClient.getObj("/services/$serviceId/reviews"), ::parseReview).data
        } catch (e: Exception) {
            error = e.message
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
            title = svc?.name ?: i18n.t("Service details", "সেবার বিবরণ"),
            onBack = onBack
        )
        ErrorBanner(error)
        val s = svc
        if (s == null && error == null) {
            ShimmerListPlaceholder(3)
        } else if (s != null) {
            JanataCard(padding = 18.dp) {
                if (!s.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ApiClient.fileUrl(s.imageUrl),
                        contentDescription = s.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(Modifier.height(14.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = s.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    StarRatingRow(rating = s.avgRating, count = s.ratingCount)
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = formatPriceRule(s.priceType, s.priceMin, s.priceMax, i18n),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!s.priceUnit.isNullOrBlank()) {
                        Text(
                            text = "/ ${s.priceUnit}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }

                if (s.description.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(text = s.description, style = MaterialTheme.typography.bodyLarge)
                }

                if (s.included.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = i18n.t("What's included", "যা অন্তর্ভুক্ত"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(6.dp))
                    s.included.forEach { inc ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 3.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                            Text(text = inc, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = if (s.priceType == "range") {
                                i18n.t(
                                    "Final price is confirmed before work starts. Pay in cash after completion.",
                                    "কাজ শুরুর আগে কর্মী চূড়ান্ত দাম জানাবেন। কাজ শেষে নগদে পরিশোধ করুন।"
                                )
                            } else {
                                i18n.t("Pay the worker in cash after the job is done.", "কাজ শেষে কর্মীকে নগদে পরিশোধ করুন।")
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { onBookNow(s.id) },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 15.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(i18n.t("Book Now", "এখনই বুক করুন"), style = MaterialTheme.typography.titleMedium)
                }
            }

            Text(text = i18n.t("Customer Reviews", "গ্রাহকদের রিভিউ"), style = MaterialTheme.typography.titleLarge)
            if (reviews.isEmpty()) {
                EmptyStateBox(
                    icon = Icons.Rounded.StarOutline,
                    title = i18n.t("No reviews yet", "এখনো কোনো রিভিউ নেই"),
                    subtitle = i18n.t("Be the first to rate this service after booking.", "সেবা নেওয়ার পর প্রথম রিভিউ দিন।")
                )
            } else {
                reviews.forEach { r ->
                    JanataCard(padding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = r.customerName, style = MaterialTheme.typography.titleSmall)
                            StarRatingRow(rating = r.rating)
                        }
                        if (!r.comment.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(text = r.comment, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatWhen(r.createdAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/** Outlined rectangle tab; selected = filled brand colour, uppercase label (minimal style). */
@Composable
private fun CategoryTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val en = LocalI18n.current.lang == "en"
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp)
    ) {
        Text(
            if (en) label.uppercase() else label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/** Product-grid tile: square photo with a "Save X%" ribbon, name, then the price. */
@Composable
private fun ServiceGridTile(work: ServiceWork, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val i18n = LocalI18n.current
    Column(modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
        ) {
            val photo = StitchPhotos.forWorkCategory(work.categoryId)
            if (photo != null) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(photo),
                    contentDescription = work.title(i18n),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                Icon(
                    workCategoryIcon(work.categoryId),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp).align(Alignment.Center)
                )
            }
            work.originalPrice?.takeIf { it > work.basePrice }?.let { orig ->
                val pct = ((orig - work.basePrice) * 100.0 / orig).toInt()
                // Corner ribbon with a slanted right edge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(androidx.compose.foundation.shape.GenericShape { size, _ ->
                            moveTo(0f, 0f)
                            lineTo(size.width, 0f)
                            lineTo(size.width - size.height * 0.6f, size.height)
                            lineTo(0f, size.height)
                            close()
                        })
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(start = 8.dp, end = 22.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Text(i18n.t("Save $pct%", "$pct% ছাড়"), style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(work.title(i18n), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Tk.${work.basePrice}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            work.originalPrice?.takeIf { it > work.basePrice }?.let {
                Text("Tk.$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline, textDecoration = TextDecoration.LineThrough)
            }
        }
    }
}
