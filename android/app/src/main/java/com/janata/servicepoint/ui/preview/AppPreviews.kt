package com.janata.servicepoint.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.janata.servicepoint.data.BookingItem
import com.janata.servicepoint.data.BookingPerson
import com.janata.servicepoint.data.BookingWorkerCard
import com.janata.servicepoint.data.CategoryItem
import com.janata.servicepoint.data.DailyReportPoint
import com.janata.servicepoint.data.LatLng
import com.janata.servicepoint.data.ReportSummary
import com.janata.servicepoint.data.StatusEvent
import com.janata.servicepoint.data.UserMe
import com.janata.servicepoint.data.WorkerLocationFix
import com.janata.servicepoint.data.WorkerMiniProfile
import com.janata.servicepoint.ui.screens.admin.AdminDashboardScreen
import com.janata.servicepoint.ui.screens.admin.AdminDashboardSnapshot
import com.janata.servicepoint.ui.screens.admin.AdminReportsScreen
import com.janata.servicepoint.ui.screens.auth.LoginScreen
import com.janata.servicepoint.ui.screens.customer.CustomerBookingDetailScreen
import com.janata.servicepoint.ui.screens.customer.CustomerHomeScreen
import com.janata.servicepoint.ui.screens.customer.ServiceWorkDetailScreen
import com.janata.servicepoint.ui.screens.delivery.FoodDeliveryScreen
import com.janata.servicepoint.ui.screens.rent.RentBrowseScreen
import com.janata.servicepoint.ui.screens.worker.WorkerJobDetailScreen
import com.janata.servicepoint.ui.screens.worker.WorkerJobsScreen
import com.janata.servicepoint.ui.theme.JanataTheme

private val sampleCategories = listOf(
    CategoryItem("1", "home-repair", "বাসা মেরামত", "বাসা মেরামত", "Home Repair", 8, "percent", "10", true, ""),
    CategoryItem("2", "cleaning", "পরিষ্কার-পরিচ্ছন্নতা", "পরিষ্কার-পরিচ্ছন্নতা", "Cleaning & Help", 5, "percent", "10", true, ""),
    CategoryItem("3", "paperwork", "কাগজপত্র সহায়তা", "কাগজপত্র সহায়তা", "Paperwork Help", 4, "percent", "10", true, ""),
)

private val sampleActiveBooking = BookingItem(
    id = "b1",
    code = "JSP-1042",
    status = "on_the_way",
    serviceId = "s1",
    serviceName = "Ceiling Fan & Wiring Repair",
    areaId = "a1",
    areaName = "College Para",
    address = "House 14, Mosque Road, 2nd Floor",
    location = LatLng(23.8125, 90.4140),
    scheduledFor = null,
    note = "Living room fan is making a clicking sound",
    photos = emptyList(),
    priceType = "range",
    priceMin = "300",
    priceMax = "700",
    finalAmount = null,
    commissionAmount = null,
    paymentStatus = "unpaid",
    cancelReason = null,
    worker = BookingWorkerCard("w1", "Karim Mia", "+8801811000000", null, 4.9),
    customer = BookingPerson("c1", "Rahim Uddin", "+8801911000000"),
    history = listOf(
        StatusEvent("requested", "2026-12-04T16:10:00Z", null),
        StatusEvent("assigned", "2026-12-04T16:14:00Z", null),
        StatusEvent("on_the_way", "2026-12-04T16:20:00Z", null),
    ),
    audit = emptyList(),
    createdAt = "2026-12-04T16:10:00Z"
)

@Preview(name = "1 · Login & Dev Role Dock (Bangla)", showBackground = true, widthDp = 400, heightDp = 840)
@Composable
fun LoginScreenBanglaPreview() {
    JanataTheme(darkTheme = false, lang = "bn") {
        LoginScreen(onSignedIn = { _, _ -> }, previewServerConnected = true)
    }
}

@Preview(name = "2 · Customer Home (Light · EN)", showBackground = true, widthDp = 400, heightDp = 840)
@Composable
fun CustomerHomeLightPreview() {
    JanataTheme(darkTheme = false, lang = "en") {
        CustomerHomeScreen(
            onOpenCategory = {},
            onOpenService = {},
            onOpenBooking = {},
            onOpenRent = {},
            previewCategories = sampleCategories.map { it.copy(name = it.nameEn) },
            previewActiveBookings = listOf(sampleActiveBooking)
        )
    }
}

@Preview(name = "3 · Customer Home (Dark · বাংলা)", showBackground = true, widthDp = 400, heightDp = 840)
@Composable
fun CustomerHomeDarkPreview() {
    JanataTheme(darkTheme = true, lang = "bn") {
        CustomerHomeScreen(
            onOpenCategory = {},
            onOpenService = {},
            onOpenBooking = {},
            onOpenRent = {},
            previewCategories = sampleCategories,
            previewActiveBookings = listOf(sampleActiveBooking.copy(serviceName = "সিলিং ফ্যান ও ওয়্যারিং মেরামত"))
        )
    }
}

