package com.janata.servicepoint.ui.screens.rent

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.data.AreaItem
import com.janata.servicepoint.data.DEFAULT_DHAKA
import com.janata.servicepoint.data.DeliveryStore
import com.janata.servicepoint.data.LatLng
import com.janata.servicepoint.data.Paged
import com.janata.servicepoint.data.PlatformRentListing
import com.janata.servicepoint.data.RentCatalog
import com.janata.servicepoint.data.RentEnquiry
import com.janata.servicepoint.data.RentListing
import com.janata.servicepoint.data.RentStore
import com.janata.servicepoint.data.UserMe
import com.janata.servicepoint.data.parseArea
import com.janata.servicepoint.data.parsePaged
import com.janata.servicepoint.data.parseRentListing
import com.janata.servicepoint.data.str
import com.janata.servicepoint.ui.components.EmptyStateBox
import com.janata.servicepoint.ui.components.ErrorBanner
import com.janata.servicepoint.ui.components.JanataCard
import com.janata.servicepoint.ui.components.MapPin
import com.janata.servicepoint.ui.components.MultiPhotoPicker
import com.janata.servicepoint.ui.components.OsmMapCard
import com.janata.servicepoint.ui.components.PagerBar
import com.janata.servicepoint.ui.components.PhotoGalleryStrip
import com.janata.servicepoint.ui.components.ScreenBackHeader
import com.janata.servicepoint.ui.components.ShimmerListPlaceholder
import com.janata.servicepoint.ui.components.StatusPill
import com.janata.servicepoint.ui.components.StepBadgeTitle
import com.janata.servicepoint.ui.components.SuccessBanner
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.RentGoldBrush
import androidx.compose.material.icons.rounded.*
import com.janata.servicepoint.ui.components.*
import com.janata.servicepoint.ui.theme.*
import com.janata.servicepoint.ui.theme.Royal600
import com.janata.servicepoint.ui.theme.SuccessGreen
import com.janata.servicepoint.ui.theme.SuccessSoft
import com.janata.servicepoint.ui.theme.formatMoney
import com.janata.servicepoint.ui.theme.formatWhen
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

private val PROPERTY_TYPES = listOf("flat", "office", "house", "shop", "room", "sublet")
private val TENANT_TYPES = listOf("any", "family", "bachelor", "office")

/** Stitch pill filter chip: emerald when selected, white with hairline otherwise. */
@Composable
fun StitchFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

