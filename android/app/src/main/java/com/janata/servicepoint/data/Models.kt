package com.janata.servicepoint.data

import org.json.JSONArray
import org.json.JSONObject

data class LatLng(val lat: Double, val lng: Double)

val DEFAULT_DHAKA = LatLng(23.8103, 90.4125)

data class WorkerMiniProfile(
    val isAvailable: Boolean,
    val isActive: Boolean,
    val avgRating: String,
    val ratingCount: Int,
    val completedJobs: Int,
)

data class UserMe(
    val id: String,
    val phone: String,
    val name: String?,
    val role: String, // "customer" | "worker" | "admin"
    val language: String,
    val photoUrl: String?,
    val worker: WorkerMiniProfile? = null,
)

data class Paged<T>(
    val data: List<T>,
    val page: Int,
    val perPage: Int,
    val total: Int,
)

data class AreaItem(
    val id: String,
    val name: String,
    val nameBn: String,
    val nameEn: String,
    val isActive: Boolean,
)

data class CategoryItem(
    val id: String,
    val slug: String,
    val name: String,
    val nameBn: String,
    val nameEn: String,
    val serviceCount: Int,
    val commissionType: String,
    val commissionValue: String,
    val isActive: Boolean,
    val updatedAt: String,
)

data class ServiceItem(
    val id: String,
    val categoryId: String,
    val name: String,
    val nameBn: String,
    val nameEn: String,
    val description: String,
    val descriptionBn: String,
    val descriptionEn: String,
    val included: List<String>,
    val includedBn: List<String>,
    val includedEn: List<String>,
    val priceType: String,
    val priceMin: String,
    val priceMax: String?,
    val priceUnit: String?,
    val priceUnitBn: String,
    val priceUnitEn: String,
    val imageUrl: String?,
    val avgRating: Double,
    val ratingCount: Int,
    val isActive: Boolean,
)

data class ReviewItem(
    val id: String,
    val rating: Int,
    val customerName: String,
    val comment: String?,
    val createdAt: String,
)

data class StatusEvent(
    val to: String,
    val at: String,
    val note: String?,
)

data class AuditEntry(
    val action: String,
    val createdAt: String,
    val afterJson: String,
)

data class BookingWorkerCard(
    val id: String,
    val name: String,
    val phone: String?,
    val photoUrl: String?,
    val avgRating: Double,
)

data class BookingPerson(
    val id: String,
    val name: String,
    val phone: String?,
)

data class BookingItem(
    val id: String,
    val code: String,
    val status: String,
    val serviceId: String,
    val serviceName: String,
    val areaId: String,
    val areaName: String,
    val address: String,
    val location: LatLng,
    val scheduledFor: String?,
    val note: String?,
    val photos: List<String>,
    val priceType: String,
    val priceMin: String,
    val priceMax: String?,
    val finalAmount: String?,
    val commissionAmount: String?,
    val paymentStatus: String,
    val cancelReason: String?,
    val worker: BookingWorkerCard?,
    val customer: BookingPerson?,
    val history: List<StatusEvent>,
    val audit: List<AuditEntry>,
    val createdAt: String,
)

data class WorkerLocationFix(
    val lat: Double,
    val lng: Double,
    val updatedAt: String,
)

data class SuggestedWorker(
    val id: String,
    val name: String,
    val isAvailable: Boolean,
    val openJobs: Int,
    val avgRating: Double,
    val ratingCount: Int,
    val distanceM: Double?,
)

data class RentListing(
    val id: String,
    val ownerId: String,
    val ownerName: String?,
    val title: String,
    val propertyType: String,
    val tenantType: String,
    val bedrooms: Int,
    val bathrooms: Int,
    val sizeSqft: Int?,
    val rentAmount: String,
    val advanceAmount: String,
    val availableFrom: String,
    val areaId: String,
    val areaName: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val description: String?,
    val contactPhone: String?,
    val status: String,
    val rejectionReason: String?,
    val photos: List<String>,
    val enquiryCount: Int,
    val viewCount: Int,
    val hasEnquired: Boolean,
    val createdAt: String,
    val updatedAt: String,
)

