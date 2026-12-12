package com.janata.servicepoint.ui.screens.delivery

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalMall
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janata.servicepoint.data.CuisineChip
import com.janata.servicepoint.data.DeliveryCatalog
import com.janata.servicepoint.data.DeliveryKind
import com.janata.servicepoint.data.DeliveryMenuItem
import com.janata.servicepoint.data.DeliveryOrder
import com.janata.servicepoint.data.DeliveryStore
import com.janata.servicepoint.data.DeliveryVendor
import com.janata.servicepoint.data.LatLng
import com.janata.servicepoint.ui.components.EmptyStateBox
import com.janata.servicepoint.ui.components.InfoBanner
import com.janata.servicepoint.ui.components.JanataCard
import com.janata.servicepoint.ui.components.OrderChatBox
import com.janata.servicepoint.ui.components.MapPin
import com.janata.servicepoint.ui.components.OsmMapCard
import com.janata.servicepoint.ui.components.ScreenBackHeader
import com.janata.servicepoint.ui.components.SegmentedPills
import com.janata.servicepoint.ui.components.StatusPill
import com.janata.servicepoint.ui.components.SuccessBanner
import com.janata.servicepoint.ui.theme.Emerald600
import com.janata.servicepoint.ui.theme.FlashDealDark
import com.janata.servicepoint.ui.theme.FlashDealLight
import com.janata.servicepoint.ui.theme.GroceryGreenBrush
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.PromoMagentaBrush
import com.janata.servicepoint.ui.theme.PromoPink
import com.janata.servicepoint.ui.theme.PromoRose
import com.janata.servicepoint.ui.theme.Royal600
import com.janata.servicepoint.ui.theme.Saffron500
import com.janata.servicepoint.ui.theme.SuccessGreen
import com.janata.servicepoint.ui.theme.formatMoney
import com.janata.servicepoint.ui.theme.formatWhen
import kotlinx.coroutines.delay
import androidx.compose.material.icons.rounded.*
import com.janata.servicepoint.ui.components.*
import com.janata.servicepoint.ui.theme.*

