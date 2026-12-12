package com.janata.servicepoint.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Color
import com.janata.servicepoint.ui.theme.I18nState
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class RentTypeChip(
    val id: String,
    val emoji: String,
    val labelEn: String,
    val labelBn: String,
) {
    fun label(i18n: I18nState): String = i18n.t(labelEn, labelBn)
}

data class PlatformRentListing(
    val id: String,
    val ownerId: String,
    val ownerName: String,
    val ownerPhone: String,
    val titleEn: String,
    val titleBn: String,
    val propertyType: String, // "flat" | "office" | "house" | "shop" | "room" | "sublet"
    val tenantType: String,   // "family" | "bachelor" | "office" | "any"
    val bedrooms: Int,
    val bathrooms: Int,
    val sizeSqft: Int?,
    val floorLabel: String,
    val rentAmount: Int,
    val advanceAmount: Int,
    val minMonths: Int,
    val availableFrom: String,
    val areaName: String,
    val address: String,
    val location: LatLng,
    val descriptionEn: String,
    val descriptionBn: String,
    val amenities: List<String>,
    val emoji: String,
    val accentColor: Color,
    val allowMonthlyBooking: Boolean = true,
    val status: String = "approved",
    val isLocal: Boolean = true,
    val photoUrls: List<String> = emptyList(),
) {
    fun title(i18n: I18nState): String = i18n.t(titleEn, titleBn)
    fun description(i18n: I18nState): String = i18n.t(descriptionEn, descriptionBn)
}

data class MonthlyRentBooking(
    val id: String,
    val code: String,
    val listingId: String,
    val listingTitle: String,
    val propertyType: String,
    val ownerName: String,
    val ownerPhone: String,
    val areaName: String,
    val address: String,
    val location: LatLng,
    val startMonth: String,
    val months: Int,
    val monthlyRent: Int,
    val advanceAmount: Int,
    val platformFee: Int = 0, // Always 0% / ৳0
    val firstPaymentTotal: Int,
    val contractTotal: Int,
    val selectedExtras: List<String>,
    val note: String,
    val status: String, // "requested" | "owner_approved" | "agreement_ready" | "active_lease"
    val createdAt: String,
)

object RentCatalog {
    val propertyTypeChips = listOf(
        RentTypeChip("flat", "🏢", "Flat", "ফ্ল্যাট"),
        RentTypeChip("office", "💼", "Office", "অফিস"),
        RentTypeChip("house", "🏠", "House", "বাড়ি"),
        RentTypeChip("shop", "🏪", "Shop", "দোকান"),
        RentTypeChip("room", "🛏️", "Room", "রুম"),
        RentTypeChip("sublet", "🔑", "Sublet", "সাবলেট"),
    )

    val allAmenities = listOf(
        "Generator", "Lift", "Wi-Fi", "Parking", "AC Ready", "Gas", "CCTV", "24/7 Guard"
    )

    val monthlyExtrasOptions = listOf(
        "Reserved Parking",
        "High-Speed Wi-Fi",
        "Furnished / Desks",
        "Cleaning Support"
    )