data class RentEnquiry(
    val id: String,
    val customerName: String,
    val customerPhone: String,
    val message: String?,
    val createdAt: String,
)

data class NotificationItem(
    val id: String,
    val title: String,
    val body: String,
    val readAt: String?,
    val createdAt: String,
    val bookingId: String?,
    val listingId: String?,
    val complaintId: String?,
    val settlementId: String?,
)

data class SettlementItem(
    val id: String,
    val amount: String,
    val method: String,
    val reference: String?,
    val createdAt: String,
)

data class WorkerEarnings(
    val jobs: Int,
    val grossCollected: String,
    val commission: String,
    val net: String,
    val due: String,
    val settlements: List<SettlementItem>,
)

data class AdminWorkerItem(
    val id: String,
    val phone: String,
    val name: String,
    val photoUrl: String?,
    val nidNumber: String,
    val nidPhotoUrl: String?,
    val address: String,
    val homeAreaId: String?,
    val notes: String,
    val serviceIds: List<String>,
    val isActive: Boolean,
    val isAvailable: Boolean,
    val avgRating: Double,
    val ratingCount: Int,
    val completedJobs: Int,
    val due: String,
    val joinedAt: String,
)

data class WorkerBalance(
    val commissionEarned: String,
    val settled: String,
    val due: String,
    val settlements: List<SettlementItem>,
)

data class ComplaintItem(
    val id: String,
    val bookingId: String,
    val bookingCode: String,
    val type: String,
    val status: String,
    val description: String,
    val resolutionNote: String,
    val photoUrls: List<String>,
    val customerName: String,
    val customerPhone: String,
    val createdAt: String,
)

data class AdminUserRow(
    val id: String,
    val name: String?,
    val phone: String,
    val role: String,
    val status: String,
)

data class ReportSummary(
    val bookings: Int,
    val requested: Int,
    val assigned: Int,
    val onTheWay: Int,
    val inProgress: Int,
    val completed: Int,
    val cancelled: Int,
    val gross: String,
    val commission: String,
    val outstandingDues: String,
    val newCustomers: Int,
    val openComplaints: Int,
    val pendingListings: Int,
    val avgRating: String?,
)

data class DailyReportPoint(
    val day: String,
    val bookings: Int,
    val completed: Int,
    val gross: Double,
    val commission: Double,
)

// ---------------- JSON Parsers ----------------

fun JSONObject.str(key: String): String? =
    if (has(key) && !isNull(key)) optString(key).takeIf { it != "null" } else null

fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    return List(length()) { optString(it) }.filter { it.isNotBlank() && it != "null" }
}

fun <T> parsePaged(obj: JSONObject, itemParser: (JSONObject) -> T): Paged<T> {
    val arr = obj.optJSONArray("data") ?: JSONArray()
    val list = List(arr.length()) { idx -> itemParser(arr.getJSONObject(idx)) }
    return Paged(
        data = list,
        page = obj.optInt("page", 1),
        perPage = obj.optInt("per_page", 20),
        total = obj.optInt("total", list.size)
    )
}

fun parseMe(o: JSONObject): UserMe {
    val w = o.optJSONObject("worker")
    return UserMe(
        id = o.optString("id"),
        phone = o.optString("phone"),
        name = o.str("name")?.takeIf { it.isNotBlank() },
        role = o.optString("role", "customer"),
        language = o.optString("language", "bn"),
        photoUrl = o.str("photo_url")?.takeIf { it.isNotBlank() },
        worker = w?.let {
            WorkerMiniProfile(
                isAvailable = it.optBoolean("is_available", false),
                isActive = it.optBoolean("is_active", true),
                avgRating = it.optString("avg_rating", "0"),
                ratingCount = it.optInt("rating_count", 0),
                completedJobs = it.optInt("completed_jobs", 0),
            )
        }
    )
}

fun parseArea(o: JSONObject) = AreaItem(
    id = o.optString("id"),
    name = o.str("name") ?: o.str("name_bn") ?: o.optString("name_en"),
    nameBn = o.optString("name_bn", o.optString("name")),
    nameEn = o.optString("name_en", o.optString("name")),
    isActive = o.optBoolean("is_active", true),
)

