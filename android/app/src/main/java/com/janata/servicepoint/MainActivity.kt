package com.janata.servicepoint

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import com.janata.servicepoint.ui.theme.BrandHeader
import com.janata.servicepoint.ui.theme.BarlowCondensed
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.data.AppEventHub
import com.janata.servicepoint.data.AppSession
import com.janata.servicepoint.data.ChatAndMessageStore
import com.janata.servicepoint.data.DeliveryStore
import com.janata.servicepoint.data.RentStore
import com.janata.servicepoint.data.ServiceWorkStore
import com.janata.servicepoint.ui.components.FloatingMessageFab
import com.janata.servicepoint.ui.components.FloatingMessageSheet
import com.janata.servicepoint.ui.screens.admin.AdminBookingDetailScreen
import com.janata.servicepoint.ui.screens.admin.AdminBookingsScreen
import com.janata.servicepoint.ui.screens.admin.AdminCatalogScreen
import com.janata.servicepoint.ui.screens.admin.AdminComplaintsScreen
import com.janata.servicepoint.ui.screens.admin.AdminDashboardScreen
import com.janata.servicepoint.ui.screens.admin.AdminMessageOrdersScreen
import com.janata.servicepoint.ui.screens.admin.AdminPostSuggestionScreen
import com.janata.servicepoint.ui.screens.admin.AdminRentalsScreen
import com.janata.servicepoint.ui.screens.admin.AdminReportsScreen
import com.janata.servicepoint.ui.screens.admin.AdminUsersScreen
import com.janata.servicepoint.ui.screens.admin.AdminWorkerFormScreen
import com.janata.servicepoint.ui.screens.admin.AdminWorkersScreen
import com.janata.servicepoint.ui.screens.auth.LoginScreen
import com.janata.servicepoint.ui.screens.auth.ProfileSetupScreen
import com.janata.servicepoint.ui.screens.common.NotificationsScreen
import com.janata.servicepoint.ui.screens.common.ProfileScreen
import com.janata.servicepoint.ui.screens.customer.BookServiceScreen
import com.janata.servicepoint.ui.screens.customer.BookingPrefill
import com.janata.servicepoint.ui.screens.customer.CategoryServicesScreen
import com.janata.servicepoint.ui.screens.customer.CustomerBookingDetailScreen
import com.janata.servicepoint.ui.screens.customer.CustomerHomeScreen
import com.janata.servicepoint.ui.screens.customer.MyBookingsScreen
import com.janata.servicepoint.ui.screens.customer.ServiceDetailScreen
import com.janata.servicepoint.ui.screens.customer.ServiceJobTrackScreen
import com.janata.servicepoint.ui.screens.customer.ServiceWorkDetailScreen
import com.janata.servicepoint.ui.screens.delivery.CartCheckoutScreen
import com.janata.servicepoint.ui.screens.delivery.DeliveryOrderTrackScreen
import com.janata.servicepoint.ui.screens.delivery.FoodDeliveryScreen
import com.janata.servicepoint.ui.screens.delivery.VendorMenuScreen
import com.janata.servicepoint.ui.screens.rent.MyListingsScreen
import com.janata.servicepoint.ui.screens.rent.RentBookingTrackScreen
import com.janata.servicepoint.ui.screens.rent.RentBrowseScreen
import com.janata.servicepoint.ui.screens.rent.RentDetailScreen
import com.janata.servicepoint.ui.screens.rent.RentFormScreen
import com.janata.servicepoint.ui.screens.worker.WorkerEarningsScreen
import com.janata.servicepoint.ui.screens.worker.WorkerJobDetailScreen
import com.janata.servicepoint.ui.screens.worker.WorkerJobsScreen
import com.janata.servicepoint.ui.theme.CharcoalDock
import com.janata.servicepoint.ui.theme.ElectricLime
import com.janata.servicepoint.ui.theme.Emerald700
import com.janata.servicepoint.ui.theme.HeroEmeraldBrush
import com.janata.servicepoint.ui.theme.JanataTheme
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.OnCharcoalDock
import com.janata.servicepoint.ui.theme.OnElectricLime
import com.janata.servicepoint.ui.theme.formatMoney
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ApiClient.init(applicationContext)
        DeliveryStore.init(applicationContext)
        ServiceWorkStore.init(applicationContext)
        RentStore.init(applicationContext)
        ChatAndMessageStore.init(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val session = remember { AppSession(applicationContext) }
            val systemDark = isSystemInDarkTheme()
            val isDark = session.darkOverride ?: true   // minimal dark look is the default
            // Stitch header is light: use dark status-bar icons (light icons in dark mode).
            val rootView = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, rootView).isAppearanceLightStatusBars = false   // white icons on the emerald header
            }

            JanataTheme(
                darkTheme = isDark,
                lang = session.lang,
                onSetLang = { session.updateLang(it) },
                onToggleDark = { session.toggleDark(isDark) }
            ) {
                when {
                    session.loading -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }

                    session.me == null -> LoginScreen(
                        onSignedIn = { access, refresh -> session.signInWithTokens(access, refresh) }
                    )

                    session.me?.name.isNullOrBlank() -> ProfileSetupScreen(
                        onCompleted = { session.reloadMe() }
                    )

                    else -> MainAppShell(session = session)
                }
            }
        }
    }
}