    val featuredListings: List<PlatformRentListing> = listOf(
        PlatformRentListing(
            id = "rent_flat_college",
            ownerId = "owner_1",
            ownerName = "Haji Mosharraf Hossain",
            ownerPhone = "+8801711001122",
            titleEn = "Modern 3-Bed Family Flat · College Para",
            titleBn = "আধুনিক ৩ বেডের ফ্যামিলি ফ্ল্যাট · কলেজ পাড়া",
            propertyType = "flat",
            tenantType = "family",
            bedrooms = 3,
            bathrooms = 2,
            sizeSqft = 1350,
            floorLabel = "4th Floor",
            rentAmount = 14500,
            advanceAmount = 14500,
            minMonths = 3,
            availableFrom = LocalDate.now().toString(),
            areaName = "College Para",
            address = "House 18, College Para Main Lane",
            location = LatLng(23.8128, 90.4142),
            descriptionEn = "Bright south-facing 3-bedroom apartment with wide balcony, piped gas, lift, and 24/7 generator backup.",
            descriptionBn = "দক্ষিণমুখী খোলামেলা ৩ বেডরুমের ফ্ল্যাট, বড় বারান্দা, গ্যাস, লিফট ও জেনারেটর সুবিধা সহ।",
            amenities = listOf("Lift", "Generator", "Gas", "CCTV"),
            emoji = "🏢",
            accentColor = Color(0xFF006B2C),
            allowMonthlyBooking = true
        ),
        PlatformRentListing(
            id = "rent_office_main",
            ownerId = "owner_2",
            ownerName = "Rahman Commercial Tower",
            ownerPhone = "+8801812002233",
            titleEn = "Ready Corporate Office Suite (1,200 sq ft)",
            titleBn = "রেডি কর্পোরেট অফিস স্পেস (১,২০০ বর্গফুট)",
            propertyType = "office",
            tenantType = "office",
            bedrooms = 2,
            bathrooms = 2,
            sizeSqft = 1200,
            floorLabel = "3rd Floor",
            rentAmount = 28000,
            advanceAmount = 28000,
            minMonths = 6,
            availableFrom = LocalDate.now().toString(),
            areaName = "Station Road",
            address = "Level 3, Rahman Plaza, Station Road",
            location = LatLng(23.8145, 90.4110),
            descriptionEn = "Glass-partitioned main hall, director cabin, reception counter, fiber optic internet, AC ducting, and basement parking. Ideal for IT, agency, or clinic.",
            descriptionBn = "গ্লাস পার্টিশন হল, ডিরেক্টর রুম, রিসেপশন, ফাইবার ইন্টারনেট, এসি লাইন ও পার্কিং সহ রেডি অফিস।",
            amenities = listOf("AC Ready", "Wi-Fi", "Generator", "Lift", "Parking", "24/7 Guard"),
            emoji = "💼",
            accentColor = Color(0xFF082B0E),
            allowMonthlyBooking = true
        ),
        PlatformRentListing(
            id = "rent_office_cabin",
            ownerId = "owner_3",
            ownerName = "Town WorkHub",
            ownerPhone = "+8801913003344",
            titleEn = "Furnished Startup Office Cabin · 1-Month Flexible",
            titleBn = "ফার্নিশড স্টার্টআপ অফিস কেবিন · মাসিক ভিত্তিক",
            propertyType = "office",
            tenantType = "office",
            bedrooms = 1,
            bathrooms = 1,
            sizeSqft = 450,
            floorLabel = "2nd Floor",
            rentAmount = 11500,
            advanceAmount = 5000,
            minMonths = 1,
            availableFrom = LocalDate.now().toString(),
            areaName = "Bazar Square",
            address = "2nd Floor, City Center, Bazar Square",
            location = LatLng(23.8098, 90.4152),
            descriptionEn = "Move-in ready 6-desk private office cabin. Rent month-by-month with 0% platform fee, high-speed Wi-Fi, meeting lounge & IPS backup.",
            descriptionBn = "৬ সিটের প্রাইভেট অফিস কেবিন। কোনো প্ল্যাটফর্ম ফি ছাড়াই প্রতি মাসে ভাড়া নেওয়া যাবে।",
            amenities = listOf("Wi-Fi", "AC Ready", "Generator", "CCTV"),
            emoji = "💻",
            accentColor = Color(0xFF00873A),
            allowMonthlyBooking = true
        ),
        PlatformRentListing(
            id = "rent_shop_bazar",
            ownerId = "owner_4",
            ownerName = "Karim Market Trust",
            ownerPhone = "+8801614004455",
            titleEn = "Prime Ground-Floor Commercial Shop · Bazar",
            titleBn = "বাজার মোড়ে গ্রাউন্ড-ফ্লোর বাণিজ্যিক দোকান",
            propertyType = "shop",
            tenantType = "office",
            bedrooms = 1,
            bathrooms = 1,
            sizeSqft = 380,
            floorLabel = "Ground Floor",
            rentAmount = 18000,
            advanceAmount = 20000,
            minMonths = 6,
            availableFrom = LocalDate.now().toString(),
            areaName = "Bazar Square",
            address = "Shop 4, Karim Market Main Gate",
            location = LatLng(23.8082, 90.4135),
            descriptionEn = "High-footfall corner showroom with heavy steel shutter, tiled floor, and 3-phase power line.",
            descriptionBn = "ব্যস্ত কর্নার পজিশনে টাইলস করা শোরুম/দোকান, থ্রি-ফেজ বিদ্যুৎ ও সিসিটিভি সহ।",
            amenities = listOf("CCTV", "24/7 Guard", "Parking"),
            emoji = "🏪",
            accentColor = Color(0xFF111111),
            allowMonthlyBooking = true
        ),
        PlatformRentListing(
            id = "rent_house_shanti",
            ownerId = "owner_5",
            ownerName = "Mrs. Salma Begum",
            ownerPhone = "+8801715005566",
            titleEn = "Sunny 2-Bed House Portion · Shanti Nagar",
            titleBn = "নিরিবিলি ২ বেডের বাড়ির অংশ · শান্তি নগর",
            propertyType = "house",
            tenantType = "family",
            bedrooms = 2,
            bathrooms = 2,
            sizeSqft = 1050,
            floorLabel = "1st Floor",
            rentAmount = 16000,
            advanceAmount = 16000,
            minMonths = 6,
            availableFrom = LocalDate.now().toString(),
            areaName = "Shanti Nagar",
            address = "House 9, Lane 2, Shanti Nagar",
            location = LatLng(23.8160, 90.4085),
            descriptionEn = "Independent floor in a quiet family house with rooftop garden access, bike garage, and clean water.",
            descriptionBn = "নিরিবিলি পারিবারিক পরিবেশে সম্পূর্ণ আলাদা তলা, ছাদ ব্যবহারের সুযোগ ও গ্যারেজ সহ।",
            amenities = listOf("Parking", "Gas", "24/7 Guard"),
            emoji = "🏠",
            accentColor = Color(0xFF436743),
            allowMonthlyBooking = true
        ),
        PlatformRentListing(
            id = "rent_room_uni",
            ownerId = "owner_6",
            ownerName = "Green View Mess & Rooms",
            ownerPhone = "+8801816006677",
            titleEn = "Clean Single / Bachelor Room · Monthly Basis",
            titleBn = "ব্যাচেলর / ছাত্রের সিঙ্গেল রুম · মাসিক ভাড়া",
            propertyType = "room",
            tenantType = "bachelor",
            bedrooms = 1,
            bathrooms = 1,
            sizeSqft = 220,
            floorLabel = "2nd Floor",
            rentAmount = 5500,
            advanceAmount = 3000,
            minMonths = 1,
            availableFrom = LocalDate.now().toString(),
            areaName = "University Gate",
            address = "House 27, University Gate Road",
            location = LatLng(23.8065, 90.4165),
            descriptionEn = "Attached bathroom, study table, fiber Wi-Fi, and 24-hour water. Flexible month-to-month booking with ৳0 platform fee.",
            descriptionBn = "অ্যাটাচড বাথরুম, পড়ার টেবিল ও ওয়াই-ফাই সহ সিঙ্গেল রুম। কোনো প্ল্যাটফর্ম ফি নেই।",
            amenities = listOf("Wi-Fi", "Generator", "24/7 Guard"),
            emoji = "🛏️",
            accentColor = Color(0xFF006B2C),
            allowMonthlyBooking = true
        ),
    )
}