fun parseCategory(o: JSONObject) = CategoryItem(
    id = o.optString("id"),
    slug = o.optString("slug"),
    name = o.str("name") ?: o.str("name_bn") ?: o.optString("name_en"),
    nameBn = o.optString("name_bn", o.optString("name")),
    nameEn = o.optString("name_en", o.optString("name")),
    serviceCount = o.optInt("service_count", 0),
    commissionType = o.optString("commission_type", "percent"),
    commissionValue = o.optString("commission_value", "10"),
    isActive = o.optBoolean("is_active", true),
    updatedAt = o.optString("updated_at"),
)

fun parseService(o: JSONObject) = ServiceItem(
    id = o.optString("id"),
    categoryId = o.optString("category_id"),
    name = o.str("name") ?: o.str("name_bn") ?: o.optString("name_en"),
    nameBn = o.optString("name_bn", o.optString("name")),
    nameEn = o.optString("name_en", o.optString("name")),
    description = o.str("description") ?: o.str("description_bn") ?: "",
    descriptionBn = o.str("description_bn") ?: "",
    descriptionEn = o.str("description_en") ?: "",
    included = o.optJSONArray("included").toStringList(),
    includedBn = o.optJSONArray("included_bn").toStringList(),
    includedEn = o.optJSONArray("included_en").toStringList(),
    priceType = o.optString("price_type", "fixed"),
    priceMin = o.optString("price_min", "0"),
    priceMax = o.str("price_max"),
    priceUnit = o.str("price_unit"),
    priceUnitBn = o.str("price_unit_bn") ?: "",
    priceUnitEn = o.str("price_unit_en") ?: "",
    imageUrl = o.str("image_url")?.takeIf { it.isNotBlank() },
    avgRating = o.optDouble("avg_rating", 0.0).let { if (it.isNaN()) 0.0 else it },
    ratingCount = o.optInt("rating_count", 0),
    isActive = o.optBoolean("is_active", true),
)

fun parseReview(o: JSONObject) = ReviewItem(
    id = o.optString("id"),
    rating = o.optInt("rating", 5),
    customerName = o.optString("customer_name", "Customer"),
    comment = o.str("comment"),
    createdAt = o.optString("created_at"),
)

fun parseBooking(o: JSONObject): BookingItem {
    val svc = o.optJSONObject("service")
    val area = o.optJSONObject("area")
    val loc = o.optJSONObject("location")
    val pr = o.optJSONObject("price")
    val wk = o.optJSONObject("worker")
    val cu = o.optJSONObject("customer")
    val histArr = o.optJSONArray("history") ?: JSONArray()
    val audArr = o.optJSONArray("audit") ?: JSONArray()

    return BookingItem(
        id = o.optString("id"),
        code = o.optString("code"),
        status = o.optString("status"),
        serviceId = svc?.optString("id") ?: o.optString("service_id"),
        serviceName = svc?.optString("name") ?: "",
        areaId = area?.optString("id") ?: o.optString("area_id"),
        areaName = area?.optString("name") ?: "",
        address = o.optString("address"),
        location = LatLng(
            lat = loc?.optDouble("lat", DEFAULT_DHAKA.lat) ?: DEFAULT_DHAKA.lat,
            lng = loc?.optDouble("lng", DEFAULT_DHAKA.lng) ?: DEFAULT_DHAKA.lng
        ),
        scheduledFor = o.str("scheduled_for"),
        note = o.str("note")?.takeIf { it.isNotBlank() },
        photos = (o.optJSONArray("photos") ?: o.optJSONArray("photo_urls")).toStringList(),
        priceType = pr?.optString("type") ?: o.optString("price_type", "fixed"),
        priceMin = pr?.optString("min") ?: o.optString("price_min", "0"),
        priceMax = pr?.str("max") ?: o.str("price_max"),
        finalAmount = o.str("final_amount"),
        commissionAmount = o.str("commission_amount"),
        paymentStatus = o.optString("payment_status", "unpaid"),
        cancelReason = o.str("cancel_reason"),
        worker = wk?.let {
            BookingWorkerCard(
                id = it.optString("id"),
                name = it.optString("name"),
                phone = it.str("phone"),
                photoUrl = it.str("photo_url"),
                avgRating = it.optDouble("avg_rating", 0.0).let { r -> if (r.isNaN()) 0.0 else r }
            )
        },
        customer = cu?.let {
            BookingPerson(
                id = it.optString("id"),
                name = it.optString("name"),
                phone = it.str("phone")
            )
        },
        history = List(histArr.length()) { idx ->
            val h = histArr.getJSONObject(idx)
            StatusEvent(to = h.optString("to"), at = h.optString("at"), note = h.str("note"))
        },
        audit = List(audArr.length()) { idx ->
            val a = audArr.getJSONObject(idx)
            AuditEntry(
                action = a.optString("action"),
                createdAt = a.optString("created_at"),
                afterJson = a.opt("after")?.toString() ?: ""
            )
        },
        createdAt = o.optString("created_at"),
    )
}