/** Outlined rectangle tab; the selected one is filled with the brand colour (minimal tab style). */
@Composable
private fun MinimalTab(label: String, selected: Boolean, icon: ImageVector?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
        if (icon != null) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Text(label.uppercase(), style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
    }
}

private data class BottomNavSpec(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val badge: Int = 0,
)

@Composable
private fun MainAppShell(session: AppSession) {
    val me = session.me ?: return
    val i18n = LocalI18n.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: ""

    var pendingPrefill by remember { mutableStateOf<BookingPrefill?>(null) }

    // Auto-dismiss worker new-job toast after 12 seconds
    val toastJob = session.newJobToast
    LaunchedEffect(toastJob?.id) {
        if (toastJob != null) {
            delay(12_000)
            session.dismissJobToast()
        }
    }

    val startRoute = when (me.role) {
        "worker" -> "worker/jobs"
        "admin" -> "admin/dashboard"
        else -> "customer/home"
    }

    val bottomItems: List<BottomNavSpec> = when (me.role) {
        "worker" -> listOf(
            BottomNavSpec("worker/jobs", i18n.t("Jobs", "কাজ"), Icons.Rounded.Work),
            BottomNavSpec("worker/earnings", i18n.t("Earnings", "আয়"), Icons.Rounded.AccountBalanceWallet),
            BottomNavSpec("common/notifications", i18n.t("Alerts", "বার্তা"), Icons.Rounded.Notifications, session.unreadCount),
            BottomNavSpec("common/profile", i18n.t("Profile", "প্রোফাইল"), Icons.Rounded.Person),
        )
        "admin" -> listOf(
            BottomNavSpec("admin/dashboard", i18n.t("Home", "হোম"), Icons.Rounded.Dashboard),
            BottomNavSpec("admin/bookings", i18n.t("Bookings", "বুকিং"), Icons.AutoMirrored.Rounded.ReceiptLong),
            BottomNavSpec("admin/workers", i18n.t("Workers", "কর্মী"), Icons.Rounded.Engineering),
            BottomNavSpec("admin/reports", i18n.t("Reports", "রিপোর্ট"), Icons.Rounded.BarChart),
            BottomNavSpec("common/profile", i18n.t("Profile", "প্রোফাইল"), Icons.Rounded.Person),
        )
        else -> listOf(
            BottomNavSpec("customer/home", i18n.t("Home", "হোম"), Icons.Rounded.Home),
            BottomNavSpec("rent/browse", i18n.t("Rent", "ভাড়া"), Icons.Rounded.Apartment),
            BottomNavSpec("delivery/food", i18n.t("Food", "খাবার"), Icons.Rounded.Restaurant),
            BottomNavSpec("customer/bookings", i18n.t("Orders", "অর্ডার"), Icons.AutoMirrored.Rounded.ReceiptLong, AppEventHub.activeOrdersCount()),
            BottomNavSpec("common/profile", i18n.t("Profile", "প্রোফাইল"), Icons.Rounded.Person),
        )
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            // Brand header: solid emerald block with rounded bottom corners, centred wordmark and a white pill.
            // Top-level tabs show the full block; inner screens get a slim bar so content keeps the space.
            val isTopLevel = bottomItems.any { currentRoute == it.route }
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                        .background(BrandHeader)
                        .statusBarsPadding()
                        .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = if (isTopLevel) 18.dp else 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val onBrand = Color.White
                    val glass = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.16f))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = glass
                                .clickable { i18n.setLang(if (i18n.lang == "bn") "en" else "bn") }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(if (i18n.lang == "bn") "EN" else "বাং", color = onBrand, style = MaterialTheme.typography.labelLarge)
                        }
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (!isTopLevel) {
                                Text(
                                    "Janata",
                                    color = onBrand,
                                    fontFamily = BarlowCondensed,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 26.sp,
                                    modifier = Modifier.clickable { navigateTopLevel(startRoute) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(glass.size(36.dp).clickable(onClick = i18n.toggleDark), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (i18n.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = "Theme",
                                    tint = onBrand,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (me.role == "admin" || me.role == "customer") {
                                Box {
                                    Box(glass.size(36.dp).clickable { navController.navigate("common/notifications") }, contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Notifications, contentDescription = "Alerts", tint = onBrand, modifier = Modifier.size(20.dp))
                                    }
                                    if (session.unreadCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = 4.dp, y = (-3).dp)
                                                .defaultMinSize(minWidth = 18.dp)
                                                .height(18.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFFF4D4D))
                                                .padding(horizontal = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (session.unreadCount > 99) "99+" else "${session.unreadCount}",
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (isTopLevel) {
                        Text(
                            "Janata",
                            color = onBrand,
                            fontFamily = BarlowCondensed,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 52.sp,
                            lineHeight = 52.sp,
                            modifier = Modifier.padding(top = 2.dp).clickable { navigateTopLevel(startRoute) }
                        )
                        Text(
                            i18n.t("SERVICE POINT", "সার্ভিস পয়েন্ট"),
                            color = onBrand.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelMedium,
                            letterSpacing = 3.sp
                        )
                        Spacer(Modifier.height(12.dp))
                        // White pill under the wordmark (location for customers, role for staff)
                        Row(
                            modifier = Modifier
                                .widthIn(min = 220.dp, max = 300.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .clickable { navigateTopLevel(startRoute) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                when (me.role) { "admin" -> Icons.Rounded.Dashboard; "worker" -> Icons.Rounded.Engineering; else -> Icons.Rounded.LocationOn },
                                contentDescription = null,
                                tint = BrandHeader,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = when (me.role) {
                                    "admin" -> i18n.t("Admin Console", "অ্যাডমিন প্যানেল")
                                    "worker" -> "${i18n.t("Technician", "কর্মী")} · ${me.name ?: ""}"
                                    else -> DeliveryStore.selectedAddress
                                },
                                color = BrandHeader,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                // Secondary quick-access pill bar for Admin modules
                if (me.role == "admin") {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val extraTabs = listOf(
                                Triple("admin/post-suggestions", i18n.t("Post Ideas", "পোস্ট সাজেশন"), Icons.Rounded.AutoAwesome),
                                Triple("admin/message-orders", i18n.t("Inbox", "মেসেজ অর্ডার"), Icons.AutoMirrored.Rounded.Chat),
                                Triple("admin/knowledge", i18n.t("Knowledge book", "নলেজ বুক"), Icons.AutoMirrored.Rounded.MenuBook),
                                Triple("admin/catalog", i18n.t("Catalog", "সেবা ও এলাকা"), Icons.Rounded.Category),
                                Triple("admin/rentals", i18n.t("Rentals", "বাসা ভাড়া"), Icons.Rounded.HomeWork),
                                Triple("admin/complaints", i18n.t("Complaints", "অভিযোগ"), Icons.Rounded.ReportProblem),
                                Triple("admin/users", i18n.t("Users", "ব্যবহারকারী"), Icons.Rounded.Group),
                            )
                            extraTabs.forEach { (r, label, ic) ->
                                MinimalTab(
                                    label = label,
                                    selected = currentRoute.startsWith(r),
                                    icon = ic,
                                    onClick = { navController.navigate(r) { launchSingleTop = true } }
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            // Minimal dark bottom bar: brand-coloured icons, grey pill behind the active tab,
            // and (with an odd number of tabs) a raised round button in the centre.
            val fabIndex = if (bottomItems.size % 2 == 1) bottomItems.size / 2 else -1
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .navigationBarsPadding()
                        .height(70.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bottomItems.forEachIndexed { i, item ->
                        val selected = currentRoute.startsWith(item.route)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { navigateTopLevel(item.route) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (i == fabIndex) {
                                Spacer(Modifier.height(30.dp))   // the raised button sits above this label
                            } else {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                ) {
                                    BadgedBox(badge = {
                                        if (item.badge > 0) Badge(containerColor = Color(0xFFFF4D4D)) { Text(if (item.badge > 99) "99+" else "${item.badge}") }
                                    }) {
                                        Icon(item.icon, contentDescription = item.label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                                    }
                                }
                            }
                            Text(
                                item.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (fabIndex >= 0) {
                    val item = bottomItems[fabIndex]
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-24).dp)
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable { navigateTopLevel(item.route) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(item.icon, contentDescription = item.label, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            NavHost(
                navController = navController,
                startDestination = startRoute,
                enterTransition = { fadeIn() },
                exitTransition = { fadeOut() }
            ) {
                // -------- CUSTOMER ROUTES --------
                composable("customer/home") {
                    CustomerHomeScreen(
                        onOpenCategory = { navController.navigate("customer/category/$it") },
                        onOpenService = { navController.navigate("customer/service/$it") },
                        onOpenBooking = { navController.navigate("customer/booking/$it") },
                        onOpenRent = { navigateTopLevel("rent/browse") },
                        onOpenFood = { navigateTopLevel("delivery/food") },
                        onOpenPostRent = { navController.navigate("rent/new") },
                        onOpenWork = { navController.navigate("customer/work/$it") },
                        onOpenWorkJob = { navController.navigate("customer/work-order/$it") },
                        onOpenDeliveryOrder = { navController.navigate("delivery/order/$it") },
                        onOpenRentBooking = { navController.navigate("rent/booking/$it") },
                        userName = me.name ?: i18n.t("Customer", "গ্রাহক"),
                        userPhone = me.phone
                    )
                }
                composable("customer/work/{id}") { entry ->
                    ServiceWorkDetailScreen(
                        workId = entry.arguments?.getString("id") ?: "",
                        onBack = { navController.popBackStack() },
                        onOrderPlaced = { jid ->
                            navController.navigate("customer/work-order/$jid") {
                                popUpTo("customer/home")
                            }
                        }
                    )
                }
                composable("customer/work-order/{id}") { entry ->
                    ServiceJobTrackScreen(
                        jobId = entry.arguments?.getString("id") ?: "",
                        customerName = me.name ?: i18n.t("Customer", "গ্রাহক"),
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("delivery/food") {
                    FoodDeliveryScreen(
                        onOpenVendor = { navController.navigate("delivery/vendor/$it") },
                        onOpenRent = { navigateTopLevel("rent/browse") },
                        onOpenServices = { navigateTopLevel("customer/home") }
                    )
                }
                composable("delivery/vendor/{id}") { entry ->
                    VendorMenuScreen(
                        vendorId = entry.arguments?.getString("id") ?: "",
                        onBack = { navController.popBackStack() },
                        onOpenCart = { navController.navigate("delivery/cart") },
                        onOrderByMessage = { vid -> AppEventHub.openFloatingMessage(vendorId = vid, tab = "order") }
                    )
                }
                composable("delivery/cart") {
                    CartCheckoutScreen(
                        onBack = { navController.popBackStack() },
                        onAddMore = { vid -> navController.navigate("delivery/vendor/$vid") },
                        onOrderPlaced = { oid ->
                            navController.navigate("delivery/order/$oid") {
                                popUpTo("customer/bookings")
                            }
                        }
                    )
                }
                composable("delivery/order/{id}") { entry ->
                    DeliveryOrderTrackScreen(
                        orderId = entry.arguments?.getString("id") ?: "",
                        customerName = me.name ?: i18n.t("Customer", "গ্রাহক"),
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("customer/category/{id}") { entry ->
                    CategoryServicesScreen(
                        categoryId = entry.arguments?.getString("id") ?: "",
                        onBack = { navController.popBackStack() },
                        onOpenService = { navController.navigate("customer/service/$it") }
                    )
                }
                composable("customer/service/{id}") { entry ->
                    ServiceDetailScreen(
                        serviceId = entry.arguments?.getString("id") ?: "",
                        onBack = { navController.popBackStack() },
                        onBookNow = {
                            pendingPrefill = null
                            navController.navigate("customer/book/$it")
                        }
                    )
                }
                composable("customer/book/{serviceId}") { entry ->
                    BookServiceScreen(
                        serviceId = entry.arguments?.getString("serviceId") ?: "",
                        prefill = pendingPrefill,
                        onBack = { navController.popBackStack() },
                        onBooked = { bid ->
                            pendingPrefill = null
                            navController.navigate("customer/booking/$bid?justBooked=true") {
                                popUpTo("customer/home")
                            }
                        }
                    )
                }
                composable("customer/bookings") {
                    MyBookingsScreen(
                        onOpenBooking = { navController.navigate("customer/booking/$it") },
                        onFindServices = { navigateTopLevel("customer/home") },
                        onOpenDeliveryOrder = { navController.navigate("delivery/order/$it") },
                        onOpenFood = { navigateTopLevel("delivery/food") },
                        onOpenWorkJob = { navController.navigate("customer/work-order/$it") },
                        onOpenRentBooking = { navController.navigate("rent/booking/$it") },
                        onOpenRent = { navigateTopLevel("rent/browse") }
                    )
                }
                composable(
                    route = "customer/booking/{id}?justBooked={justBooked}",
                    arguments = listOf(navArgument("justBooked") { type = NavType.BoolType; defaultValue = false })
                ) { entry ->
                    CustomerBookingDetailScreen(
                        bookingId = entry.arguments?.getString("id") ?: "",
                        justBooked = entry.arguments?.getBoolean("justBooked") ?: false,
                        customerName = me.name ?: i18n.t("Customer", "গ্রাহক"),
                        onBack = { navController.popBackStack() },
                        onBookAgain = { serviceId, prefill ->
                            pendingPrefill = prefill
                            navController.navigate("customer/book/$serviceId")
                        }
                    )
                }

                // -------- HOME RENT ROUTES --------
                composable("rent/browse") {
                    RentBrowseScreen(
                        onOpenListing = { navController.navigate("rent/detail/$it") },
                        onOpenMine = { navController.navigate("rent/mine") },
                        onPostNew = { navController.navigate("rent/new") }
                    )
                }
                composable("rent/mine") {
                    MyListingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenListing = { navController.navigate("rent/detail/$it") },
                        onPostNew = { navController.navigate("rent/new") }
                    )
                }
                composable("rent/new") {
                    RentFormScreen(
                        editListingId = null,
                        onBack = { navController.popBackStack() },
                        onSaved = { lid ->
                            navController.navigate("rent/detail/$lid") {
                                popUpTo("rent/browse")
                            }
                        }
                    )
                }
                composable("rent/edit/{id}") { entry ->
                    RentFormScreen(
                        editListingId = entry.arguments?.getString("id"),
                        onBack = { navController.popBackStack() },
                        onSaved = { lid ->
                            navController.navigate("rent/detail/$lid") {
                                popUpTo("rent/browse")
                            }
                        }
                    )
                }
                composable("rent/detail/{id}") { entry ->
                    RentDetailScreen(
                        listingId = entry.arguments?.getString("id") ?: "",
                        me = me,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate("rent/edit/$it") },
                        onDeleted = { navController.popBackStack() },
                        onBookedMonthly = { bid ->
                            navController.navigate("rent/booking/$bid") {
                                popUpTo("rent/browse")
                            }
                        }
                    )
                }
                composable("rent/booking/{id}") { entry ->
                    RentBookingTrackScreen(
                        bookingId = entry.arguments?.getString("id") ?: "",
                        onBack = { navController.popBackStack() }
                    )
                }

                // -------- WORKER ROUTES --------
                composable("worker/jobs") {
                    WorkerJobsScreen(
                        me = me,
                        onReloadMe = { session.reloadMe() },
                        onOpenJob = { navController.navigate("worker/job/$it") }
                    )
                }
                composable("worker/job/{id}") { entry ->
                    WorkerJobDetailScreen(
                        jobId = entry.arguments?.getString("id") ?: "",
                        workerName = me.name ?: i18n.t("Worker", "কর্মী"),
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("worker/earnings") {
                    WorkerEarningsScreen()
                }

                // -------- ADMIN ROUTES --------
                composable("admin/dashboard") {
                    AdminDashboardScreen(
                        onOpenBookingsWithStatus = { st -> navController.navigate("admin/bookings?status=$st") },
                        onOpenBooking = { navController.navigate("admin/booking/$it") },
                        onNavigateTab = { navController.navigate(it) { launchSingleTop = true } }
                    )
                }
                composable(
                    route = "admin/bookings?status={status}&workerId={workerId}",
                    arguments = listOf(
                        navArgument("status") { type = NavType.StringType; defaultValue = "" },
                        navArgument("workerId") { type = NavType.StringType; defaultValue = "" }
                    )
                ) { entry ->
                    AdminBookingsScreen(
                        initialStatus = entry.arguments?.getString("status") ?: "",
                        workerFilterId = entry.arguments?.getString("workerId") ?: "",
                        onOpenBooking = { navController.navigate("admin/booking/$it") }
                    )
                }
                composable("admin/booking/{id}") { entry ->
                    AdminBookingDetailScreen(
                        bookingId = entry.arguments?.getString("id") ?: "",
                        onBack = { navController.popBackStack() },
                        onOpenWorker = { navController.navigate("admin/worker/$it") }
                    )
                }
                composable("admin/workers") {
                    AdminWorkersScreen(
                        onAddWorker = { navController.navigate("admin/workers/new") },
                        onOpenWorker = { navController.navigate("admin/worker/$it") }
                    )
                }
                composable("admin/workers/new") {
                    AdminWorkerFormScreen(
                        workerId = null,
                        onBack = { navController.popBackStack() },
                        onSaved = { wid ->
                            navController.navigate("admin/worker/$wid") {
                                popUpTo("admin/workers")
                            }
                        }
                    )
                }
                composable("admin/worker/{id}") { entry ->
                    AdminWorkerFormScreen(
                        workerId = entry.arguments?.getString("id"),
                        onBack = { navController.popBackStack() },
                        onSaved = {},
                        onSeeJobs = { wid -> navController.navigate("admin/bookings?workerId=$wid") }
                    )
                }
                composable("admin/catalog") { AdminCatalogScreen() }
                composable("admin/post-suggestions") { AdminPostSuggestionScreen() }
                composable("admin/message-orders") { AdminMessageOrdersScreen() }
                composable("admin/rentals") {
                    AdminRentalsScreen(onOpenListing = { navController.navigate("rent/detail/$it") })
                }
                composable("admin/complaints") {
                    AdminComplaintsScreen(onOpenBooking = { navController.navigate("admin/booking/$it") })
                }
                composable("admin/users") { AdminUsersScreen() }
                composable("admin/knowledge") { com.janata.servicepoint.ui.screens.admin.AdminKnowledgeScreen() }
                composable("admin/reports") { AdminReportsScreen() }

                // -------- COMMON ROUTES --------
                composable("common/notifications") {
                    NotificationsScreen(
                        role = me.role,
                        onUnreadChanged = { session.refreshUnreadAsync() },
                        onNavigate = { navController.navigate(it) }
                    )
                }
                composable("common/profile") {
                    ProfileScreen(
                        me = me,
                        onSaved = { session.reloadMe() },
                        onSignOut = { session.signOut() }
                    )
                }
            }

            // Floating View Cart Bar for Customers when cart has items
            val showFloatingCart = me.role == "customer" && DeliveryStore.cartItemCount > 0 && currentRoute != "delivery/cart"
            AnimatedVisibility(
                visible = showFloatingCart,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Surface(
                    onClick = { navController.navigate("delivery/cart") },
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0C0C0F),
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = i18n.t("Your order", "আপনার অর্ডার"),
                                fontFamily = BarlowCondensed,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 24.sp,
                                color = Color.White
                            )
                            Text(
                                text = "${i18n.t("Total", "মোট")}: ${formatMoney(DeliveryStore.grandTotal())} · ${DeliveryStore.cartItemCount} ${i18n.t("items", "টি")}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Surface(shape = CircleShape, color = Color.White) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(i18n.t("View Cart", "কার্ট দেখুন"), style = MaterialTheme.typography.titleMedium, color = Color(0xFF0C0C0F))
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color(0xFF0C0C0F))
                            }
                        }
                    }
                }
            }

            // Persistent Floating Message Bubble for Customers across all screens
            if (me.role == "customer") {
                FloatingMessageFab(
                    chatCount = AppEventHub.activeChatsCount(),
                    onClick = { AppEventHub.openFloatingMessage(tab = "order") },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = 16.dp,
                            bottom = if (showFloatingCart) 84.dp else 16.dp
                        )
                )
            }

            // Dynamic Cross-App Live Event Banner (rider/worker assignment, rent updates)
            val liveBanner = AppEventHub.activeBanner
            AnimatedVisibility(
                visible = liveBanner != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(14.dp)
            ) {
                liveBanner?.let { b ->
                    Surface(
                        onClick = {
                            AppEventHub.dismissBanner()
                            navController.navigate(b.targetRoute) { launchSingleTop = true }
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.inverseSurface,
                        shadowElevation = 10.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(text = b.emoji, fontSize = 24.sp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = b.title,
                                    color = MaterialTheme.colorScheme.inverseOnSurface,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = b.subtitle,
                                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                text = "→",
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }
                }
            }

            if (me.role == "customer" && AppEventHub.floatingSheetOpen) {
                FloatingMessageSheet(
                    senderName = me.name ?: i18n.t("Customer", "গ্রাহক"),
                    senderPhone = me.phone,
                    onOpenDeliveryOrder = { oid -> navController.navigate("delivery/order/$oid") },
                    onOpenWorkJob = { jid -> navController.navigate("customer/work-order/$jid") },
                    onOpenRentListing = { lid -> navController.navigate("rent/detail/$lid") },
                    onDismiss = { AppEventHub.closeFloatingMessage() }
                )
            }

            // Animated New-Job Banner for Workers
            AnimatedVisibility(
                visible = toastJob != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(14.dp)
            ) {
                toastJob?.let { tj ->
                    Surface(
                        onClick = {
                            session.dismissJobToast()
                            navController.navigate("worker/job/${tj.id}")
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.inverseSurface,
                        shadowElevation = 10.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.inverseOnSurface)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "${i18n.t("New Job Assigned", "নতুন কাজ")}: ${tj.serviceName} · ${tj.areaName}",
                                    color = MaterialTheme.colorScheme.inverseOnSurface,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = "→",
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