@Preview(name = "4 · Live Radar Booking Tracker", showBackground = true, widthDp = 400, heightDp = 880)
@Composable
fun CustomerLiveTrackingPreview() {
    JanataTheme(darkTheme = false, lang = "en") {
        CustomerBookingDetailScreen(
            bookingId = "b1",
            onBack = {},
            onBookAgain = { _, _ -> },
            previewBooking = sampleActiveBooking,
            previewWorkerLoc = WorkerLocationFix(23.8100, 90.4110, "2026-12-04T16:24:00Z")
        )
    }
}

@Preview(name = "5 · Worker Active Jobs & Switch", showBackground = true, widthDp = 400, heightDp = 820)
@Composable
fun WorkerJobsPreview() {
    JanataTheme(darkTheme = false, lang = "en") {
        WorkerJobsScreen(
            me = UserMe(
                id = "w1",
                phone = "+8801800000001",
                name = "Karim Mia",
                role = "worker",
                language = "en",
                photoUrl = null,
                worker = WorkerMiniProfile(isAvailable = true, isActive = true, avgRating = "4.9", ratingCount = 42, completedJobs = 118)
            ),
            onReloadMe = {},
            onOpenJob = {},
            previewJobs = listOf(sampleActiveBooking.copy(status = "assigned"))
        )
    }
}

@Preview(name = "6 · Worker Step 1/3 Job Screen", showBackground = true, widthDp = 400, heightDp = 860)
@Composable
fun WorkerJobDetailPreview() {
    JanataTheme(darkTheme = false, lang = "en") {
        WorkerJobDetailScreen(
            jobId = "b1",
            onBack = {},
            previewJob = sampleActiveBooking.copy(status = "assigned")
        )
    }
}

@Preview(name = "7 · Admin Operations Command", showBackground = true, widthDp = 400, heightDp = 840)
@Composable
fun AdminDashboardPreview() {
    JanataTheme(darkTheme = false, lang = "en") {
        AdminDashboardScreen(
            onOpenBookingsWithStatus = {},
            onOpenBooking = {},
            onNavigateTab = {},
            previewSnapshot = AdminDashboardSnapshot(
                statusCounts = mapOf("requested" to 3, "assigned" to 2, "on_the_way" to 1, "in_progress" to 2, "completed" to 84),
                openComplaints = 1,
                activeWorkers = 14,
                pendingListings = 2,
                waitingBookings = listOf(sampleActiveBooking.copy(status = "requested", worker = null))
            )
        )
    }
}

@Preview(name = "8 · Admin Revenue Analytics & Chart (Dark)", showBackground = true, widthDp = 400, heightDp = 840)
@Composable
fun AdminReportsDarkPreview() {
    JanataTheme(darkTheme = true, lang = "en") {
        AdminReportsScreen(
            previewSummary = ReportSummary(
                bookings = 92,
                requested = 3,
                assigned = 2,
                onTheWay = 1,
                inProgress = 2,
                completed = 81,
                cancelled = 3,
                gross = "54800",
                commission = "5480",
                outstandingDues = "1350",
                newCustomers = 37,
                openComplaints = 1,
                pendingListings = 2,
                avgRating = "4.8"
            ),
            previewDaily = listOf(
                DailyReportPoint("11-28", 8, 7, 4200.0, 420.0),
                DailyReportPoint("11-29", 11, 10, 6500.0, 650.0),
                DailyReportPoint("11-30", 9, 8, 5100.0, 510.0),
                DailyReportPoint("12-01", 14, 13, 8900.0, 890.0),
                DailyReportPoint("12-02", 12, 11, 7400.0, 740.0),
                DailyReportPoint("12-03", 16, 15, 10600.0, 1060.0),
                DailyReportPoint("12-04", 19, 17, 12100.0, 1210.0),
            )
        )
    }
}

@Preview(name = "9 · Food Delivery Hub (Light · EN)", showBackground = true, widthDp = 400, heightDp = 880)
@Composable
fun FoodDeliveryPreview() {
    JanataTheme(darkTheme = false, lang = "en") {
        FoodDeliveryScreen(
            onOpenVendor = {},
            onOpenRent = {},
            onOpenServices = {}
        )
    }
}

@Preview(name = "10 · Monthly Rent & Offices · 0% Fee (Dark · বাংলা)", showBackground = true, widthDp = 400, heightDp = 880)
@Composable
fun RentMarketplacePreview() {
    JanataTheme(darkTheme = true, lang = "bn") {
        RentBrowseScreen(
            onOpenListing = {},
            onOpenMine = {},
            onPostNew = {}
        )
    }
}

@Preview(name = "11 · AC Servicing + Add-Ins & Prep List", showBackground = true, widthDp = 400, heightDp = 920)
@Composable
fun ServiceWorkDetailPreview() {
    JanataTheme(darkTheme = false, lang = "en") {
        ServiceWorkDetailScreen(
            workId = "work_ac_servicing",
            onBack = {},
            onOrderPlaced = {},
            previewSelectedAddOnIds = listOf("ac_cleaning")
        )
    }
}