@Composable
fun FoodDeliveryScreen(
    onOpenVendor: (String) -> Unit,
    onOpenRent: () -> Unit,
    onOpenServices: () -> Unit,
) {
    val i18n = LocalI18n.current
    val isPreview = LocalInspectionMode.current

    var search by remember { mutableStateOf("") }
    var selectedCuisine by remember { mutableStateOf<String?>(null) }
    var onlyOffers by remember { mutableStateOf(false) }
    var onlyPickup by remember { mutableStateOf(false) }
    var onlyFavorites by remember { mutableStateOf(false) }
    var flashVisible by remember { mutableStateOf(true) }
    var flashSeconds by remember { mutableIntStateOf(31 * 60 + 42) }
    var voucherToast by remember { mutableStateOf<String?>(null) }
    var addressDialogOpen by remember { mutableStateOf(false) }

    LaunchedEffect(flashVisible, isPreview) {
        if (isPreview || !flashVisible) return@LaunchedEffect
        while (flashSeconds > 0) {
            delay(1000)
            flashSeconds--
        }
    }

    if (addressDialogOpen) {
        DeliveryAddressDialog(onDismiss = { addressDialogOpen = false })
    }

    val banners = listOf(
        Triple(
            i18n.t("Enjoy flat 25% off bestsellers", "সেরা খাবারে ফ্ল্যাট ২৫% ছাড়"),
            i18n.t("Use code JANATA25 · Tap to apply", "JANATA25 কোড ব্যবহার করুন"),
            "🍛"
        ),
        Triple(
            i18n.t("Tk. 160 off Biryani & Pizza", "বিরিয়ানি ও পিৎজায় ৳১৬০ ছাড়"),
            i18n.t("Fresh from town kitchens in 25 min", "২৫ মিনিটে গরম খাবার আপনার দোরগোড়ায়"),
            "🍕"
        ),
        Triple(
            i18n.t("Monthly Homes & Offices · 0% Fee", "মাসিক বাসা ও অফিস · ০% ফি"),
            i18n.t("Rent flats, offices & shops directly with zero fee", "প্ল্যাটফর্ম ফি ছাড়াই সরাসরি মাসিক ভাড়া নিন"),
            "🏢"
        )
    )
    val pagerState = rememberPagerState(pageCount = { banners.size })

    val filteredVendors = remember(search, selectedCuisine, onlyOffers, onlyPickup, onlyFavorites, DeliveryStore.favoriteVendorIds.size) {
        DeliveryCatalog.foodVendors.filter { v ->
            val matchesCuisine = selectedCuisine == null || selectedCuisine in v.cuisines
            val matchesOffers = !onlyOffers || v.promoBadgeEn != null
            val matchesPickup = !onlyPickup || v.supportsPickup
            val matchesFav = !onlyFavorites || DeliveryStore.isFavorite(v.id)
            val q = search.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                v.nameEn.lowercase().contains(q) ||
                v.nameBn.contains(q) ||
                v.taglineEn.lowercase().contains(q) ||
                v.items.any { it.nameEn.lowercase().contains(q) || it.nameBn.contains(q) }
            matchesCuisine && matchesOffers && matchesPickup && matchesFav && matchesSearch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Stitch food header: light location row + favorites button, white search pill
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).clickable { addressDialogOpen = true }) {
                    Text(i18n.t("Delivery Location", "ডেলিভারি ঠিকানা"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = DeliveryStore.selectedAddress,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onlyFavorites = !onlyFavorites },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (onlyFavorites) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorites",
                        tint = if (onlyFavorites) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = {
                    Text(
                        i18n.t("Search food, biryani, pizza…", "খাবার খুঁজুন: বিরিয়ানি, পিৎজা, চা…"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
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

        // Stitch promo carousel: forest / charcoal blocks with lime code badge
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizontalPager(
                state = pagerState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                pageSpacing = 10.dp,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val (title, sub, _) = banners[page]
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (page % 2 == 0) ForestDeep else CharcoalDock)
                        .clickable {
                            if (page == 2) onOpenRent()
                            else {
                                DeliveryStore.applyVoucher("JANATA25")
                                voucherToast = i18n.t("Voucher JANATA25 applied (25% off)!", "JANATA25 কুপন যোগ হয়েছে (২৫% ছাড়)!")
                            }
                        }
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LimeBadge(if (page == 2) i18n.t("0% FEE", "০% ফি") else "CODE: JANATA25")
                    Text(text = title, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(text = sub, style = MaterialTheme.typography.bodySmall, color = StitchMint, maxLines = 2)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                repeat(banners.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(if (active) 20.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                    )
                }
            }
        }

        // Voucher applied toast
        voucherToast?.let { msg ->
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                SuccessBanner(msg)
            }
        }

        // Shortcut Quick Strip (Offers, Pick-up, Home Works, Rent)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ShortcutIconBubble(
                emoji = "🏷️",
                label = i18n.t("Offers", "অফার"),
                selected = onlyOffers,
                badge = null,
                onClick = { onlyOffers = !onlyOffers }
            )
            ShortcutIconBubble(
                emoji = "🛍️",
                label = i18n.t("Pick-up", "পিক-আপ"),
                selected = onlyPickup,
                badge = i18n.t("Up to -25%", "-২৫%"),
                onClick = { onlyPickup = !onlyPickup }
            )
            ShortcutIconBubble(
                emoji = "🛠️",
                label = i18n.t("Works", "সার্ভিস"),
                selected = false,
                badge = i18n.t("Add-ins", "অ্যাড-ইন"),
                onClick = onOpenServices
            )
            ShortcutIconBubble(
                emoji = "🏢",
                label = i18n.t("Rent", "ভাড়া"),
                selected = false,
                badge = i18n.t("0% Fee", "০% ফি"),
                onClick = onOpenRent
            )
        }

        // Cuisines Horizontal Circle Strip
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = i18n.t("Cuisines", "জনপ্রিয় খাবার"), style = MaterialTheme.typography.headlineMedium)
                if (selectedCuisine != null) {
                    TextButton(onClick = { selectedCuisine = null }) {
                        Text(i18n.t("Show all", "সব দেখুন"))
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DeliveryCatalog.foodCuisines.forEach { c ->
                    CuisineCircleItem(
                        chip = c,
                        selected = selectedCuisine == c.id,
                        accent = PromoRose,
                        onClick = { selectedCuisine = if (selectedCuisine == c.id) null else c.id }
                    )
                }
            }
        }

        // Promo Cards Carousel
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PromoDealCard(
                emoji = "🍛",
                headline = i18n.t("Tk. 160 off", "৳১৬০ ছাড়"),
                sub = i18n.t("Code: JANATA25", "কোড: JANATA25"),
                brush = HeroEmeraldBrush,
                onClick = {
                    DeliveryStore.applyVoucher("JANATA25")
                    voucherToast = i18n.t("Voucher JANATA25 applied (up to ৳160 off)!", "JANATA25 কুপন যোগ হয়েছে!")
                }
            )
            PromoDealCard(
                emoji = "🚚",
                headline = i18n.t("Free Delivery", "ফ্রি ডেলিভারি"),
                sub = i18n.t("Code: FREEDEL", "কোড: FREEDEL"),
                brush = ActiveTrackerBrush,
                onClick = {
                    DeliveryStore.applyVoucher("FREEDEL")
                    voucherToast = i18n.t("Free delivery voucher FREEDEL applied!", "FREEDEL ফ্রি ডেলিভারি কুপন যোগ হয়েছে!")
                }
            )
            PromoDealCard(
                emoji = "🏢",
                headline = i18n.t("Monthly Rent", "মাসিক ভাড়া"),
                sub = i18n.t("0% Platform Fee", "০% প্ল্যাটফর্ম ফি"),
                brush = HeroEmeraldBrush,
                onClick = onOpenRent
            )
        }

        // Flash Deals Countdown Card
        AnimatedVisibility(visible = flashVisible) {
            val mins = flashSeconds / 60
            val secs = flashSeconds % 60
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clickable {
                        DeliveryStore.applyVoucher("JANATA25")
                        voucherToast = i18n.t("Flash Deal 25% off (JANATA25) activated!", "ফ্ল্যাশ ডিল ২৫% ছাড় চালু হয়েছে!")
                    },
                shape = RoundedCornerShape(18.dp),
                color = if (i18n.isDark) FlashDealDark else FlashDealLight
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(PromoRose.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, tint = PromoRose)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = i18n.t("Save 25% · Flash Deals", "২৫% সাশ্রয় · ফ্ল্যাশ ডিল"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = i18n.t("Limited time town offers · Tap to claim", "সীমিত সময়ের অফার · নিতে ট্যাপ করুন"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TimerBox(String.format("%02d", mins))
                        Text(":", fontWeight = FontWeight.Bold, color = PromoRose)
                        TimerBox(String.format("%02d", secs))
                    }
                    IconButton(onClick = { flashVisible = false }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Popular Restaurants List
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (onlyFavorites) i18n.t("Favorite Restaurants", "পছন্দের রেস্তোরাঁ")
                    else i18n.t("Popular Restaurants", "জনপ্রিয় রেস্তোরাঁ"),
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "${filteredVendors.size} ${i18n.t("places", "টি")}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (filteredVendors.isEmpty()) {
                EmptyStateBox(
                    icon = Icons.Rounded.Restaurant,
                    title = i18n.t("No restaurants match your filters", "কোনো রেস্তোরাঁ পাওয়া যায়নি"),
                    actionLabel = i18n.t("Reset filters", "ফিল্টার মুছুন"),
                    onAction = {
                        search = ""
                        selectedCuisine = null
                        onlyOffers = false
                        onlyPickup = false
                        onlyFavorites = false
                    }
                )
            } else {
                filteredVendors.forEach { v ->
                    VendorCard(vendor = v, onClick = { onOpenVendor(v.id) })
                }
            }
        }
    }
}