fun parseRentListing(o: JSONObject) = RentListing(
    id = o.optString("id"),
    ownerId = o.optString("owner_id"),
    ownerName = o.str("owner_name"),
    title = o.optString("title"),
    propertyType = o.optString("property_type", "flat"),
    tenantType = o.optString("tenant_type", "any"),
    bedrooms = o.optInt("bedrooms", 1),
    bathrooms = o.optInt("bathrooms", 1),
    sizeSqft = if (o.has("size_sqft") && !o.isNull("size_sqft")) o.optInt("size_sqft") else null,
    rentAmount = o.optString("rent_amount", "0"),
    advanceAmount = o.optString("advance_amount", "0"),
    availableFrom = o.optString("available_from"),
    areaId = o.optString("area_id"),
    areaName = o.optString("area_name"),
    address = o.optString("address"),
    lat = o.optDouble("lat", DEFAULT_DHAKA.lat),
    lng = o.optDouble("lng", DEFAULT_DHAKA.lng),
    description = o.str("description"),
    contactPhone = o.str("contact_phone"),
    status = o.optString("status", "approved"),
    rejectionReason = o.str("rejection_reason"),
    photos = o.optJSONArray("photos").toStringList(),
    enquiryCount = o.optInt("enquiry_count", 0),
    viewCount = o.optInt("view_count", 0),
    hasEnquired = o.optBoolean("has_enquired", false),
    createdAt = o.optString("created_at"),
    updatedAt = o.optString("updated_at"),
)

fun parseNotification(o: JSONObject): NotificationItem {
    val d = o.optJSONObject("data")
    return NotificationItem(
        id = o.optString("id"),
        title = o.optString("title"),
        body = o.optString("body"),
        readAt = o.str("read_at"),
        createdAt = o.optString("created_at"),
        bookingId = d?.str("booking_id"),
        listingId = d?.str("listing_id"),
        complaintId = d?.str("complaint_id"),
        settlementId = d?.str("settlement_id"),
    )
}

fun parseSettlement(o: JSONObject) = SettlementItem(
    id = o.optString("id"),
    amount = o.optString("amount", "0"),
    method = o.optString("method", "cash"),
    reference = o.str("reference"),
    createdAt = o.optString("created_at"),
)

fun parseAdminWorker(o: JSONObject) = AdminWorkerItem(
    id = o.optString("id"),
    phone = o.optString("phone"),
    name = o.optString("name"),
    photoUrl = o.str("photo_url"),
    nidNumber = o.str("nid_number") ?: "",
    nidPhotoUrl = o.str("nid_photo_url"),
    address = o.str("address") ?: "",
    homeAreaId = o.str("home_area_id"),
    notes = o.str("notes") ?: "",
    serviceIds = o.optJSONArray("service_ids").toStringList(),
    isActive = o.optBoolean("is_active", true),
    isAvailable = o.optBoolean("is_available", false),
    avgRating = o.optDouble("avg_rating", 0.0).let { if (it.isNaN()) 0.0 else it },
    ratingCount = o.optInt("rating_count", 0),
    completedJobs = o.optInt("completed_jobs", 0),
    due = o.optString("due", "0"),
    joinedAt = o.optString("joined_at"),
)
