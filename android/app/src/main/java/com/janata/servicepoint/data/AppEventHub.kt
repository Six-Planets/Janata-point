package com.janata.servicepoint.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

data class LiveAppBanner(
    val id: String,
    val emoji: String,
    val title: String,
    val subtitle: String,
    val targetRoute: String,
)

/**
 * Cross-app reactive coordinator linking Customer Home, Food Delivery, Service Works,
 * Monthly Rent, Orders, Floating Message Auto-Order, and Live Rider/Worker Chats.
 */
object AppEventHub {
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var bannerTimerJob: Job? = null

    var activeBanner by mutableStateOf<LiveAppBanner?>(null)
        private set

    var floatingSheetOpen by mutableStateOf(false)
        private set

    var preselectedVendorId by mutableStateOf<String?>(null)
        private set

    var preselectedTab by mutableStateOf("order") // "order" | "chats"
        private set

    fun openFloatingMessage(vendorId: String? = null, tab: String = "order") {
        preselectedVendorId = vendorId
        preselectedTab = tab
        floatingSheetOpen = true
    }

    fun clearVendorScope() {
        preselectedVendorId = null
    }

    fun closeFloatingMessage() {
        floatingSheetOpen = false
    }

    fun emitBanner(
        emoji: String,
        title: String,
        subtitle: String,
        targetRoute: String,
    ) {
        bannerTimerJob?.cancel()
        val banner = LiveAppBanner(
            id = UUID.randomUUID().toString(),
            emoji = emoji,
            title = title,
            subtitle = subtitle,
            targetRoute = targetRoute
        )
        activeBanner = banner
        bannerTimerJob = mainScope.launch {
            delay(8_500)
            if (activeBanner?.id == banner.id) activeBanner = null
        }
    }

    fun dismissBanner() {
        bannerTimerJob?.cancel()
        activeBanner = null
    }

    fun activeOrdersCount(): Int {
        val food = DeliveryStore.orders.count { it.status != "delivered" }
        val works = ServiceWorkStore.jobs.count { it.status != "completed" }
        val rents = RentStore.bookings.count { it.status != "active_lease" }
        return food + works + rents
    }

    fun activeChatsCount(): Int {
        val foodChats = DeliveryStore.orders.count { it.status != "placed" && it.status != "delivered" }
        val workChats = ServiceWorkStore.jobs.count { it.status != "requested" && it.status != "completed" }
        return foodChats + workChats
    }

    fun scheduleDynamicFoodRiderAssignment(
        orderId: String,
        code: String,
        vendorName: String,
    ) {
        // Seed initial rider greeting immediately so chat is ready right away
        ChatAndMessageStore.seedInitialGreetingIfNeeded(
            threadType = "food_delivery",
            threadId = orderId,
            counterpartRole = "rider",
            counterpartName = "Rafiqul Islam",
            greeting = "Assalamu Alaikum! I'm Rafiq, your rider for $code. Picking up from $vendorName now — message me anytime 🛵"
        )
        mainScope.launch {
            delay(2_500)
            val current = DeliveryStore.orderById(orderId) ?: return@launch
            if (current.status == "placed") {
                DeliveryStore.advanceOrderStatus(orderId)
                emitBanner(
                    emoji = "🛵",
                    title = "Rider Rafiq assigned ($code)",
                    subtitle = "Picking up from $vendorName · Tap for live chat",
                    targetRoute = "delivery/order/$orderId"
                )
            }
        }
    }

    fun scheduleDynamicServiceWorkerAssignment(
        jobId: String,
        code: String,
        workTitle: String,
    ) {
        mainScope.launch {
            delay(4_000)
            val current = ServiceWorkStore.jobById(jobId) ?: return@launch
            if (current.status == "requested") {
                ServiceWorkStore.advanceJobStatus(jobId)
                ChatAndMessageStore.seedInitialGreetingIfNeeded(
                    threadType = "service_work",
                    threadId = jobId,
                    counterpartRole = "worker",
                    counterpartName = "Karim Ahmed",
                    greeting = "Hello! I'm Karim, assigned for $workTitle ($code). I have all ${current.prepTools.size} preparation tools ready 🧰"
                )
                emitBanner(
                    emoji = "🧰",
                    title = "Technician Karim assigned ($code)",
                    subtitle = "$workTitle · Tap to chat & track",
                    targetRoute = "customer/work-order/$jobId"
                )
            }
        }
    }
}