/** Stitch listing card: media with lime ৳0 FEE + charcoal type badges, mono rent, 3-up facts, primary CTA. */
@Composable
fun PlatformRentCard(listing: PlatformRentListing, onClick: () -> Unit) {
    val i18n = LocalI18n.current
    JanataCard(onClick = onClick, padding = 0.dp) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .background(ForestDeep)
        ) {
            if (listing.photoUrls.isNotEmpty()) {
                AsyncImage(
                    model = ApiClient.fileUrl(listing.photoUrls.first()),
                    contentDescription = listing.title(i18n),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(StitchPhotos.forRentType(listing.propertyType)),
                    contentDescription = listing.title(i18n),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            LimeBadge(i18n.t("৳0 FEE", "৳০ ফি"), modifier = Modifier.align(Alignment.TopStart).padding(12.dp))
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .clip(CircleShape)
                    .background(CharcoalDock)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    "${i18n.rentTypeLabel(listing.propertyType)} · ${i18n.tenantLabel(listing.tenantType)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(listing.title(i18n), style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = buildString {
                            append(listing.areaName)
                            if (listing.propertyType in listOf("office", "shop")) {
                                listing.sizeSqft?.let { append(" · $it sq ft") }
                            } else {
                                append(" · ${listing.bedrooms} ${i18n.t("bed", "বেড")} · ${listing.bathrooms} ${i18n.t("bath", "বাথ")}")
                                listing.sizeSqft?.let { append(" · $it sq ft") }
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        Text(i18n.t("Verified owner", "যাচাইকৃত মালিক"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatMoney(listing.rentAmount), style = MonoNumbers, color = MaterialTheme.colorScheme.primary)
                    Text("/${i18n.t("month", "মাস")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(vertical = 8.dp)
            ) {
                listOf(
                    formatMoney(listing.advanceAmount) to i18n.t("Advance", "অগ্রিম"),
                    "${listing.minMonths} ${i18n.t("mo", "মাস")}" to i18n.t("Min", "ন্যূনতম"),
                    i18n.t("Now", "এখন") to i18n.t("Available", "খালি")
                ).forEach { (v, l) ->
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(v, style = MonoNumbers, maxLines = 1)
                        Text(l, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onClick)
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (listing.allowMonthlyBooking) i18n.t("Book Monthly Rent", "মাসিক ভাড়া বুক করুন") else i18n.t("View & Contact Owner", "দেখুন ও মালিকের সাথে যোগাযোগ"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
fun RentListingCard(listing: RentListing, onClick: () -> Unit) {
    val i18n = LocalI18n.current
    JanataCard(onClick = onClick, padding = 0.dp) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(165.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (listing.photos.isNotEmpty()) {
                AsyncImage(
                    model = ApiClient.fileUrl(listing.photos.first()),
                    contentDescription = listing.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(StitchPhotos.forRentType(listing.propertyType)),
                    contentDescription = listing.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                shape = CircleShape,
                color = Color.White
            ) {
                Text(
                    text = i18n.t("0% Fee", "০% ফি"),
                    color = SuccessGreen,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            if (listing.photos.size > 1) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                        Text(text = "${listing.photos.size}", color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            if (listing.status != "approved") {
                Box(modifier = Modifier.align(Alignment.TopStart).padding(10.dp)) {
                    StatusPill(status = listing.status)
                }
            }
        }
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formatMoney(listing.rentAmount),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "/${i18n.t("month", "মাস")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp, start = 2.dp)
                    )
                }
                Text(
                    text = "📍 ${listing.areaName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = listing.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${i18n.rentTypeLabel(listing.propertyType)} · ${listing.bedrooms} ${i18n.t("bed", "বেড")} · ${listing.bathrooms} ${i18n.t("bath", "বাথ")} · ${i18n.tenantLabel(listing.tenantType)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RentBrowseScreen(
    onOpenListing: (String) -> Unit,
    onOpenMine: () -> Unit,
    onPostNew: () -> Unit,
) {
    val i18n = LocalI18n.current
    var search by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("") }
    var selectedTenant by remember { mutableStateOf("") }
    var maxRent by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(1) }

    var paged by remember { mutableStateOf<Paged<RentListing>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedType, selectedTenant, maxRent, page) {
        loading = true
        error = null
        try {
            val query = ApiClient.qs(
                "type" to selectedType,
                "tenant_type" to if (selectedTenant == "office") "" else selectedTenant,
                "max_rent" to maxRent,
                "page" to page
            )
            paged = parsePaged(ApiClient.getObj("/rentals$query"), ::parseRentListing)
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    val banners = listOf(
        Triple(
            i18n.t("0% Platform Fee · Direct Monthly Rent", "০% প্ল্যাটফর্ম ফি · সরাসরি মাসিক ভাড়া"),
            i18n.t("Order flats, offices & shops by the month with zero commission", "কোনো ফি ছাড়াই মাসিক ভিত্তিতে ফ্ল্যাট, অফিস ও দোকান ভাড়া নিন"),
            "🏢"
        ),
        Triple(
            i18n.t("Ready Offices & Co-Working Cabins", "রেডি অফিস ও কমার্শিয়াল স্পেস"),
            i18n.t("Book flexible 1–12 month office spaces with Wi-Fi & backup", "১ থেকে ১২ মাসের জন্য রেডি অফিস ভাড়া নিন"),
            "💼"
        ),
        Triple(
            i18n.t("Rent Out Your Flat or Office Free", "আপনার বাসা বা অফিস ভাড়া দিন বিনামূল্যে"),
            i18n.t("List in 1 minute & keep 100% of your monthly rent", "এক মিনিটে বিজ্ঞাপন দিন — ১০০% ভাড়া আপনার"),
            "🔑"
        )
    )
    val pagerState = rememberPagerState(pageCount = { banners.size })

    val filteredLocal = remember(search, selectedType, selectedTenant, maxRent, RentStore.customListings.size) {
        val q = search.trim().lowercase()
        val maxVal = maxRent.toIntOrNull()
        RentStore.allLocalListings().filter { l ->
            val typeOk = selectedType.isEmpty() || l.propertyType == selectedType
            val tenantOk = selectedTenant.isEmpty() || l.tenantType == selectedTenant || l.tenantType == "any"
            val rentOk = maxVal == null || l.rentAmount <= maxVal
            val qOk = q.isEmpty() ||
                l.titleEn.lowercase().contains(q) ||
                l.titleBn.contains(q) ||
                l.areaName.lowercase().contains(q) ||
                l.propertyType.lowercase().contains(q)
            typeOk && tenantOk && rentOk && qOk
        }
    }

    val filteredBackend = remember(paged, search) {
        val q = search.trim().lowercase()
        (paged?.data ?: emptyList()).filter { l ->
            q.isEmpty() || l.title.lowercase().contains(q) || l.areaName.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Stitch rent hero: forest block, lime 0% badge, lime "+ Rent Out" and outlined "My Listings"
        Column(modifier = Modifier.padding(horizontal = 16.dp).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ForestBlock {
                LimeBadge(i18n.t("0% PLATFORM FEE", "০% প্ল্যাটফর্ম ফি"))
                Text(
                    i18n.t("Direct Monthly Rent", "সরাসরি মাসিক ভাড়া"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    i18n.t("Order flats, offices & shops by the month with zero commission", "শূন্য কমিশনে মাসিক ফ্ল্যাট, অফিস ও দোকান ভাড়া নিন"),
                    style = MaterialTheme.typography.bodySmall,
                    color = StitchMint
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LimeButton(text = "+ ${i18n.t("Rent Out", "ভাড়া দিন")}", onClick = onPostNew)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable(onClick = onOpenMine)
                            .padding(horizontal = 18.dp, vertical = 11.dp)
                    ) {
                        Text(i18n.t("My Listings", "আমার বিজ্ঞাপন"), style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(i18n.t("Search flat, office, shop, College Para…", "খুঁজুন: ফ্ল্যাট, অফিস, দোকান, এলাকা…")) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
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
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Property type pill chips (Stitch chip-filter)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = i18n.t("Browse by Property Type", "ধরন অনুযায়ী খুঁজুন"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StitchFilterChip(i18n.t("All", "সব"), selectedType.isEmpty()) { selectedType = ""; page = 1 }
                RentCatalog.propertyTypeChips.forEach { chip ->
                    StitchFilterChip(chip.label(i18n), selectedType == chip.id) { selectedType = if (selectedType == chip.id) "" else chip.id; page = 1 }
                }
            }
        }

        // Tenant / Usage Filters + Max Rent
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StitchFilterChip(i18n.tenantLabel("family"), selectedTenant == "family") { selectedTenant = if (selectedTenant == "family") "" else "family"; page = 1 }
                StitchFilterChip(i18n.tenantLabel("bachelor"), selectedTenant == "bachelor") { selectedTenant = if (selectedTenant == "bachelor") "" else "bachelor"; page = 1 }
                StitchFilterChip(i18n.t("Office", "অফিস"), selectedTenant == "office") { selectedTenant = if (selectedTenant == "office") "" else "office"; page = 1 }
            }
            OutlinedTextField(
                value = maxRent,
                onValueChange = { maxRent = it.filter(Char::isDigit); page = 1 },
                placeholder = { Text(i18n.t("Max ৳", "সর্বোচ্চ ৳")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = CircleShape,
                modifier = Modifier.width(110.dp)
            )
        }

        // Featured & Owner-Posted Monthly-Bookable Properties
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(text = i18n.t("Monthly Homes & Offices", "মাসিক বাসা ও অফিস ভাড়া"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                Text(text = "${filteredLocal.size + filteredBackend.size} ${i18n.t("available", "টি")}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (filteredLocal.isEmpty() && filteredBackend.isEmpty() && !loading) {
                EmptyStateBox(
                    icon = Icons.Rounded.HomeWork,
                    title = i18n.t("No matching properties", "কোনো বাসা বা অফিস মেলেনি"),
                    actionLabel = i18n.t("Clear filters", "ফিল্টার মুছুন"),
                    onAction = { search = ""; selectedType = ""; selectedTenant = ""; maxRent = "" }
                )
            } else {
                filteredLocal.forEach { l ->
                    PlatformRentCard(listing = l, onClick = { onOpenListing(l.id) })
                }

                if (filteredBackend.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(text = i18n.t("Verified Community Listings", "অ্যাডমিন অনুমোদিত বিজ্ঞাপন"), style = MaterialTheme.typography.titleMedium)
                    filteredBackend.forEach { l ->
                        RentListingCard(listing = l, onClick = { onOpenListing(l.id) })
                    }
                    paged?.let { p ->
                        PagerBar(page = p.page, perPage = p.perPage, total = p.total, onPage = { page = it })
                    }
                } else if (loading && filteredLocal.isEmpty()) {
                    ShimmerListPlaceholder(3)
                }
            }
            if (error != null && filteredLocal.isEmpty()) {
                ErrorBanner(error)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RentDetailScreen(
    listingId: String,
    me: UserMe,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onDeleted: () -> Unit,
    onBookedMonthly: (String) -> Unit = {},
) {
    val i18n = LocalI18n.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val localListing = remember(listingId) { RentStore.listingById(listingId) }
    var backendListing by remember { mutableStateOf<RentListing?>(null) }
    var enquiries by remember { mutableStateOf<List<RentEnquiry>>(emptyList()) }
    var message by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(listingId) {
        if (localListing != null) return@LaunchedEffect
        try {
            val loaded = parseRentListing(ApiClient.getObj("/rentals/$listingId"))
            backendListing = loaded
            if (loaded.ownerId == me.id) {
                runCatching {
                    val arr = ApiClient.getArr("/me/rentals/$listingId/enquiries")
                    enquiries = List(arr.length()) { idx ->
                        val o = arr.getJSONObject(idx)
                        RentEnquiry(
                            id = o.optString("id"),
                            customerName = o.optString("customer_name"),
                            customerPhone = o.optString("customer_phone"),
                            message = o.str("message"),
                            createdAt = o.optString("created_at")
                        )
                    }
                }
            }
        } catch (e: Exception) {
            error = e.message
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(i18n.t("Delete listing?", "বিজ্ঞাপনটি মুছবেন?")) },
            text = { Text(i18n.t("This removes your listing from Janata Service Point.", "বিজ্ঞাপনটি তালিকা থেকে মুছে যাবে।")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        scope.launch {
                            runCatching {
                                ApiClient.delete("/me/rentals/$listingId")
                                onDeleted()
                            }
                        }
                    }
                ) {
                    Text(i18n.t("Delete", "মুছুন"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(i18n.t("Cancel", "বাতিল")) }
            }
        )
    }

    // Unified view data whether local or backend
    val titleText = localListing?.title(i18n) ?: backendListing?.title ?: i18n.t("Property Details", "বাসার বিবরণ")
    val propType = localListing?.propertyType ?: backendListing?.propertyType ?: "flat"
    val tenantType = localListing?.tenantType ?: backendListing?.tenantType ?: "any"
    val rentAmt = localListing?.rentAmount ?: backendListing?.rentAmount?.toDoubleOrNull()?.toInt() ?: 0
    val advAmt = localListing?.advanceAmount ?: backendListing?.advanceAmount?.toDoubleOrNull()?.toInt() ?: 0
    val minMonths = localListing?.minMonths ?: 1
    val areaName = localListing?.areaName ?: backendListing?.areaName ?: ""
    val address = localListing?.address ?: backendListing?.address ?: ""
    val lat = localListing?.location?.lat ?: backendListing?.lat ?: DEFAULT_DHAKA.lat
    val lng = localListing?.location?.lng ?: backendListing?.lng ?: DEFAULT_DHAKA.lng
    val ownerName = localListing?.ownerName ?: backendListing?.ownerName ?: i18n.t("Owner", "মালিক")
    val ownerPhone = localListing?.ownerPhone ?: backendListing?.contactPhone ?: ""
    val isOwner = (localListing?.ownerId == me.id) || (backendListing?.ownerId == me.id)
    val isAdmin = me.role == "admin"
    val loadedReady = localListing != null || backendListing != null

    var months by remember(listingId, minMonths) { mutableIntStateOf(minMonths.coerceAtLeast(1)) }
    var startMonth by remember { mutableStateOf(LocalDate.now().toString()) }
    var selectedExtras by remember { mutableStateOf<Set<String>>(emptySet()) }
    var orderNote by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenBackHeader(title = titleText, subtitle = areaName.ifBlank { null }, onBack = onBack)
        ErrorBanner(error)

        if (!loadedReady && error == null) {
            ShimmerListPlaceholder(3)
        } else if (loadedReady) {
            if (localListing != null) {
                if (localListing.photoUrls.isNotEmpty()) {
                    PhotoGalleryStrip(urls = localListing.photoUrls, large = true)
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Brush.linearGradient(listOf(localListing.accentColor, localListing.accentColor.copy(alpha = 0.72f))))
                            .padding(18.dp)
                    ) {
                        Text(text = localListing.emoji, fontSize = 60.sp, modifier = Modifier.align(Alignment.CenterEnd))
                        Column(modifier = Modifier.align(Alignment.CenterStart).padding(end = 74.dp)) {
                            Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.22f)) {
                                Text(
                                    text = i18n.t("0% Platform Fee", "০% প্ল্যাটফর্ম ফি"),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(text = localListing.title(i18n), style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text(text = "${localListing.floorLabel} · $areaName", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                        }
                    }
                }
            } else if (backendListing != null) {
                PhotoGalleryStrip(urls = backendListing!!.photos, large = true)
            }

            JanataCard(padding = 18.dp) {
                backendListing?.let { bl ->
                    if (bl.status != "approved") {
                        StatusPill(status = bl.status)
                        if (!bl.rejectionReason.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            ErrorBanner(bl.rejectionReason)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = formatMoney(rentAmt),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = " / ${i18n.t("month", "মাস")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    Surface(shape = CircleShape, color = SuccessSoft) {
                        Text(
                            text = i18n.t("৳0 Platform Fee", "৳০ প্ল্যাটফর্ম ফি"),
                            color = SuccessGreen,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(text = titleText, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(10.dp))

                val beds = localListing?.bedrooms ?: backendListing?.bedrooms ?: 1
                val baths = localListing?.bathrooms ?: backendListing?.bathrooms ?: 1
                val sqft = localListing?.sizeSqft ?: backendListing?.sizeSqft
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FactChip("🏢 ${i18n.rentTypeLabel(propType)}")
                    if (propType !in listOf("office", "shop")) {
                        FactChip("🛏️ $beds ${i18n.t("bed", "বেড")}")
                        FactChip("🚿 $baths ${i18n.t("bath", "বাথ")}")
                    }
                    sqft?.let { FactChip("📐 $it sq ft") }
                    localListing?.floorLabel?.let { FactChip("🪜 $it") }
                    FactChip("👪 ${i18n.tenantLabel(tenantType)}")
                    FactChip("🗓️ ${i18n.t("Min $minMonths mo", "ন্যূনতম $minMonths মাস")}")
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "${i18n.t("Advance", "অগ্রিম")}: ${formatMoney(advAmt)} · ${i18n.t("Available", "পাওয়া যাবে")}: ${localListing?.availableFrom ?: backendListing?.availableFrom ?: "Now"}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(4.dp))
                Text(text = "📍 $address, $areaName", style = MaterialTheme.typography.bodyMedium)

                val desc = localListing?.description(i18n) ?: backendListing?.description
                if (!desc.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(text = desc, style = MaterialTheme.typography.bodyLarge)
                }

                if (localListing != null && localListing.amenities.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        localListing.amenities.forEach { am ->
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                                Text(
                                    text = "✓ $am",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                OsmMapCard(
                    pins = listOf(MapPin(lat, lng, color = Royal600)),
                    directionsTarget = LatLng(lat, lng),
                    height = 190.dp
                )
            }

            // Monthly Rental Order Builder (0% Platform Fee!)
            if (!isOwner && !isAdmin) {
                JanataCard(
                    padding = 18.dp,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = i18n.t("Order on Monthly Basis", "মাসিক ভিত্তিতে ভাড়া অর্ডার করুন"),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = SuccessGreen)
                    }
                    Text(
                        text = i18n.t(
                            "Book your monthly stay or office lease directly with the owner · 0% platform fee.",
                            "কোনো প্ল্যাটফর্ম ফি ছাড়াই সরাসরি মালিকের কাছ থেকে মাসিক ভাড়া বুক করুন।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(12.dp))
                    Text(text = i18n.t("Move-in / Start Date", "শুরুর তারিখ / মাস"), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val todayStr = LocalDate.now().toString()
                        val nextMonthStr = LocalDate.now().plusMonths(1).withDayOfMonth(1).toString()
                        FilterChip(
                            selected = startMonth == todayStr,
                            onClick = { startMonth = todayStr },
                            label = { Text(i18n.t("Immediate", "এখনই")) }
                        )
                        FilterChip(
                            selected = startMonth == nextMonthStr,
                            onClick = { startMonth = nextMonthStr },
                            label = { Text(i18n.t("Next Month", "আগামী মাস")) }
                        )
                    }
                    OutlinedTextField(
                        value = startMonth,
                        onValueChange = { startMonth = it },
                        label = { Text(i18n.t("Start Date (YYYY-MM-DD)", "শুরুর তারিখ")) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = i18n.t("Duration (Months)", "মেয়াদ (মাস)"), style = MaterialTheme.typography.titleSmall)
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                                IconButton(
                                    onClick = { if (months > minMonths) months-- },
                                    enabled = months > minMonths,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Less", modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = "$months ${i18n.t("mo", "মাস")}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                                IconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        months++
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "More", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 3, 6, 12).filter { it >= minMonths }.forEach { preset ->
                            FilterChip(
                                selected = months == preset,
                                onClick = { months = preset },
                                label = { Text("$preset ${i18n.t("mo", "মাস")}") }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(text = i18n.t("Optional Preferences for Owner", "অতিরিক্ত প্রয়োজন (ঐচ্ছিক)"), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RentCatalog.monthlyExtrasOptions.forEach { ex ->
                            val on = ex in selectedExtras
                            FilterChip(
                                selected = on,
                                onClick = { selectedExtras = if (on) selectedExtras - ex else selectedExtras + ex },
                                label = { Text(ex) }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = orderNote,
                        onValueChange = { orderNote = it },
                        placeholder = { Text(i18n.t("Message to owner (e.g. family size / company name)", "মালিককে বার্তা (যেমন: অফিস বা পরিবারের বিবরণ)")) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))

                    RentBillLine("${i18n.t("Monthly Rent", "মাসিক ভাড়া")} (${formatMoney(rentAmt)} × $months)", formatMoney(rentAmt * months))
                    RentBillLine(i18n.t("Refundable Advance", "অগ্রিম জামানত"), formatMoney(advAmt))
                    RentBillLine(i18n.t("Platform Fee (0%)", "প্ল্যাটফর্ম ফি (০%)"), "${formatMoney(0)} (${i18n.t("FREE", "ফ্রি")})", freeHighlight = true)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(text = i18n.t("Move-In Due (1st Month + Adv.)", "প্রথম মাসের মোট"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(text = i18n.t("Paid directly to owner · ৳0 fee", "সরাসরি মালিককে দেবেন"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = formatMoney(rentAmt + advAmt),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            val created = RentStore.bookMonthlyRent(
                                listingId = listingId,
                                listingTitle = titleText,
                                propertyType = propType,
                                ownerName = ownerName,
                                ownerPhone = ownerPhone,
                                areaName = areaName,
                                address = address,
                                location = LatLng(lat, lng),
                                startMonth = startMonth,
                                months = months,
                                monthlyRent = rentAmt,
                                advanceAmount = advAmt,
                                selectedExtras = selectedExtras.toList(),
                                note = orderNote
                            )
                            onBookedMonthly(created.id)
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${i18n.t("Book Monthly Rent", "মাসিক ভাড়া অর্ডার করুন")} · ${i18n.t("৳0 Fee", "৳০ ফি")}",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            // Direct Owner Contact / Enquiry Card (backend or local phone)
            if (!isOwner && !isAdmin) {
                if (ownerPhone.isNotBlank()) {
                    JanataCard(padding = 16.dp) {
                        Text(text = i18n.t("Direct Owner Contact", "মালিকের সাথে সরাসরি কথা বলুন"), style = MaterialTheme.typography.titleMedium)
                        Text(text = ownerName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$ownerPhone"))) } },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(vertical = 13.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("${i18n.t("Call Owner", "মালিককে কল করুন")} · $ownerPhone")
                        }
                    }
                } else if (backendListing != null && backendListing!!.status == "approved") {
                    JanataCard(padding = 16.dp) {
                        Text(text = i18n.t("Need Owner's Phone?", "মালিকের নম্বর দেখতে চান?"), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = message,
                            onValueChange = { message = it },
                            placeholder = { Text(i18n.t("Optional message to owner", "মালিককে বার্তা (ঐচ্ছিক)")) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    busy = true
                                    error = null
                                    try {
                                        val r = ApiClient.postObj("/rentals/${backendListing!!.id}/enquiries", JSONObject().put("message", message.trim()))
                                        backendListing = backendListing!!.copy(contactPhone = r.optString("contact_phone"), hasEnquired = true)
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
                            Text(i18n.t("Show Owner's Number", "মালিকের নম্বর দেখুন"))
                        }
                    }
                }
            }

            // Owner Controls for backend listings
            if (isOwner && backendListing != null) {
                val l = backendListing!!
                JanataCard(padding = 16.dp) {
                    Text(text = i18n.t("Manage Your Listing", "আপনার বিজ্ঞাপন পরিচালনা"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (l.status != "rented") {
                            OutlinedButton(onClick = { onEdit(l.id) }, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(i18n.t("Edit", "সম্পাদনা"))
                            }
                        }
                        if (l.status == "approved") {
                            FilledTonalButton(
                                onClick = {
                                    scope.launch {
                                        runCatching { backendListing = parseRentListing(ApiClient.postObj("/me/rentals/${l.id}/mark-rented")) }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(i18n.t("Mark Rented", "ভাড়া হয়েছে"))
                            }
                        }
                        OutlinedButton(
                            onClick = { confirmDelete = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RentBookingTrackScreen(
    bookingId: String,
    onBack: () -> Unit,
) {
    val i18n = LocalI18n.current
    val context = LocalContext.current
    val b = RentStore.bookingById(bookingId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenBackHeader(
            title = b?.code ?: i18n.t("Monthly Lease", "মাসিক ভাড়া"),
            subtitle = b?.listingTitle,
            onBack = onBack
        )

        if (b == null) {
            EmptyStateBox(icon = Icons.AutoMirrored.Rounded.ReceiptLong, title = i18n.t("Rental booking not found", "ভাড়ার অর্ডার পাওয়া যায়নি"))
            return
        }

        val stages = listOf(
            "requested" to i18n.t("Requested", "আবেদন"),
            "owner_approved" to i18n.t("Approved", "অনুমোদিত"),
            "agreement_ready" to i18n.t("Agreement", "চুক্তি"),
            "active_lease" to i18n.t("Active", "চলমান")
        )
        val stageIdx = stages.indexOfFirst { it.first == b.status }.coerceAtLeast(0)

        JanataCard(padding = 18.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(text = b.listingTitle, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                StatusPill(status = b.status)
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
            Spacer(Modifier.height(12.dp))
            Text(text = "📍 ${b.address}, ${b.areaName}", style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "🗓️ ${i18n.t("Starts", "শুরু")}: ${b.startMonth} · ${b.months} ${i18n.t("months", "মাস")}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (b.selectedExtras.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(text = "✨ ${b.selectedExtras.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }

        SuccessBanner(i18n.t("0% Platform Fee Guarantee — You pay ৳0 extra to Janata Service Point.", "০% প্ল্যাটফর্ম ফি নিশ্চয়তা — কোনো অতিরিক্ত ফি নেই।"))

        JanataCard(padding = 16.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = i18n.t("Property Owner", "সম্পত্তির মালিক"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(text = b.ownerName, style = MaterialTheme.typography.titleMedium)
                }
                if (b.ownerPhone.isNotBlank()) {
                    Button(
                        onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${b.ownerPhone}"))) } },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(i18n.t("Call", "কল"))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            OsmMapCard(
                pins = listOf(MapPin(b.location.lat, b.location.lng, color = Royal600)),
                directionsTarget = b.location,
                height = 175.dp
            )
        }

        if (b.status != "active_lease") {
            OutlinedButton(
                onClick = { RentStore.advanceBookingStatus(b.id) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(i18n.t("Simulate Next Lease Step", "পরবর্তী ভাড়ার ধাপ দেখুন"))
            }
        }

        JanataCard(padding = 16.dp) {
            Text(text = i18n.t("Monthly Rent Schedule (0% Fee)", "মাসিক ভাড়ার তালিকা (০% ফি)"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            RentBillLine(i18n.t("Move-in (Month 1 + Advance)", "১ম মাস + অগ্রিম"), formatMoney(b.firstPaymentTotal))
            RentBillLine(i18n.t("Platform Fee", "প্ল্যাটফর্ম ফি"), "${formatMoney(0)} (0%)", freeHighlight = true)
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            for (m in 1..b.months.coerceAtMost(12)) {
                RentBillLine("${i18n.t("Month", "মাস")} $m", formatMoney(b.monthlyRent))
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = i18n.t("Total ${b.months}-Month Rent", "মোট ${b.months} মাসের ভাড়া"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(text = formatMoney(b.monthlyRent * b.months), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun RentBookingsList(
    onOpenBooking: (String) -> Unit,
    onBrowseRent: () -> Unit,
) {
    val i18n = LocalI18n.current
    if (RentStore.bookings.isEmpty()) {
        EmptyStateBox(
            icon = Icons.Rounded.HomeWork,
            title = i18n.t("No monthly rentals booked yet", "এখনো কোনো মাসিক ভাড়া বুক করা হয়নি"),
            subtitle = i18n.t("Rent flats, offices, or shops by the month with 0% platform fee.", "০% প্ল্যাটফর্ম ফিতে মাসিক বাসা বা অফিস ভাড়া নিন।"),
            actionLabel = i18n.t("Browse Homes & Offices", "বাসা ও অফিস দেখুন"),
            onAction = onBrowseRent
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RentStore.bookings.forEach { b ->
            com.janata.servicepoint.ui.components.StitchOrderCard(
                code = b.code,
                status = b.status,
                title = b.listingTitle,
                sub = "${i18n.t("Starts", "শুরু")} ${b.startMonth} · ${b.months} ${i18n.t("mo", "মাস")} · ${formatMoney(b.monthlyRent)}/${i18n.t("mo", "মাস")} · ${i18n.t("৳0 Fee", "৳০ ফি")}",
                amount = null,
                onClick = { onOpenBooking(b.id) },
                steps = listOf(i18n.t("Requested", "অনুরোধ"), i18n.t("Owner Approved", "মালিক অনুমোদিত"), i18n.t("Agreement", "চুক্তি"), i18n.t("Active", "চলমান")),
                currentStep = listOf("requested", "owner_approved", "agreement_ready", "active_lease").indexOf(b.status).coerceAtLeast(0),
                action = i18n.t("Open", "দেখুন"),
                actionPrimary = false
            )
        }
    }
}

@Composable
private fun RentBillLine(label: String, amount: String, freeHighlight: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = amount,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (freeHighlight) FontWeight.Bold else FontWeight.SemiBold,
            color = if (freeHighlight) SuccessGreen else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun FactChip(text: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

@Composable
fun MyListingsScreen(
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit,
    onPostNew: () -> Unit,
) {
    val i18n = LocalI18n.current
    var page by remember { mutableIntStateOf(1) }
    var paged by remember { mutableStateOf<Paged<RentListing>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(page) {
        loading = true
        try {
            paged = parsePaged(ApiClient.getObj("/me/rentals${ApiClient.qs("page" to page)}"), ::parseRentListing)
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
        ScreenBackHeader(
            title = i18n.t("My Rent-Out Listings", "আমার ভাড়ার বিজ্ঞাপন"),
            onBack = onBack,
            trailing = {
                Button(onClick = onPostNew, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(i18n.t("Post Free", "বিনামূল্যে দিন"))
                }
            }
        )

        SuccessBanner(i18n.t("0% Platform Fee — Keep 100% of every monthly rent payment.", "০% প্ল্যাটফর্ম ফি — পুরো ভাড়া সরাসরি আপনি পাবেন।"))

        if (RentStore.customListings.isNotEmpty()) {
            RentStore.customListings.forEach { l ->
                PlatformRentCard(listing = l, onClick = { onOpenListing(l.id) })
            }
        }

        if (error != null && RentStore.customListings.isEmpty()) ErrorBanner(error)

        when {
            loading && paged == null && RentStore.customListings.isEmpty() -> ShimmerListPlaceholder(3)
            paged != null && paged!!.data.isEmpty() && RentStore.customListings.isEmpty() -> EmptyStateBox(
                icon = Icons.Rounded.Apartment,
                title = i18n.t("No listings yet", "আপনার কোনো বিজ্ঞাপন নেই"),
                subtitle = i18n.t("Rent out your flat, office, or shop free with 0% platform fee.", "০% ফিতে আপনার বাসা, অফিস বা দোকান ভাড়া দিন।"),
                actionLabel = i18n.t("Post Listing Free", "বিজ্ঞাপন দিন"),
                onAction = onPostNew
            )
            paged != null && paged!!.data.isNotEmpty() -> {
                paged!!.data.forEach { l ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        RentListingCard(listing = l, onClick = { onOpenListing(l.id) })
                        Text(
                            text = "👁 ${l.viewCount} · 🙋 ${l.enquiryCount} ${i18n.t("interested", "আগ্রহী")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
                PagerBar(page = paged!!.page, perPage = paged!!.perPage, total = paged!!.total, onPage = { page = it })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RentFormScreen(
    editListingId: String? = null,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()

    var areas by remember { mutableStateOf<List<AreaItem>>(emptyList()) }
    var photos by remember { mutableStateOf<List<String>>(emptyList()) }
    var title by remember { mutableStateOf("") }
    var propertyType by remember { mutableStateOf("office") }
    var tenantType by remember { mutableStateOf("office") }
    var bedrooms by remember { mutableStateOf("2") }
    var bathrooms by remember { mutableStateOf("1") }
    var sizeSqft by remember { mutableStateOf("650") }
    var floorLabel by remember { mutableStateOf("2nd Floor") }
    var description by remember { mutableStateOf("") }
    var rentAmount by remember { mutableStateOf("") }
    var advanceAmount by remember { mutableStateOf("") }
    var minMonths by remember { mutableIntStateOf(1) }
    var availableFrom by remember { mutableStateOf(LocalDate.now().toString()) }
    var areaId by remember { mutableStateOf("") }
    var areaExpanded by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf(DeliveryStore.selectedLocation) }
    var contactPhone by remember { mutableStateOf("") }
    var allowMonthly by remember { mutableStateOf(true) }
    var amenities by remember { mutableStateOf(setOf("Wi-Fi", "Generator")) }

    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(editListingId) {
        runCatching {
            val arr = ApiClient.getArr("/areas")
            areas = List(arr.length()) { parseArea(arr.getJSONObject(it)) }
            if (areaId.isBlank() && areas.isNotEmpty()) areaId = areas.first().id
        }
        if (editListingId != null) {
            runCatching {
                val ex = parseRentListing(ApiClient.getObj("/rentals/$editListingId"))
                photos = ex.photos
                title = ex.title
                propertyType = ex.propertyType
                tenantType = ex.tenantType
                bedrooms = ex.bedrooms.toString()
                bathrooms = ex.bathrooms.toString()
                sizeSqft = ex.sizeSqft?.toString() ?: ""
                description = ex.description ?: ""
                rentAmount = ex.rentAmount.substringBefore(".00")
                advanceAmount = ex.advanceAmount.substringBefore(".00")
                availableFrom = ex.availableFrom
                areaId = ex.areaId
                address = ex.address
                pin = LatLng(ex.lat, ex.lng)
                contactPhone = ex.contactPhone ?: ""
            }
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
            title = if (editListingId != null) i18n.t("Edit Listing", "বিজ্ঞাপন সম্পাদনা") else i18n.t("Rent Out Your Space", "ভাড়ার বিজ্ঞাপন দিন"),
            onBack = onBack
        )

        SuccessBanner(
            i18n.t(
                "0% Platform Fee — Rent out your flat, office, or shop via our platform and keep 100% of your rent.",
                "০% প্ল্যাটফর্ম ফি — কোনো কমিশন ছাড়াই আপনার ফ্ল্যাট, অফিস বা দোকান ভাড়া দিন।"
            )
        )

        JanataCard(padding = 16.dp) {
            StepBadgeTitle(step = 1, title = i18n.t("Photos", "ছবি"))
            Spacer(Modifier.height(10.dp))
            MultiPhotoPicker(urls = photos, onChange = { photos = it }, max = 10)
        }

        JanataCard(padding = 16.dp) {
            StepBadgeTitle(step = 2, title = i18n.t("Property & Space Type", "বাসা বা অফিসের ধরন"))
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(i18n.t("Title", "শিরোনাম")) },
                placeholder = { Text(i18n.t("e.g. Ready 650 sq ft Office or 2-Bed Flat", "যেমন: ৬৫০ বর্গফুটের রেডি অফিস বা ২ বেডের ফ্ল্যাট")) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PROPERTY_TYPES.forEach { pt ->
                    FilterChip(
                        selected = propertyType == pt,
                        onClick = {
                            propertyType = pt
                            if (pt == "office" || pt == "shop") tenantType = "office"
                        },
                        label = { Text(i18n.rentTypeLabel(pt)) }
                    )
                }
            }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TENANT_TYPES.forEach { tt ->
                    FilterChip(
                        selected = tenantType == tt,
                        onClick = { tenantType = tt },
                        label = { Text(i18n.tenantLabel(tt)) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = bedrooms,
                    onValueChange = { bedrooms = it.filter(Char::isDigit) },
                    label = { Text(if (propertyType == "office") i18n.t("Rooms", "রুম") else i18n.t("Beds", "বেড")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = bathrooms,
                    onValueChange = { bathrooms = it.filter(Char::isDigit) },
                    label = { Text(i18n.t("Baths", "বাথ")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = sizeSqft,
                    onValueChange = { sizeSqft = it.filter(Char::isDigit) },
                    label = { Text("Sq ft") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = floorLabel,
                onValueChange = { floorLabel = it },
                label = { Text(i18n.t("Floor (e.g. 2nd Floor / Ground)", "তলা")) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Text(text = i18n.t("Amenities", "সুবিধাসমূহ"), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RentCatalog.allAmenities.forEach { am ->
                    val on = am in amenities
                    FilterChip(
                        selected = on,
                        onClick = { amenities = if (on) amenities - am else amenities + am },
                        label = { Text(am) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(i18n.t("Description", "বিবরণ")) },
                minLines = 3,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        JanataCard(padding = 16.dp) {
            StepBadgeTitle(step = 3, title = i18n.t("Monthly Rent & Terms (0% Fee)", "মাসিক ভাড়া ও শর্ত (০% ফি)"))
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = rentAmount,
                    onValueChange = { rentAmount = it.filter(Char::isDigit) },
                    label = { Text(i18n.t("Monthly Rent ৳", "মাসিক ভাড়া ৳")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = advanceAmount,
                    onValueChange = { advanceAmount = it.filter(Char::isDigit) },
                    label = { Text(i18n.t("Advance ৳", "অগ্রিম ৳")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(text = i18n.t("Minimum Rental Duration", "ন্যূনতম ভাড়ার মেয়াদ"), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 3, 6, 12).forEach { m ->
                    FilterChip(
                        selected = minMonths == m,
                        onClick = { minMonths = m },
                        label = { Text("$m ${i18n.t("mo", "মাস")}") }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = i18n.t("Allow Direct Monthly Orders", "সরাসরি মাসিক অর্ডার চালু রাখুন"), style = MaterialTheme.typography.titleSmall)
                    Text(text = i18n.t("Tenants can order month-by-month with ৳0 fee", "ভাড়াটিয়ারা মাসিক ভিত্তিতে অর্ডার করতে পারবেন"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = allowMonthly, onCheckedChange = { allowMonthly = it })
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = availableFrom,
                onValueChange = { availableFrom = it },
                label = { Text(i18n.t("Available from (YYYY-MM-DD)", "যেদিন থেকে (YYYY-MM-DD)")) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        JanataCard(padding = 16.dp) {
            StepBadgeTitle(step = 4, title = i18n.t("Location & Contact", "অবস্থান ও যোগাযোগ"))
            Spacer(Modifier.height(10.dp))
            if (areas.isNotEmpty()) {
                ExposedDropdownMenuBox(expanded = areaExpanded, onExpandedChange = { areaExpanded = !areaExpanded }) {
                    OutlinedTextField(
                        value = areas.firstOrNull { it.id == areaId }?.name ?: i18n.t("Choose area", "এলাকা নির্বাচন"),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(i18n.t("Area", "এলাকা")) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = areaExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = areaExpanded, onDismissRequest = { areaExpanded = false }) {
                        areas.forEach { a ->
                            DropdownMenuItem(text = { Text(a.name) }, onClick = { areaId = a.id; areaExpanded = false })
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(i18n.t("Address", "ঠিকানা")) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OsmMapCard(
                pins = listOf(MapPin(pin.lat, pin.lng, color = Royal600)),
                center = pin,
                onPick = { pin = it },
                showMyLocationButton = true,
                height = 190.dp
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = contactPhone,
                onValueChange = { contactPhone = it },
                label = { Text(i18n.t("Owner phone number", "মালিকের ফোন নম্বর")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        ErrorBanner(error)

        Button(
            onClick = {
                if (title.isBlank() || rentAmount.isBlank() || address.isBlank()) {
                    error = i18n.t("Please complete title, monthly rent, and address.", "শিরোনাম, মাসিক ভাড়া ও ঠিকানা পূরণ করুন।")
                    return@Button
                }
                scope.launch {
                    busy = true
                    error = null
                    val areaName = areas.firstOrNull { it.id == areaId }?.name ?: "Town Center"
                    // Best-effort sync to backend for standard types (family/bachelor/any)
                    val backendTenant = if (tenantType == "office") "any" else tenantType
                    if (areaId.isNotBlank()) {
                        runCatching {
                            val body = JSONObject()
                                .put("title", title.trim())
                                .put("property_type", propertyType)
                                .put("tenant_type", backendTenant)
                                .put("bedrooms", bedrooms.toIntOrNull() ?: 0)
                                .put("bathrooms", bathrooms.toIntOrNull() ?: 0)
                                .put("size_sqft", sizeSqft.toIntOrNull() ?: JSONObject.NULL)
                                .put("rent_amount", rentAmount.trim())
                                .put("advance_amount", advanceAmount.trim().ifBlank { "0" })
                                .put("available_from", availableFrom.trim())
                                .put("area_id", areaId)
                                .put("address", address.trim())
                                .put("location", JSONObject().put("lat", pin.lat).put("lng", pin.lng))
                                .put("description", description.trim())
                                .put("contact_phone", contactPhone.trim().ifBlank { JSONObject.NULL })
                                .put("photo_urls", JSONArray(photos))
                            if (editListingId != null) ApiClient.patchObj("/me/rentals/$editListingId", body)
                            else ApiClient.postObj("/rentals", body)
                        }
                    }

                    val localCreated = RentStore.addOwnerListing(
                        ownerId = "me_local",
                        ownerName = i18n.t("You (Owner)", "আপনি (মালিক)"),
                        ownerPhone = contactPhone.trim().ifBlank { "01700000000" },
                        title = title.trim(),
                        propertyType = propertyType,
                        tenantType = tenantType,
                        bedrooms = bedrooms.toIntOrNull() ?: 1,
                        bathrooms = bathrooms.toIntOrNull() ?: 1,
                        sizeSqft = sizeSqft.toIntOrNull(),
                        floorLabel = floorLabel,
                        rentAmount = rentAmount.toIntOrNull() ?: 0,
                        advanceAmount = advanceAmount.toIntOrNull() ?: 0,
                        minMonths = minMonths,
                        availableFrom = availableFrom,
                        areaName = areaName,
                        address = address.trim(),
                        location = pin,
                        description = description.trim(),
                        amenities = amenities.toList(),
                        allowMonthlyBooking = allowMonthly,
                        photoUrls = photos
                    )
                    busy = false
                    onSaved(localCreated.id)
                }
            },
            enabled = !busy,
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (editListingId != null) i18n.t("Save & Resubmit", "সংরক্ষণ করুন")
                else i18n.t("Publish Free (0% Platform Fee)", "বিনামূল্যে প্রকাশ করুন (০% ফি)"),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