object RentStore {
    private const val PREFS = "jsp_rent_pro_prefs"
    private const val KEY_LISTINGS = "custom_listings_json"
    private const val KEY_BOOKINGS = "monthly_bookings_json"

    private var prefs: android.content.SharedPreferences? = null
    val customListings = mutableStateListOf<PlatformRentListing>()
    val bookings = mutableStateListOf<MonthlyRentBooking>()

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p

        runCatching {
            val lArr = JSONArray(p.getString(KEY_LISTINGS, "[]") ?: "[]")
            customListings.clear()
            for (i in 0 until lArr.length()) {
                parseListing(lArr.getJSONObject(i))?.let { customListings.add(it) }
            }
        }
        runCatching {
            val bArr = JSONArray(p.getString(KEY_BOOKINGS, "[]") ?: "[]")
            bookings.clear()
            for (i in 0 until bArr.length()) {
                parseBooking(bArr.getJSONObject(i))?.let { bookings.add(it) }
            }
        }
    }

    fun allLocalListings(): List<PlatformRentListing> = customListings + RentCatalog.featuredListings

    fun listingById(id: String): PlatformRentListing? = allLocalListings().firstOrNull { it.id == id }

    fun bookingById(id: String): MonthlyRentBooking? = bookings.firstOrNull { it.id == id }

    fun addOwnerListing(
        ownerId: String,
        ownerName: String,
        ownerPhone: String,
        title: String,
        propertyType: String,
        tenantType: String,
        bedrooms: Int,
        bathrooms: Int,
        sizeSqft: Int?,
        floorLabel: String,
        rentAmount: Int,
        advanceAmount: Int,
        minMonths: Int,
        availableFrom: String,
        areaName: String,
        address: String,
        location: LatLng,
        description: String,
        amenities: List<String>,
        allowMonthlyBooking: Boolean,
        photoUrls: List<String>,
    ): PlatformRentListing {
        val emoji = RentCatalog.propertyTypeChips.firstOrNull { it.id == propertyType }?.emoji ?: "🏢"
        val color = when (propertyType) {
            "office" -> Color(0xFF082B0E)
            "shop" -> Color(0xFF00873A)
            "house" -> Color(0xFF111111)
            "room" -> Color(0xFF436743)
            else -> Color(0xFF006B2C)
        }
        val item = PlatformRentListing(
            id = "rent_local_${UUID.randomUUID().toString().take(8)}",
            ownerId = ownerId,
            ownerName = ownerName,
            ownerPhone = ownerPhone,
            titleEn = title,
            titleBn = title,
            propertyType = propertyType,
            tenantType = tenantType,
            bedrooms = bedrooms,
            bathrooms = bathrooms,
            sizeSqft = sizeSqft,
            floorLabel = floorLabel.ifBlank { "1st Floor" },
            rentAmount = rentAmount,
            advanceAmount = advanceAmount,
            minMonths = minMonths.coerceAtLeast(1),
            availableFrom = availableFrom,
            areaName = areaName.ifBlank { "Town Center" },
            address = address,
            location = location,
            descriptionEn = description,
            descriptionBn = description,
            amenities = amenities,
            emoji = emoji,
            accentColor = color,
            allowMonthlyBooking = allowMonthlyBooking,
            status = "approved",
            isLocal = true,
            photoUrls = photoUrls
        )
        customListings.add(0, item)
        persistListings()
        return item
    }

    fun bookMonthlyRent(
        listingId: String,
        listingTitle: String,
        propertyType: String,
        ownerName: String,
        ownerPhone: String,
        areaName: String,
        address: String,
        location: LatLng,
        startMonth: String,
        months: Int,
        monthlyRent: Int,
        advanceAmount: Int,
        selectedExtras: List<String>,
        note: String,
    ): MonthlyRentBooking {
        val code = "JSP-R${1000 + (bookings.size * 19 + (System.currentTimeMillis() % 899)).toInt()}"
        val firstPay = monthlyRent + advanceAmount // 0% platform fee!
        val totalContract = monthlyRent * months + advanceAmount
        val b = MonthlyRentBooking(
            id = UUID.randomUUID().toString(),
            code = code,
            listingId = listingId,
            listingTitle = listingTitle,
            propertyType = propertyType,
            ownerName = ownerName,
            ownerPhone = ownerPhone,
            areaName = areaName,
            address = address,
            location = location,
            startMonth = startMonth.trim().ifBlank { LocalDate.now().toString() },
            months = months.coerceAtLeast(1),
            monthlyRent = monthlyRent,
            advanceAmount = advanceAmount,
            platformFee = 0,
            firstPaymentTotal = firstPay,
            contractTotal = totalContract,
            selectedExtras = selectedExtras,
            note = note.trim(),
            status = "requested",
            createdAt = Instant.now().toString()
        )
        bookings.add(0, b)
        persistBookings()
        AppEventHub.emitBanner(
            emoji = "🏢",
            title = "Monthly Rent Requested (${b.code})",
            subtitle = "${b.listingTitle} · ৳0 Platform Fee",
            targetRoute = "rent/booking/${b.id}"
        )
        return b
    }

    fun advanceBookingStatus(bookingId: String) {
        val idx = bookings.indexOfFirst { it.id == bookingId }
        if (idx < 0) return
        val cur = bookings[idx]
        val next = when (cur.status) {
            "requested" -> "owner_approved"
            "owner_approved" -> "agreement_ready"
            "agreement_ready" -> "active_lease"
            else -> "active_lease"
        }
        bookings[idx] = cur.copy(status = next)
        persistBookings()
    }

    private fun persistListings() {
        val arr = JSONArray()
        customListings.take(30).forEach { l ->
            arr.put(
                JSONObject()
                    .put("id", l.id)
                    .put("owner_id", l.ownerId)
                    .put("owner_name", l.ownerName)
                    .put("owner_phone", l.ownerPhone)
                    .put("title", l.titleEn)
                    .put("property_type", l.propertyType)
                    .put("tenant_type", l.tenantType)
                    .put("bedrooms", l.bedrooms)
                    .put("bathrooms", l.bathrooms)
                    .put("size_sqft", l.sizeSqft ?: JSONObject.NULL)
                    .put("floor", l.floorLabel)
                    .put("rent_amount", l.rentAmount)
                    .put("advance_amount", l.advanceAmount)
                    .put("min_months", l.minMonths)
                    .put("available_from", l.availableFrom)
                    .put("area_name", l.areaName)
                    .put("address", l.address)
                    .put("lat", l.location.lat)
                    .put("lng", l.location.lng)
                    .put("description", l.descriptionEn)
                    .put("amenities", JSONArray(l.amenities))
                    .put("allow_monthly", l.allowMonthlyBooking)
                    .put("photos", JSONArray(l.photoUrls))
            )
        }
        prefs?.edit()?.putString(KEY_LISTINGS, arr.toString())?.apply()
    }

    private fun parseListing(o: JSONObject): PlatformRentListing? {
        val id = o.optString("id").takeIf { it.isNotBlank() } ?: return null
        val pt = o.optString("property_type", "flat")
        val emoji = RentCatalog.propertyTypeChips.firstOrNull { it.id == pt }?.emoji ?: "🏢"
        val color = when (pt) {
            "office" -> Color(0xFF082B0E)
            "shop" -> Color(0xFF00873A)
            "house" -> Color(0xFF111111)
            "room" -> Color(0xFF436743)
            else -> Color(0xFF006B2C)
        }
        return PlatformRentListing(
            id = id,
            ownerId = o.optString("owner_id"),
            ownerName = o.optString("owner_name", "Owner"),
            ownerPhone = o.optString("owner_phone", ""),
            titleEn = o.optString("title"),
            titleBn = o.optString("title"),
            propertyType = pt,
            tenantType = o.optString("tenant_type", "any"),
            bedrooms = o.optInt("bedrooms", 1),
            bathrooms = o.optInt("bathrooms", 1),
            sizeSqft = if (o.has("size_sqft") && !o.isNull("size_sqft")) o.optInt("size_sqft") else null,
            floorLabel = o.optString("floor", "1st Floor"),
            rentAmount = o.optInt("rent_amount", 10000),
            advanceAmount = o.optInt("advance_amount", 0),
            minMonths = o.optInt("min_months", 1),
            availableFrom = o.optString("available_from", LocalDate.now().toString()),
            areaName = o.optString("area_name", "Town"),
            address = o.optString("address"),
            location = LatLng(o.optDouble("lat", DEFAULT_DHAKA.lat), o.optDouble("lng", DEFAULT_DHAKA.lng)),
            descriptionEn = o.optString("description"),
            descriptionBn = o.optString("description"),
            amenities = o.optJSONArray("amenities").toStringList(),
            emoji = emoji,
            accentColor = color,
            allowMonthlyBooking = o.optBoolean("allow_monthly", true),
            photoUrls = o.optJSONArray("photos").toStringList()
        )
    }

    private fun persistBookings() {
        val arr = JSONArray()
        bookings.take(30).forEach { b ->
            arr.put(
                JSONObject()
                    .put("id", b.id)
                    .put("code", b.code)
                    .put("listing_id", b.listingId)
                    .put("listing_title", b.listingTitle)
                    .put("property_type", b.propertyType)
                    .put("owner_name", b.ownerName)
                    .put("owner_phone", b.ownerPhone)
                    .put("area_name", b.areaName)
                    .put("address", b.address)
                    .put("lat", b.location.lat)
                    .put("lng", b.location.lng)
                    .put("start_month", b.startMonth)
                    .put("months", b.months)
                    .put("monthly_rent", b.monthlyRent)
                    .put("advance_amount", b.advanceAmount)
                    .put("first_total", b.firstPaymentTotal)
                    .put("contract_total", b.contractTotal)
                    .put("extras", JSONArray(b.selectedExtras))
                    .put("note", b.note)
                    .put("status", b.status)
                    .put("created_at", b.createdAt)
            )
        }
        prefs?.edit()?.putString(KEY_BOOKINGS, arr.toString())?.apply()
    }

    private fun parseBooking(o: JSONObject): MonthlyRentBooking? {
        val id = o.optString("id").takeIf { it.isNotBlank() } ?: return null
        return MonthlyRentBooking(
            id = id,
            code = o.optString("code"),
            listingId = o.optString("listing_id"),
            listingTitle = o.optString("listing_title"),
            propertyType = o.optString("property_type", "flat"),
            ownerName = o.optString("owner_name"),
            ownerPhone = o.optString("owner_phone"),
            areaName = o.optString("area_name"),
            address = o.optString("address"),
            location = LatLng(o.optDouble("lat", DEFAULT_DHAKA.lat), o.optDouble("lng", DEFAULT_DHAKA.lng)),
            startMonth = o.optString("start_month"),
            months = o.optInt("months", 1),
            monthlyRent = o.optInt("monthly_rent", 0),
            advanceAmount = o.optInt("advance_amount", 0),
            platformFee = 0,
            firstPaymentTotal = o.optInt("first_total", 0),
            contractTotal = o.optInt("contract_total", 0),
            selectedExtras = o.optJSONArray("extras").toStringList(),
            note = o.optString("note"),
            status = o.optString("status", "requested"),
            createdAt = o.optString("created_at")
        )
    }
}