@Composable
fun GroceryDeliveryScreen(
    onOpenVendor: (String) -> Unit,
) {
    val i18n = LocalI18n.current
    val haptics = LocalHapticFeedback.current
    var search by remember { mutableStateOf("") }
    var selectedAisle by remember { mutableStateOf<String?>(null) }
    var addressDialogOpen by remember { mutableStateOf(false) }

    if (addressDialogOpen) {
        DeliveryAddressDialog(onDismiss = { addressDialogOpen = false })
    }

    val allGroceryItems = remember {
        DeliveryCatalog.groceryVendors.flatMap { v -> v.items.map { v to it } }
    }

    val filteredItems = remember(search, selectedAisle) {
        val q = search.trim().lowercase()
        allGroceryItems.filter { (v, item) ->
            val aisleOk = selectedAisle == null || item.categoryTag == selectedAisle
            val qOk = q.isEmpty() ||
                item.nameEn.lowercase().contains(q) ||
                item.nameBn.contains(q) ||
                v.nameEn.lowercase().contains(q)
            aisleOk && qOk
        }
    }

    val filteredStores = remember(search, selectedAisle) {
        val q = search.trim().lowercase()
        DeliveryCatalog.groceryVendors.filter { v ->
            val aisleOk = selectedAisle == null || selectedAisle in v.cuisines || v.items.any { it.categoryTag == selectedAisle }
            val qOk = q.isEmpty() || v.nameEn.lowercase().contains(q) || v.items.any { it.nameEn.lowercase().contains(q) || it.nameBn.contains(q) }
            aisleOk && qOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Lush Emerald Grocery Hero
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(GroceryGreenBrush)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(Color.White.copy(alpha = 0.08f), radius = size.width * 0.35f, center = Offset(size.width * 0.9f, size.height * 0.18f))
            }
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.clickable { addressDialogOpen = true }
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(
                        text = DeliveryStore.selectedAddress,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }

                Column {
                    Text(
                        text = i18n.t("JanataMart & Fresh Bazar", "জনতামার্ট ও তাজা কাঁচাবাজার"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = i18n.t("Delivered in 15–25 min · Freshness guaranteed", "১৫–২৫ মিনিটে ডেলিভারি · টাটকা পণ্যের নিশ্চয়তা"),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(i18n.t("Search rice, eggs, milk, onions…", "খুঁজুন: চাল, ডিম, দুধ, পেঁয়াজ…")) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Emerald600) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) { Icon(Icons.Rounded.Close, contentDescription = "Clear") }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Grocery Aisles
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = i18n.t("Shop by Aisle", "ক্যাটাগরি"), style = MaterialTheme.typography.titleLarge)
                if (selectedAisle != null) {
                    TextButton(onClick = { selectedAisle = null }) { Text(i18n.t("All", "সব")) }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DeliveryCatalog.groceryAisles.forEach { a ->
                    CuisineCircleItem(
                        chip = a,
                        selected = selectedAisle == a.id,
                        accent = Emerald600,
                        onClick = { selectedAisle = if (selectedAisle == a.id) null else a.id }
                    )
                }
            }
        }

        // Quick 1-Tap Essentials Grid
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text = i18n.t("Express Daily Essentials", "দ্রুত নিত্যপণ্য"), style = MaterialTheme.typography.titleLarge)
            val displayItems = filteredItems.take(10)
            displayItems.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { (vendor, item) ->
                        val qty = DeliveryStore.qtyOf(item.id)
                        JanataCard(modifier = Modifier.weight(1f), padding = 12.dp) {
                            PhotoThumb(
                                photo = StitchPhotos.forFoodTag(item.categoryTag),
                                fallbackEmoji = item.emoji,
                                corner = 14.dp,
                                modifier = Modifier.fillMaxWidth().height(84.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = item.name(i18n),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                minLines = 2
                            )
                            Text(
                                text = "${item.unit(i18n)} · ${vendor.name(i18n)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = formatMoney(item.price),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    item.originalPrice?.let { orig ->
                                        Text(
                                            text = formatMoney(orig),
                                            style = MaterialTheme.typography.labelSmall,
                                            textDecoration = TextDecoration.LineThrough,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (qty == 0) {
                                    Surface(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            DeliveryStore.addToCart(vendor, item)
                                        },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "Add",
                                            tint = Color.White,
                                            modifier = Modifier.padding(6.dp).size(18.dp)
                                        )
                                    }
                                } else {
                                    QtyStepperPill(
                                        qty = qty,
                                        onDec = { DeliveryStore.decrementItem(item.id) },
                                        onInc = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            DeliveryStore.addToCart(vendor, item)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        // Local Grocery & Mart Stores
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = i18n.t("Local Mart & Bazar Stores", "স্থানীয় মার্ট ও বাজার"), style = MaterialTheme.typography.titleLarge)
            filteredStores.forEach { v ->
                VendorCard(vendor = v, onClick = { onOpenVendor(v.id) })
            }
        }
    }
}

@Composable
fun VendorMenuScreen(
    vendorId: String,
    onBack: () -> Unit,
    onOpenCart: () -> Unit,
    onOrderByMessage: (String) -> Unit = {},
) {
    val i18n = LocalI18n.current
    val haptics = LocalHapticFeedback.current
    val vendor = remember(vendorId) { DeliveryCatalog.vendorById(vendorId) }
    var search by remember { mutableStateOf("") }

    if (vendor == null) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            ScreenBackHeader(title = i18n.t("Store", "দোকান"), onBack = onBack)
            EmptyStateBox(icon = Icons.Rounded.Storefront, title = i18n.t("Store not found", "দোকান পাওয়া যায়নি"))
        }
        return
    }

    val isFav = DeliveryStore.isFavorite(vendor.id)
    val items = remember(vendor, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) vendor.items
        else vendor.items.filter { it.nameEn.lowercase().contains(q) || it.nameBn.contains(q) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .padding(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenBackHeader(
            title = vendor.name(i18n),
            subtitle = "${vendor.etaMin}–${vendor.etaMax} ${i18n.t("min", "মিনিট")} · ★ ${vendor.rating}",
            onBack = onBack,
            trailing = {
                IconButton(onClick = { DeliveryStore.toggleFavorite(vendor.id) }) {
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFav) PromoRose else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )

        // Store hero banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(ForestDeep)
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    vendor.promoBadge(i18n)?.let { badge ->
                        Surface(shape = CircleShape, color = ElectricLime) {
                            Text(
                                text = badge,
                                color = OnElectricLime,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(text = vendor.name(i18n), style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(text = vendor.tagline(i18n), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "🚚 ${formatMoney(vendor.deliveryFee)} · ${i18n.t("Min", "ন্যূনতম")} ${formatMoney(vendor.minOrder)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
                PhotoThumb(
                    photo = StitchPhotos.forVendor(vendor.id, vendor.cuisines),
                    fallbackEmoji = vendor.emoji,
                    corner = 20.dp,
                    modifier = Modifier.size(92.dp)
                )
            }
        }

        // Quick Floating Message Auto-Order trigger scoped directly to this Shop
        Surface(
            onClick = { onOrderByMessage(vendor.id) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = i18n.t("Message to Auto-Order from this Shop", "মেসেজ লিখে এই দোকান থেকে অটো-অর্ডার করুন"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = i18n.t("Type items like \"2 kacchi & 1 borhani\" and checkout in 1 tap", "যেমন: \"২টা কাচ্চি ও ১টা বোরহানি\" লিখে ১ ট্যাপে অর্ডার করুন"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
        }

        if (DeliveryStore.cartVendor != null && DeliveryStore.cartVendor?.id != vendor.id) {
            InfoBanner(
                i18n.t(
                    "Your cart has items from ${DeliveryStore.cartVendor!!.nameEn}. Adding an item here starts a fresh cart.",
                    "আপনার কার্টে অন্য দোকানের পণ্য আছে। এখান থেকে যোগ করলে নতুন কার্ট শুরু হবে।"
                )
            )
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text(i18n.t("Search menu items…", "মেনু খুঁজুন…")) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        items.forEach { item ->
            val qty = DeliveryStore.qtyOf(item.id)
            JanataCard(padding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PhotoThumb(
                        photo = StitchPhotos.forFoodTag(item.categoryTag),
                        fallbackEmoji = item.emoji,
                        modifier = Modifier.size(80.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(text = item.name(i18n), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                            if (item.isPopular) {
                                Surface(shape = CircleShape, color = Saffron500.copy(alpha = 0.18f)) {
                                    Text(
                                        text = i18n.t("Popular", "জনপ্রিয়"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFB45309),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = item.desc(i18n),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = formatMoney(item.price),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            item.originalPrice?.let { orig ->
                                Text(
                                    text = formatMoney(orig),
                                    style = MaterialTheme.typography.bodySmall,
                                    textDecoration = TextDecoration.LineThrough,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "· ${item.unit(i18n)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (qty == 0) {
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                DeliveryStore.addToCart(vendor, item)
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" ${i18n.t("Add", "যোগ")}")
                        }
                    } else {
                        QtyStepperPill(
                            qty = qty,
                            onDec = { DeliveryStore.decrementItem(item.id) },
                            onInc = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                DeliveryStore.addToCart(vendor, item)
                            }
                        )
                    }
                }
            }
        }

        if (DeliveryStore.cartItemCount > 0) {
            Button(
                onClick = onOpenCart,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 15.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.ShoppingCart, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("${i18n.t("Review Cart", "কার্ট দেখুন")} (${DeliveryStore.cartItemCount}) · ${formatMoney(DeliveryStore.grandTotal())}")
            }
        }
    }
}

@Composable
fun CartCheckoutScreen(
    onBack: () -> Unit,
    onAddMore: (String) -> Unit,
    onOrderPlaced: (String) -> Unit,
) {
    val i18n = LocalI18n.current
    val vendor = DeliveryStore.cartVendor
    var address by remember { mutableStateOf(DeliveryStore.selectedAddress) }
    var pin by remember { mutableStateOf(DeliveryStore.selectedLocation) }
    var note by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenBackHeader(
            title = i18n.t("Your Cart", "আপনার কার্ট"),
            subtitle = vendor?.name(i18n),
            onBack = onBack,
            trailing = {
                if (vendor != null) {
                    TextButton(onClick = { DeliveryStore.clearCart() }) {
                        Text(i18n.t("Clear", "মুছুন"), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )

        if (vendor == null || DeliveryStore.cart.isEmpty()) {
            EmptyStateBox(
                icon = Icons.Rounded.ShoppingBag,
                title = i18n.t("Your cart is empty", "আপনার কার্ট খালি"),
                subtitle = i18n.t("Add meals from restaurants or daily items from JanataMart.", "রেস্তোরাঁ বা গ্রোসারি থেকে পছন্দের পণ্য যোগ করুন।"),
                actionLabel = i18n.t("Browse Food & Grocery", "খাবার ও বাজার দেখুন"),
                onAction = onBack
            )
            return
        }

        // Items list
        JanataCard(padding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "${vendor.emoji} ${vendor.name(i18n)}", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { onAddMore(vendor.id) }) {
                    Text("+ ${i18n.t("Add more", "আরও যোগ")}")
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            DeliveryStore.cart.forEach { line ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "${line.item.emoji} ${line.item.name(i18n)}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = formatMoney(line.item.price * line.qty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    QtyStepperPill(
                        qty = line.qty,
                        onDec = { DeliveryStore.decrementItem(line.item.id) },
                        onInc = { DeliveryStore.addToCart(vendor, line.item) }
                    )
                }
            }
        }

        // Vouchers
        JanataCard(padding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.LocalOffer, contentDescription = null, tint = PromoRose)
                Text(text = i18n.t("Apply Promo Voucher", "প্রোমো কুপন ব্যবহার করুন"), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = DeliveryStore.appliedVoucher == "JANATA25",
                    onClick = { DeliveryStore.applyVoucher("JANATA25") },
                    label = { Text("JANATA25 · 25% OFF") }
                )
                FilterChip(
                    selected = DeliveryStore.appliedVoucher == "FREEDEL",
                    onClick = { DeliveryStore.applyVoucher("FREEDEL") },
                    label = { Text("FREEDEL · Free Delivery") }
                )
            }
        }

        // Delivery Address & Map Pin
        JanataCard(padding = 16.dp) {
            Text(text = i18n.t("Delivery Address", "ডেলিভারির ঠিকানা"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            OsmMapCard(
                pins = listOf(MapPin(pin.lat, pin.lng, color = Royal600, label = i18n.t("Deliver here", "এখানে দিন"))),
                center = pin,
                onPick = { pin = it },
                showMyLocationButton = true,
                height = 180.dp
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(i18n.t("House, flat, road", "বাসা, ফ্ল্যাট, রোড")) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(i18n.t("Rider instructions (optional)", "রাইডারের জন্য নির্দেশনা (ঐচ্ছিক)")) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Bill Summary
        JanataCard(padding = 16.dp) {
            Text(text = i18n.t("Bill Summary", "বিলের হিসাব"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            BillRow(i18n.t("Subtotal", "মোট মূল্য"), formatMoney(DeliveryStore.cartSubtotal))
            BillRow(i18n.t("Delivery fee", "ডেলিভারি চার্জ"), formatMoney(DeliveryStore.deliveryFeeAmount()))
            if (DeliveryStore.discountAmount() > 0) {
                BillRow(i18n.t("Voucher discount", "কুপন ছাড়"), "-${formatMoney(DeliveryStore.discountAmount())}", highlight = true)
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = i18n.t("Total (Cash on Delivery)", "সর্বমোট (নগদ পরিশোধ)"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(text = formatMoney(DeliveryStore.grandTotal()), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }

        InfoBanner(i18n.t("Pay the rider in cash when your order arrives.", "পণ্য হাতে পেয়ে রাইডারকে নগদে পরিশোধ করুন।"))

        Button(
            onClick = {
                val order = DeliveryStore.placeOrder(address, pin, note)
                onOrderPlaced(order.id)
            },
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Payments, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("${i18n.t("Place Order", "অর্ডার নিশ্চিত করুন")} · ${formatMoney(DeliveryStore.grandTotal())}", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun DeliveryOrderTrackScreen(
    orderId: String,
    customerName: String = "Customer",
    onBack: () -> Unit,
) {
    val i18n = LocalI18n.current
    val order = DeliveryStore.orderById(orderId)

    var activeRoleView by remember { mutableStateOf("customer") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenBackHeader(
            title = order?.code ?: i18n.t("Delivery Order", "ডেলিভারি অর্ডার"),
            subtitle = order?.vendorName,
            onBack = onBack
        )

        if (order == null) {
            EmptyStateBox(icon = Icons.AutoMirrored.Rounded.ReceiptLong, title = i18n.t("Order not found", "অর্ডার পাওয়া যায়নি"))
            return
        }

        val stages = listOf(
            "placed" to i18n.t("Placed", "গৃহীত"),
            "preparing" to i18n.t("Preparing", "প্রস্তুত"),
            "on_the_way" to i18n.t("On way", "পথে"),
            "delivered" to i18n.t("Delivered", "সম্পন্ন")
        )
        val stageIdx = stages.indexOfFirst { it.first == order.status }.coerceAtLeast(0)

        // Foodpanda Status Tracker Card
        JanataCard(padding = 18.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (order.status) {
                            "placed" -> i18n.t("Order received by ${order.vendorName}", "অর্ডার গ্রহণ করা হয়েছে")
                            "preparing" -> i18n.t("Kitchen is preparing your items 👨‍🍳", "আপনার খাবার তৈরি হচ্ছে 👨‍🍳")
                            "on_the_way" -> i18n.t("Rider Rafiq is heading to you 🛵 (~10 min)", "রাইডার রফিক আপনার ঠিকানায় আসছেন 🛵 (~১০ মিনিট)")
                            else -> i18n.t("Delivered! Enjoy your meal 🎉", "ডেলিভারি সম্পন্ন হয়েছে! 🎉")
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(text = formatWhen(order.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill(status = order.status)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                stages.forEachIndexed { i, (_, label) ->
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(if (i <= stageIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (i == stageIdx) FontWeight.Bold else FontWeight.Normal,
                            color = if (i <= stageIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Live rider map interpolation
        val progressFraction = when (order.status) {
            "placed" -> 0.1f
            "preparing" -> 0.25f
            "on_the_way" -> 0.68f
            else -> 1f
        }
        val riderLat = order.vendorLocation.lat + (order.customerLocation.lat - order.vendorLocation.lat) * progressFraction
        val riderLng = order.vendorLocation.lng + (order.customerLocation.lng - order.vendorLocation.lng) * progressFraction

        JanataCard(padding = 16.dp) {
            Text(text = i18n.t("Live Rider Location", "লাইভ রাইডার অবস্থান"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            OsmMapCard(
                pins = listOf(
                    MapPin(order.customerLocation.lat, order.customerLocation.lng, color = Royal600, label = i18n.t("You", "আপনি")),
                    MapPin(riderLat, riderLng, color = SuccessGreen, label = i18n.t("Rider Rafiq", "রাইডার রফিক"), pulse = order.status != "delivered")
                ),
                height = 200.dp
            )
            Spacer(Modifier.height(8.dp))
            Text(text = "📍 ${order.address}", style = MaterialTheme.typography.bodyMedium)
            if (order.note.isNotBlank()) {
                Text(text = "📝 ${order.note}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Foodpanda Interactive Live Chat Box (Customer ↔ Rider Switcher)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = i18n.t("Rider Chat Interface", "রাইডার চ্যাট ইন্টারফেস"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                SegmentedPills(
                    options = listOf(
                        "customer" to "🧑‍💼 ${i18n.t("Customer View", "গ্রাহক ভিউ")}",
                        "rider" to "🛵 ${i18n.t("Rider View", "রাইডার ভিউ")}"
                    ),
                    selected = activeRoleView,
                    onSelect = { activeRoleView = it }
                )
            }

            if (activeRoleView == "rider") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "🛵 ${i18n.t("Viewing as Rider Rafiqul Islam", "রাইডার রফিকুল ইসলাম ভিউ")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        if (order.status != "delivered") {
                            TextButton(
                                onClick = { DeliveryStore.advanceOrderStatus(order.id) }
                            ) {
                                Text(
                                    text = i18n.t("Advance Step →", "ধাপ বাড়ান →"),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else if (order.status != "delivered") {
                OutlinedButton(
                    onClick = { DeliveryStore.advanceOrderStatus(order.id) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.DeliveryDining, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(i18n.t("Simulate Next Delivery Step", "পরবর্তী ডেলিভারি ধাপ দেখুন"))
                }
            }

            if (activeRoleView == "customer") {
                OrderChatBox(
                    threadType = "food_delivery",
                    threadId = order.id,
                    counterpartName = "Rafiqul Islam",
                    counterpartRoleLabel = i18n.t("Delivery Rider", "ডেলিভারি রাইডার"),
                    counterpartPhone = "01711000222",
                    myRole = "customer",
                    myName = customerName,
                    initialGreeting = i18n.t(
                        "Assalamu Alaikum! I'm Rafiq, your delivery rider for ${order.code}. Picking up from ${order.vendorName} now — message me anytime 🛵",
                        "আসসালামু আলাইকুম! আমি আপনার ডেলিভারি রাইডার রফিক (${order.code})। ${order.vendorName} থেকে অর্ডার নিয়ে আসছি — প্রয়োজনে মেসেজ দিন 🛵"
                    ),
                    enableDemoAutoReply = true
                )
            } else {
                OrderChatBox(
                    threadType = "food_delivery",
                    threadId = order.id,
                    counterpartName = customerName,
                    counterpartRoleLabel = i18n.t("Customer", "গ্রাহক"),
                    counterpartPhone = "01711000111",
                    myRole = "rider",
                    myName = "Rafiqul Islam",
                    initialGreeting = null,
                    enableDemoAutoReply = false
                )
            }
        }

        JanataCard(padding = 16.dp) {
            Text(text = i18n.t("Order Receipt", "অর্ডারের রসিদ"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            order.items.forEach { line ->
                BillRow("${line.qty}× ${line.item.name(i18n)}", formatMoney(line.item.price * line.qty))
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            BillRow(i18n.t("Delivery fee", "ডেলিভারি চার্জ"), formatMoney(order.deliveryFee))
            if (order.discount > 0) {
                BillRow(i18n.t("Discount", "ছাড়"), "-${formatMoney(order.discount)}", highlight = true)
            }
            BillRow(i18n.t("Total (Cash)", "মোট (নগদ)"), formatMoney(order.total), highlight = true)
        }
    }
}

@Composable
fun DeliveryOrdersList(
    onOpenOrder: (String) -> Unit,
    onBrowseFood: () -> Unit,
) {
    val i18n = LocalI18n.current
    if (DeliveryStore.orders.isEmpty()) {
        EmptyStateBox(
            icon = Icons.Rounded.ShoppingBag,
            title = i18n.t("No food orders yet", "এখনো কোনো খাবারের অর্ডার নেই"),
            subtitle = i18n.t("Order hot meals from top restaurants in your town.", "শহরের সেরা রেস্তোরাঁ থেকে গরম খাবার অর্ডার করুন।"),
            actionLabel = i18n.t("Order Food Now", "খাবার অর্ডার করুন"),
            onAction = onBrowseFood
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DeliveryStore.orders.forEach { o ->
            val steps = listOf(i18n.t("Placed", "গৃহীত"), i18n.t("Preparing", "প্রস্তুত"), i18n.t("On way", "পথে"), i18n.t("Delivered", "পৌঁছেছে"))
            val cur = listOf("placed", "preparing", "on_the_way", "delivered").indexOf(o.status).coerceAtLeast(0)
            com.janata.servicepoint.ui.components.StitchOrderCard(
                code = o.code,
                status = o.status,
                title = o.vendorName,
                sub = "${o.items.sumOf { it.qty }} ${i18n.t("items", "টি পণ্য")} · ${i18n.t("Cash on Delivery", "ক্যাশ অন ডেলিভারি")} · ${formatWhen(o.createdAt)}",
                amount = formatMoney(o.total),
                onClick = { onOpenOrder(o.id) },
                steps = if (o.status != "delivered") steps else null,
                currentStep = cur,
                action = if (o.status == "delivered") i18n.t("Receipt", "রসিদ") else i18n.t("Track & Chat", "ট্র্যাক ও চ্যাট"),
                actionPrimary = o.status != "delivered"
            )
        }
    }
}

// ---------------- SHARED DELIVERY UI BUILDING BLOCKS ----------------

/** Stitch pill filter chip with optional red badge (Offers, Pick-up, Works, Rent). */
@Composable
private fun ShortcutIconBubble(
    emoji: String,
    label: String,
    selected: Boolean,
    badge: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        if (!badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) ElectricLime else MaterialTheme.colorScheme.error)
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(badge, style = MaterialTheme.typography.labelSmall, color = if (selected) OnElectricLime else MaterialTheme.colorScheme.onError, maxLines = 1)
            }
        }
    }
}

private fun cuisineIcon(id: String): ImageVector? = when (id) {
    "biryani", "rice_dal" -> Icons.Rounded.RiceBowl
    "khichuri", "soups" -> Icons.Rounded.SoupKitchen
    "pizza" -> Icons.Rounded.LocalPizza
    "burgers" -> Icons.Rounded.LunchDining
    "pasta" -> Icons.Rounded.RamenDining
    "chicken" -> Icons.Rounded.KebabDining
    "snacks", "snacks_drinks" -> Icons.Rounded.BakeryDining
    "dairy" -> Icons.Rounded.Egg
    "vegetables", "fruits" -> Icons.Rounded.Eco
    "household" -> Icons.Rounded.CleaningServices
    else -> null
}

/** Stitch icon circle (cuisines / aisles): filled emerald when selected. */
@Composable
private fun CuisineCircleItem(
    chip: CuisineChip,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val i18n = LocalI18n.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(64.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            val icon = cuisineIcon(chip.id)
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            } else {
                Text(text = chip.emoji, fontSize = 24.sp)
            }
        }
        Text(
            text = chip.label(i18n),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/** Stitch promo block: flat forest/charcoal, lime code badge. */
@Composable
private fun PromoDealCard(
    emoji: String,
    headline: String,
    sub: String,
    brush: Brush,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(170.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(brush)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LimeBadge(sub)
        Text(text = headline, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TimerBox(value: String) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(CharcoalDock).padding(horizontal = 7.dp, vertical = 4.dp)
    ) {
        Text(text = value, color = ElectricLime, style = MonoNumbers)
    }
}

/** Stitch restaurant card: white card, title + tagline, rating · ETA · delivery, red promo badge, favorite. */
@Composable
private fun VendorCard(vendor: DeliveryVendor, onClick: () -> Unit) {
    val i18n = LocalI18n.current
    val isFav = DeliveryStore.isFavorite(vendor.id)
    JanataCard(onClick = onClick, padding = 14.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PhotoThumb(
                photo = StitchPhotos.forVendor(vendor.id, vendor.cuisines),
                fallbackIcon = if (vendor.kind == DeliveryKind.FOOD) Icons.Rounded.Restaurant else Icons.Rounded.Storefront,
                modifier = Modifier.size(76.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                    Text(text = vendor.name(i18n), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    vendor.promoBadge(i18n)?.let { PromoBadge(it) }
                }
                Text(text = vendor.tagline(i18n), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = Saffron500, modifier = Modifier.size(15.dp))
                    Text(text = "${vendor.rating} (${vendor.ratingCount})", style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = "· ${vendor.etaMin}–${vendor.etaMax} ${i18n.t("min", "মি.")} · ${formatMoney(vendor.deliveryFee)} ${i18n.t("delivery", "ডেলিভারি")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { DeliveryStore.toggleFavorite(vendor.id) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFav) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun QtyStepperPill(qty: Int, onDec: () -> Unit, onInc: () -> Unit) {
    StitchStepper(qty = qty, onMinus = onDec, onPlus = onInc)
}

@Composable
private fun BillRow(label: String, amount: String, highlight: Boolean = false) {
    BillLine(label = label, amount = amount, bold = highlight)
}

@Composable
private fun DeliveryAddressDialog(onDismiss: () -> Unit) {
    val i18n = LocalI18n.current
    var addr by remember { mutableStateOf(DeliveryStore.selectedAddress) }
    var pin by remember { mutableStateOf(DeliveryStore.selectedLocation) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(i18n.t("Delivery Location", "ডেলিভারির ঠিকানা")) },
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
            Button(
                onClick = {
                    DeliveryStore.updateAddress(addr, pin)
                    onDismiss()
                }
            ) {
                Text(i18n.t("Save", "সংরক্ষণ"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(i18n.t("Cancel", "বাতিল")) }
        }
    )
}
