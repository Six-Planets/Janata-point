package com.janata.servicepoint.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.janata.servicepoint.ui.theme.I18nState
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.UUID

enum class DeliveryKind { FOOD, GROCERY }

data class CuisineChip(
    val id: String,
    val emoji: String,
    val labelEn: String,
    val labelBn: String,
) {
    fun label(i18n: I18nState): String = i18n.t(labelEn, labelBn)
}

data class DeliveryMenuItem(
    val id: String,
    val vendorId: String,
    val emoji: String,
    val nameEn: String,
    val nameBn: String,
    val descEn: String,
    val descBn: String,
    val price: Int,
    val originalPrice: Int? = null,
    val unitEn: String = "1 serving",
    val unitBn: String = "১ জন",
    val categoryTag: String,
    val isPopular: Boolean = false,
) {
    fun name(i18n: I18nState): String = i18n.t(nameEn, nameBn)
    fun desc(i18n: I18nState): String = i18n.t(descEn, descBn)
    fun unit(i18n: I18nState): String = i18n.t(unitEn, unitBn)
}

data class DeliveryVendor(
    val id: String,
    val kind: DeliveryKind,
    val nameEn: String,
    val nameBn: String,
    val taglineEn: String,
    val taglineBn: String,
    val emoji: String,
    val accentColor: Color,
    val rating: Double,
    val ratingCount: Int,
    val etaMin: Int,
    val etaMax: Int,
    val deliveryFee: Int,
    val minOrder: Int,
    val promoBadgeEn: String? = null,
    val promoBadgeBn: String? = null,
    val supportsPickup: Boolean = true,
    val cuisines: List<String> = emptyList(),
    val location: LatLng = DEFAULT_DHAKA,
    val items: List<DeliveryMenuItem> = emptyList(),
) {
    fun name(i18n: I18nState): String = i18n.t(nameEn, nameBn)
    fun tagline(i18n: I18nState): String = i18n.t(taglineEn, taglineBn)
    fun promoBadge(i18n: I18nState): String? =
        if (promoBadgeEn != null && promoBadgeBn != null) i18n.t(promoBadgeEn, promoBadgeBn) else null
}

data class CartLine(
    val vendorId: String,
    val item: DeliveryMenuItem,
    val qty: Int,
)

data class DeliveryOrder(
    val id: String,
    val code: String,
    val kind: DeliveryKind,
    val vendorId: String,
    val vendorName: String,
    val vendorLocation: LatLng,
    val items: List<CartLine>,
    val subtotal: Int,
    val deliveryFee: Int,
    val discount: Int,
    val total: Int,
    val voucherCode: String?,
    val address: String,
    val customerLocation: LatLng,
    val note: String,
    val status: String, // "placed" | "preparing" | "on_the_way" | "delivered"
    val createdAt: String,
)

object DeliveryCatalog {
    val foodCuisines = listOf(
        CuisineChip("biryani", "🍛", "Biryani", "বিরিয়ানি"),
        CuisineChip("khichuri", "🍲", "Khichuri", "খিচুড়ি"),
        CuisineChip("pasta", "🍝", "Pasta", "পাস্তা"),
        CuisineChip("chicken", "🍗", "Chicken", "চিকেন"),
        CuisineChip("burgers", "🍔", "Burgers", "বার্গার"),
        CuisineChip("pizza", "🍕", "Pizza", "পিৎজা"),
        CuisineChip("soups", "🥣", "Soups", "স্যুপ"),
        CuisineChip("snacks", "🫖", "Tea & Snacks", "চা ও নাস্তা"),
    )

    val groceryAisles = listOf(
        CuisineChip("vegetables", "🥬", "Vegetables", "শাকসবজি"),
        CuisineChip("fruits", "🍌", "Fruits", "ফলমূল"),
        CuisineChip("rice_dal", "🌾", "Rice & Dal", "চাল ও ডাল"),
        CuisineChip("dairy", "🥛", "Dairy & Eggs", "দুধ ও ডিম"),
        CuisineChip("oil_spices", "🧂", "Oil & Spices", "তেল ও মশলা"),
        CuisineChip("snacks_drinks", "🧃", "Snacks & Drinks", "স্ন্যাকস ও পানীয়"),
        CuisineChip("household", "🧴", "Household", "গৃহস্থালি"),
    )

    val foodVendors: List<DeliveryVendor> = listOf(
        DeliveryVendor(
            id = "fv_kacchi",
            kind = DeliveryKind.FOOD,
            nameEn = "Kacchi & Biryani House",
            nameBn = "কাচ্চি ও বিরিয়ানি হাউস",
            taglineEn = "Authentic mutton kacchi, tehari & borhani",
            taglineBn = "খাঁটি খাসির কাচ্চি, তেহারি ও বোরহানি",
            emoji = "🍛",
            accentColor = Color(0xFF006B2C),
            rating = 4.8,
            ratingCount = 620,
            etaMin = 25,
            etaMax = 35,
            deliveryFee = 25,
            minOrder = 150,
            promoBadgeEn = "Tk. 160 off",
            promoBadgeBn = "৳১৬০ ছাড়",
            supportsPickup = true,
            cuisines = listOf("biryani", "khichuri", "chicken"),
            location = LatLng(23.8142, 90.4158),
            items = listOf(
                DeliveryMenuItem("fk1", "fv_kacchi", "🍛", "Basmati Mutton Kacchi (Full)", "বাসমতি খাসির কাচ্চি (ফুল)", "Slow-cooked tender mutton with saffron rice & aloo", "জাফরানি বাসমতি চালে নরম খাসির কাচ্চি", 340, 420, "1 box", "১ বক্স", "biryani", true),
                DeliveryMenuItem("fk2", "fv_kacchi", "🍗", "Shahi Chicken Roast Polao", "শাহী চিকেন রোস্ট পোলাও", "Aromatic chinigura polao with spiced roast leg", "সুগন্ধি চিনিগুঁড়া পোলাও ও শাহী রোস্ট", 250, 290, "1 box", "১ বক্স", "biryani", true),
                DeliveryMenuItem("fk3", "fv_kacchi", "🍲", "Beef Bhuna Khichuri", "গরুর ভুনা খিচুড়ি", "Classic rainy-day bhuna khichuri with beef & egg", "গরুর মাংস ও ডিম সহ ভুনা খিচুড়ি", 230, null, "1 box", "১ বক্স", "khichuri"),
                DeliveryMenuItem("fk4", "fv_kacchi", "🥛", "Special Mint Borhani (500ml)", "স্পেশাল বোরহানি (৫০০ মিলি)", "Chilled spiced yogurt drink", "ঠান্ডা ও সুস্বাদু বোরহানি", 80, null, "500 ml", "৫০০ মিলি", "snacks"),
            )
        ),
        DeliveryVendor(
            id = "fv_shonar",
            kind = DeliveryKind.FOOD,
            nameEn = "Shonar Bangla Kitchen",
            nameBn = "সোনার বাংলা কিচেন",
            taglineEn = "Homestyle Bengali meals, khichuri & fish curry",
            taglineBn = "ঘরোয়া বাঙালি খাবার, খিচুড়ি ও মাছ ভুনা",
            emoji = "🍲",
            accentColor = Color(0xFF082B0E),
            rating = 4.7,
            ratingCount = 410,
            etaMin = 20,
            etaMax = 30,
            deliveryFee = 20,
            minOrder = 120,
            promoBadgeEn = "25% OFF",
            promoBadgeBn = "২৫% ছাড়",
            supportsPickup = true,
            cuisines = listOf("khichuri", "biryani", "chicken", "soups"),
            location = LatLng(23.8085, 90.4095),
            items = listOf(
                DeliveryMenuItem("fs1", "fv_shonar", "🍲", "Ilish Khichuri Platter", "ইলিশ খিচুড়ি প্ল্যাটার", "Moong dal khichuri with crispy fried Hilsa & begun bhaja", "মুগ ডালের খিচুড়ি, ভাজা ইলিশ ও বেগুন ভাজা", 320, 380, "1 platter", "১ প্ল্যাটার", "khichuri", true),
                DeliveryMenuItem("fs2", "fv_shonar", "🍛", "Beef Tehari (Old Dhaka)", "পুরান ঢাকার গরুর তেহারি", "Mustard oil spiced beef tehari with salad", "সরিষার তেলে রান্না খাঁটি তেহারি", 190, null, "1 plate", "১ প্লেট", "biryani", true),
                DeliveryMenuItem("fs3", "fv_shonar", "🥣", "Deshi Chicken Clear Soup", "দেশি চিকেন ক্লিয়ার স্যুপ", "Warm ginger-garlic chicken soup with toast", "আদা-রসুনের গরম দেশি চিকেন স্যুপ", 140, null, "1 bowl", "১ বাটি", "soups"),
                DeliveryMenuItem("fs4", "fv_shonar", "🍗", "Spicy Deshi Chicken Curry + Rice", "ঝাল মুরগির মাংস ও ভাত", "Steamed miniket rice, chicken curry & dal", "মিনিকেট ভাত, মুরগির ঝাল ও পাতলা ডাল", 175, 210, "1 meal", "১ মিল", "chicken"),
            )
        ),
        DeliveryVendor(
            id = "fv_burger",
            kind = DeliveryKind.FOOD,
            nameEn = "Town Burger & Pizza",
            nameBn = "টাউন বার্গার ও পিৎজা",
            taglineEn = "Wood-fired pizzas, smash burgers & crispy chicken",
            taglineBn = "উড-ফায়ার্ড পিৎজা, স্ম্যাশ বার্গার ও ফ্রাইড চিকেন",
            emoji = "🍕",
            accentColor = Color(0xFF00873A),
            rating = 4.6,
            ratingCount = 530,
            etaMin = 20,
            etaMax = 30,
            deliveryFee = 25,
            minOrder = 150,
            promoBadgeEn = "Tk. 160 off",
            promoBadgeBn = "৳১৬০ ছাড়",
            supportsPickup = true,
            cuisines = listOf("pizza", "burgers", "chicken"),
            location = LatLng(23.8165, 90.4112),
            items = listOf(
                DeliveryMenuItem("fb1", "fv_burger", "🍕", "BBQ Chicken Cheese Pizza (10\")", "বিবিকিউ চিকেন চিজ পিৎজা (১০\")", "Loaded mozzarella, smoky BBQ chicken & jalapeno", "ভরপুর মোজারেলা চিজ ও স্মোকি বিবিকিউ চিকেন", 460, 620, "10 inch", "১০ ইঞ্চি", "pizza", true),
                DeliveryMenuItem("fb2", "fv_burger", "🍔", "Double Smash Beef Burger", "ডাবল স্ম্যাশ বিফ বার্গার", "Two seared patties, cheddar cheese & house sauce", "ডাবল বিফ প্যাটি, চিজ ও স্পেশাল সস", 270, 320, "1 burger", "১ টি", "burgers", true),
                DeliveryMenuItem("fb3", "fv_burger", "🍗", "Crispy Fried Chicken (4 pcs)", "ক্রিস্পি ফ্রাইড চিকেন (৪ পিস)", "Golden crunchy chicken with garlic mayo & fries", "মচমচে ফ্রাইড চিকেন ও ফ্রেঞ্চ ফ্রাই", 340, null, "4 pcs", "৪ পিস", "chicken"),
                DeliveryMenuItem("fb4", "fv_burger", "🍔", "Crispy Chicken Zinger", "ক্রিস্পি চিকেন জিঙ্গার", "Spicy breaded chicken fillet in toasted brioche bun", "স্পাইসি চিকেন ফিলে বার্গার", 195, null, "1 burger", "১ টি", "burgers"),
            )
        ),
        DeliveryVendor(
            id = "fv_grill",
            kind = DeliveryKind.FOOD,
            nameEn = "Dhaka Grill & Kebab",
            nameBn = "ঢাকা গ্রিল ও কাবাব",
            taglineEn = "Charcoal chicken grill, butter naan & soup",
            taglineBn = "কয়লার চিকেন গ্রিল, বাটার নান ও থাই স্যুপ",
            emoji = "🍗",
            accentColor = Color(0xFF111111),
            rating = 4.7,
            ratingCount = 340,
            etaMin = 25,
            etaMax = 35,
            deliveryFee = 20,
            minOrder = 140,
            promoBadgeEn = "Free Delivery",
            promoBadgeBn = "ফ্রি ডেলিভারি",
            supportsPickup = true,
            cuisines = listOf("chicken", "soups", "snacks"),
            location = LatLng(23.8058, 90.4170),
            items = listOf(
                DeliveryMenuItem("fg1", "fv_grill", "🍗", "Quarter Charcoal Grill + 2 Naan", "কোয়ার্টার গ্রিল ও ২টি নান", "Smoky tandoori grill chicken with garlic butter naan", "তন্দুরি গ্রিল চিকেন ও গার্লিক বাটার নান", 210, 250, "1 combo", "১ কম্বো", "chicken", true),
                DeliveryMenuItem("fg2", "fv_grill", "🥣", "Special Thai Thick Soup", "স্পেশাল থাই থিক স্যুপ", "Rich prawn & chicken Thai soup with crispy wontons", "চিংড়ি ও চিকেন থাই স্যুপ সাথে অন্থন", 180, null, "1 bowl", "১ বাটি", "soups", true),
                DeliveryMenuItem("fg3", "fv_grill", "🍢", "Chicken Reshmi Kebab (6 pcs)", "চিকেন রেশমি কাবাব (৬ পিস)", "Creamy skewered chicken kebabs with mint chutney", "নরম ও জুসি রেশমি কাবাব", 260, null, "6 pcs", "৬ পিস", "chicken"),
                DeliveryMenuItem("fg4", "fv_grill", "🫓", "Beef Chaap + Luchi (4 pcs)", "গরুর চাপ ও ৪টি লুচি", "Tender spiced beef chaap with puffy luchi", "মশলাদার গরুর চাপ ও লুচি", 220, null, "1 plate", "১ প্লেট", "snacks"),
            )
        ),
        DeliveryVendor(
            id = "fv_pasta",
            kind = DeliveryKind.FOOD,
            nameEn = "Pasta & Noodle Craft",
            nameBn = "পাস্তা ও নুডলস ক্রাফট",
            taglineEn = "Oven-baked cheese pasta, chowmein & ramen",
            taglineBn = "ওভেন-বেকড চিজ পাস্তা, চাউমিন ও রামেন",
            emoji = "🍝",
            accentColor = Color(0xFF436743),
            rating = 4.6,
            ratingCount = 265,
            etaMin = 20,
            etaMax = 28,
            deliveryFee = 20,
            minOrder = 130,
            promoBadgeEn = "25% OFF",
            promoBadgeBn = "২৫% ছাড়",
            supportsPickup = false,
            cuisines = listOf("pasta", "soups", "chicken"),
            location = LatLng(23.8118, 90.4070),
            items = listOf(
                DeliveryMenuItem("fp1", "fv_pasta", "🍝", "Oven Baked Chicken Alfredo Pasta", "ওভেন বেকড চিকেন আলফ্রেডো পাস্তা", "Creamy white sauce penne baked with melted mozzarella", "ক্রিমি হোয়াইট সস ও মোজারেলা চিজ পাস্তা", 240, 290, "1 box", "১ বক্স", "pasta", true),
                DeliveryMenuItem("fp2", "fv_pasta", "🍜", "Spicy Korean Chicken Ramen", "স্পাইসি কোরিয়ান চিকেন রামেন", "Rich broth noodles with poached egg & grilled chicken", "সেদ্ধ ডিম ও গ্রিলড চিকেন রামেন", 260, null, "1 bowl", "১ বাটি", "soups", true),
                DeliveryMenuItem("fp3", "fv_pasta", "🍝", "Naga Chicken Baston Pasta", "নাগা চিকেন পাস্তা", "Fiery naga chili cream pasta for spice lovers", "ঝাল নাগা চিকেন ক্রিমি পাস্তা", 230, null, "1 box", "১ বক্স", "pasta"),
                DeliveryMenuItem("fp4", "fv_pasta", "🥣", "Cream of Mushroom Soup", "ক্রিম অব মাশরুম স্যুপ", "Velvety roasted mushroom soup with garlic bread", "মাশরুম স্যুপ ও গার্লিক ব্রেড", 160, null, "1 bowl", "১ বাটি", "soups"),
            )
        ),
        DeliveryVendor(
            id = "fv_adda",
            kind = DeliveryKind.FOOD,
            nameEn = "Adda Tea & Bakery",
            nameBn = "আড্ডা চা ও বেকারি",
            taglineEn = "Masala chai, singara, sandwiches & pastries",
            taglineBn = "মশলা চা, সিঙ্গাড়া, স্যান্ডউইচ ও পেস্ট্রি",
            emoji = "🫖",
            accentColor = Color(0xFF006B2C),
            rating = 4.9,
            ratingCount = 310,
            etaMin = 15,
            etaMax = 22,
            deliveryFee = 15,
            minOrder = 80,
            promoBadgeEn = "Up to -25%",
            promoBadgeBn = "২৫% পর্যন্ত ছাড়",
            supportsPickup = true,
            cuisines = listOf("snacks", "burgers", "soups"),
            location = LatLng(23.8099, 90.4138),
            items = listOf(
                DeliveryMenuItem("fa1", "fv_adda", "🫖", "Malai Masala Chai Flask (4 cups)", "মালাই মশলা চা ফ্লাস্ক (৪ কাপ)", "Hot cardamom & thick malai milk tea flask", "এলাচ ও ঘন মালাইয়ের গরম চা ফ্লাস্ক", 140, 170, "4 cups", "৪ কাপ", "snacks", true),
                DeliveryMenuItem("fa2", "fv_adda", "🥟", "Crispy Kolija Singara & Samosa Box", "কলিজা সিঙ্গাড়া ও সমুচা বক্স", "6 hot flaky singara & chicken samosas with tamarind dip", "৬টি গরম সিঙ্গাড়া ও সমুচা", 110, null, "6 pcs", "৬ পিস", "snacks", true),
                DeliveryMenuItem("fa3", "fv_adda", "🥪", "Grilled Club Sandwich", "গ্রিলড ক্লাব স্যান্ডউইচ", "Triple-layer chicken, egg & cheese club with coleslaw", "চিকেন, ডিম ও চিজ ক্লাব স্যান্ডউইচ", 165, null, "4 slices", "৪ স্লাইস", "burgers"),
                DeliveryMenuItem("fa4", "fv_adda", "🍰", "Chocolate Fudge Pastry (2 pcs)", "চকলেট ফাজ পেস্ট্রি (২ পিস)", "Rich dark chocolate layered cake slices", "ডার্ক চকলেট পেস্ট্রি", 150, null, "2 pcs", "২ পিস", "snacks"),
            )
        ),
    )

    val groceryVendors: List<DeliveryVendor> = listOf(
        DeliveryVendor(
            id = "gv_mart",
            kind = DeliveryKind.GROCERY,
            nameEn = "JanataMart Express",
            nameBn = "জনতামার্ট এক্সপ্রেস",
            taglineEn = "15-min town essentials: rice, oil, eggs, milk & snacks",
            taglineBn = "১৫ মিনিটে নিত্যপণ্য: চাল, তেল, ডিম, দুধ ও স্ন্যাকস",
            emoji = "🛒",
            accentColor = Color(0xFF082B0E),
            rating = 4.9,
            ratingCount = 890,
            etaMin = 15,
            etaMax = 22,
            deliveryFee = 15,
            minOrder = 100,
            promoBadgeEn = "Up to 50% off",
            promoBadgeBn = "৫০% পর্যন্ত ছাড়",
            supportsPickup = true,
            cuisines = listOf("rice_dal", "dairy", "oil_spices", "snacks_drinks", "household"),
            location = LatLng(23.8110, 90.4130),
            items = listOf(
                DeliveryMenuItem("gm1", "gv_mart", "🌾", "Miniket Premium Rice (5 kg)", "মিনিকেট প্রিমিয়াম চাল (৫ কেজি)", "Aged aromatic silky miniket rice", "বাছাইকৃত পরিষ্কার মিনিকেট চাল", 375, 410, "5 kg", "৫ কেজি", "rice_dal", true),
                DeliveryMenuItem("gm2", "gv_mart", "🥚", "Farm Fresh Brown Eggs (12 pcs)", "ফার্মের তাজা লাল ডিম (১ ডজন)", "Clean farm-checked grade A eggs", "তাজা ও বাছাইকৃত ডিম", 145, 165, "12 pcs", "১২ টি", "dairy", true),
                DeliveryMenuItem("gm3", "gv_mart", "🫙", "Fortified Soybean Oil (2 L)", "সয়াবিন তেল (২ লিটার)", "Pure vitamin-A enriched cooking oil bottle", "বিশুদ্ধ সয়াবিন তেল বোতল", 335, 360, "2 L", "২ লিটার", "oil_spices", true),
                DeliveryMenuItem("gm4", "gv_mart", "🥛", "Fresh Pasteurized Milk (1 L)", "পাস্তুরিত তাজা দুধ (১ লিটার)", "Chilled full-cream farm milk pouch", "ঠান্ডা ফুল-ক্রিম গরুর দুধ", 90, null, "1 L", "১ লিটার", "dairy", true),
                DeliveryMenuItem("gm5", "gv_mart", "🫘", "Deshi Red Masoor Dal (1 kg)", "দেশি মসুর ডাল (১ কেজি)", "Clean small-grain red lentils", "পরিষ্কার দেশি ছোট দানা মসুর ডাল", 145, null, "1 kg", "১ কেজি", "rice_dal"),
                DeliveryMenuItem("gm6", "gv_mart", "🧴", "Dishwash & Handwash Combo", "ডিশওয়াশ ও হ্যান্ডওয়াশ কম্বো", "Lemon dish liquid 500ml + liquid handwash", "লেমন ডিশওয়াশ ও হ্যান্ডওয়াশ", 190, 240, "2 pack", "২টি প্যাক", "household"),
            )
        ),
        DeliveryVendor(
            id = "gv_bazar",
            kind = DeliveryKind.GROCERY,
            nameEn = "Fresh Bazar Daily",
            nameBn = "ফ্রেশ বাজার ডেইলি",
            taglineEn = "Morning kacha bazar: fresh veggies, onions, potatoes & fish",
            taglineBn = "সকালের তাজা কাঁচাবাজার: সবজি, পেঁয়াজ, আলু ও ফল",
            emoji = "🥬",
            accentColor = Color(0xFF00873A),
            rating = 4.8,
            ratingCount = 540,
            etaMin = 20,
            etaMax = 30,
            deliveryFee = 15,
            minOrder = 100,
            promoBadgeEn = "Monthly Bazar",
            promoBadgeBn = "মাসিক বাজার ছাড়",
            supportsPickup = true,
            cuisines = listOf("vegetables", "fruits", "oil_spices"),
            location = LatLng(23.8091, 90.4150),
            items = listOf(
                DeliveryMenuItem("gb1", "gv_bazar", "🧅", "Deshi Onion (1 kg)", "দেশি পেঁয়াজ (১ কেজি)", "Dry crisp local red onions", "বাছাইকৃত শুকনো দেশি পেঁয়াজ", 95, 115, "1 kg", "১ কেজি", "vegetables", true),
                DeliveryMenuItem("gb2", "gv_bazar", "🥔", "Diamond Potato (2 kg)", "ডায়মন্ড আলু (২ কেজি)", "Clean medium cooking potatoes", "তাজা ডায়মন্ড আলু", 110, null, "2 kg", "২ কেজি", "vegetables", true),
                DeliveryMenuItem("gb3", "gv_bazar", "🍅", "Ripe Red Tomato (1 kg)", "পাকা লাল টমেটো (১ কেজি)", "Juicy farm-picked tomatoes", "টাটকা ও পাকা টমেটো", 75, 95, "1 kg", "১ কেজি", "vegetables"),
                DeliveryMenuItem("gb4", "gv_bazar", "🌶️", "Green Chili + Coriander Bundle", "কাঁচামরিচ ও ধনেপাতা", "250g green chili + fresh coriander bunch", "২৫০ গ্রাম কাঁচামরিচ ও টাটকা ধনেপাতা", 55, null, "1 bundle", "১ বান্ডিল", "vegetables"),
                DeliveryMenuItem("gb5", "gv_bazar", "🧄", "Garlic & Ginger Duo (500g)", "রসুন ও আদা প্যাক (৫০০ গ্রাম)", "250g garlic + 250g fresh ginger", "২৫০ গ্রাম রসুন + ২৫০ গ্রাম আদা", 130, null, "500 g", "৫০০ গ্রাম", "oil_spices"),
            )
        ),
        DeliveryVendor(
            id = "gv_kishan",
            kind = DeliveryKind.GROCERY,
            nameEn = "Kishan Organic Produce",
            nameBn = "কিষাণ অর্গানিক বাজার",
            taglineEn = "Farm-direct fruits, leafy greens & pure mustard oil",
            taglineBn = "খেত থেকে সরাসরি ফল, শাকসবজি ও খাঁটি সরিষার তেল",
            emoji = "🍌",
            accentColor = Color(0xFF111111),
            rating = 4.8,
            ratingCount = 290,
            etaMin = 25,
            etaMax = 35,
            deliveryFee = 20,
            minOrder = 120,
            promoBadgeEn = "Farm Fresh",
            promoBadgeBn = "খেতের টাটকা",
            supportsPickup = false,
            cuisines = listOf("fruits", "vegetables", "oil_spices"),
            location = LatLng(23.8152, 90.4088),
            items = listOf(
                DeliveryMenuItem("gk1", "gv_kishan", "🍌", "Sagor Banana (12 pcs)", "সাগর কলা (১ ডজন)", "Naturally ripened sweet bananas", "রাসায়নিকমুক্ত পাকা সাগর কলা", 110, null, "12 pcs", "১২ টি", "fruits", true),
                DeliveryMenuItem("gk2", "gv_kishan", "🍎", "Crisp Red Apples (1 kg)", "তাজা লাল আপেল (১ কেজি)", "Sweet juicy Gala apples", "মিষ্টি ও রসালো আপেল", 290, 330, "1 kg", "১ কেজি", "fruits"),
                DeliveryMenuItem("gk3", "gv_kishan", "🥬", "Lal Shak & Palong Shak (2 bunches)", "লাল শাক ও পালং শাক (২ আঁটি)", "Freshly harvested morning leafy greens", "সকালের টাটকা শাক", 50, null, "2 bunches", "২ আঁটি", "vegetables"),
                DeliveryMenuItem("gk4", "gv_kishan", "🌻", "Ghani Bhanga Mustard Oil (1 L)", "ঘানি ভাঙা খাঁটি সরিষার তেল (১ লিটার)", "Cold-pressed pure aromatic mustard oil", "খাঁটি দেশি সরিষার তেল", 310, null, "1 L", "১ লিটার", "oil_spices"),
            )
        ),
        DeliveryVendor(
            id = "gv_dairy",
            kind = DeliveryKind.GROCERY,
            nameEn = "Daily Dairy & Bakery",
            nameBn = "ডেইলি ডেইরি ও বেকারি",
            taglineEn = "Fresh bread, yogurt, butter & morning breakfast items",
            taglineBn = "টাটকা পাউরুটি, দই, মাখন ও সকালের নাস্তা",
            emoji = "🥛",
            accentColor = Color(0xFF436743),
            rating = 4.7,
            ratingCount = 340,
            etaMin = 15,
            etaMax = 25,
            deliveryFee = 15,
            minOrder = 90,
            promoBadgeEn = "Free Delivery",
            promoBadgeBn = "ফ্রি ডেলিভারি",
            supportsPickup = true,
            cuisines = listOf("dairy", "snacks_drinks"),
            location = LatLng(23.8129, 90.4162),
            items = listOf(
                DeliveryMenuItem("gd1", "gv_dairy", "🍞", "Soft Milk Bread Loaf (400g)", "নরম মিল্ক ব্রেড (৪০০ গ্রাম)", "Baked fresh every morning", "প্রতিদিন সকালে বেক করা পাউরুটি", 65, null, "1 loaf", "১ পাউন্ড", "dairy", true),
                DeliveryMenuItem("gd2", "gv_dairy", "🥣", "Bogra Sweet Mishti Doi (500g)", "বগুড়ার মিষ্টি দই (৫০০ গ্রাম)", "Rich clay-pot caramelized yogurt", "মাটির হাঁড়ির খাঁটি মিষ্টি দই", 180, 210, "500 g", "৫০০ গ্রাম", "dairy", true),
                DeliveryMenuItem("gd3", "gv_dairy", "🧈", "Salted Dairy Butter (200g)", "খাঁটি বাটার / মাখন (২০০ গ্রাম)", "Creamy spreadable breakfast butter", "নাস্তার জন্য ক্রিমি বাটার", 220, null, "200 g", "২০০ গ্রাম", "dairy"),
                DeliveryMenuItem("gd4", "gv_dairy", "🧃", "Mango Fruit Juice (1 L)", "আমের ফ্রুট জুস (১ লিটার)", "Chilled mango drink family pack", "ঠান্ডা আমের জুস", 110, null, "1 L", "১ লিটার", "snacks_drinks"),
            )
        ),
        DeliveryVendor(
            id = "gv_super",
            kind = DeliveryKind.GROCERY,
            nameEn = "Town Super Store",
            nameBn = "টাউন সুপার স্টোর",
            taglineEn = "Tea, sugar, biscuits, noodles, detergent & toiletries",
            taglineBn = "চা পাতা, চিনি, বিস্কুট, নুডলস ও গৃহস্থালি পণ্য",
            emoji = "🧴",
            accentColor = Color(0xFF006B2C),
            rating = 4.6,
            ratingCount = 215,
            etaMin = 20,
            etaMax = 30,
            deliveryFee = 20,
            minOrder = 100,
            promoBadgeEn = "Save 15%",
            promoBadgeBn = "১৫% সাশ্রয়",
            supportsPickup = true,
            cuisines = listOf("snacks_drinks", "household", "oil_spices", "rice_dal"),
            location = LatLng(23.8075, 90.4105),
            items = listOf(
                DeliveryMenuItem("gs1", "gv_super", "🍵", "Sylhet Gold Tea Leaf (400g)", "সিলেট গোল্ড চা পাতা (৪০০ গ্রাম)", "Strong aromatic CTC black tea", "সিলেটের খাঁটি চা পাতা", 195, 220, "400 g", "৪০০ গ্রাম", "snacks_drinks", true),
                DeliveryMenuItem("gs2", "gv_super", "🍜", "Masala Instant Noodles (8-Pack)", "মসলা নুডলস (৮ প্যাক)", "Family value pack with masala tastemaker", "ফ্যামিলি প্যাক মসলা নুডলস", 160, null, "8 packs", "৮ প্যাক", "snacks_drinks"),
                DeliveryMenuItem("gs3", "gv_super", "🧺", "Washing Powder (1 kg)", "ওয়াশিং পাউডার (১ কেজি)", "Stain-fighter laundry detergent", "কাপড় ধোয়ার ডিটারজেন্ট", 140, 165, "1 kg", "১ কেজি", "household"),
                DeliveryMenuItem("gs4", "gv_super", "🧂", "Iodized Salt + Turmeric + Chili Pack", "লবণ, হলুদ ও মরিচ গুঁড়া প্যাক", "1kg salt + 200g turmeric + 200g chili powder", "রান্নার বেসিক মশলা প্যাক", 185, null, "3 items", "৩টি প্যাক", "oil_spices"),
            )
        ),
    )

    val allVendors: List<DeliveryVendor> = foodVendors + groceryVendors

    fun vendorById(id: String): DeliveryVendor? = allVendors.firstOrNull { it.id == id }
}

object DeliveryStore {
    private const val PREFS = "jsp_delivery_prefs"
    private const val KEY_ORDERS = "orders_json"
    private const val KEY_FAVS = "favorites_json"
    private const val KEY_ADDR = "delivery_address"
    private const val KEY_LAT = "delivery_lat"
    private const val KEY_LNG = "delivery_lng"

    private var prefs: android.content.SharedPreferences? = null

    val cart = mutableStateListOf<CartLine>()
    val orders = mutableStateListOf<DeliveryOrder>()
    val favoriteVendorIds = mutableStateListOf<String>()

    var appliedVoucher by mutableStateOf<String?>(null)
        private set

    var selectedAddress by mutableStateOf("33 Road No. 2, College Para")
        private set

    var selectedLocation by mutableStateOf(DEFAULT_DHAKA)
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        selectedAddress = p.getString(KEY_ADDR, "33 Road No. 2, College Para") ?: "33 Road No. 2, College Para"
        val lat = p.getFloat(KEY_LAT, DEFAULT_DHAKA.lat.toFloat()).toDouble()
        val lng = p.getFloat(KEY_LNG, DEFAULT_DHAKA.lng.toFloat()).toDouble()
        selectedLocation = LatLng(lat, lng)

        // Load favorites
        runCatching {
            val fArr = JSONArray(p.getString(KEY_FAVS, "[]") ?: "[]")
            favoriteVendorIds.clear()
            for (i in 0 until fArr.length()) favoriteVendorIds.add(fArr.optString(i))
        }

        // Load orders
        runCatching {
            val oArr = JSONArray(p.getString(KEY_ORDERS, "[]") ?: "[]")
            orders.clear()
            for (i in 0 until oArr.length()) {
                parseOrder(oArr.getJSONObject(i))?.let { orders.add(it) }
            }
        }
    }

    fun updateAddress(address: String, location: LatLng) {
        selectedAddress = address.trim().ifBlank { selectedAddress }
        selectedLocation = location
        prefs?.edit()
            ?.putString(KEY_ADDR, selectedAddress)
            ?.putFloat(KEY_LAT, location.lat.toFloat())
            ?.putFloat(KEY_LNG, location.lng.toFloat())
            ?.apply()
    }

    fun toggleFavorite(vendorId: String) {
        if (vendorId in favoriteVendorIds) favoriteVendorIds.remove(vendorId)
        else favoriteVendorIds.add(vendorId)
        val arr = JSONArray(favoriteVendorIds.toList())
        prefs?.edit()?.putString(KEY_FAVS, arr.toString())?.apply()
    }

    fun isFavorite(vendorId: String): Boolean = vendorId in favoriteVendorIds

    val cartVendor: DeliveryVendor?
        get() = cart.firstOrNull()?.vendorId?.let { DeliveryCatalog.vendorById(it) }

    val cartItemCount: Int
        get() = cart.sumOf { it.qty }

    val cartSubtotal: Int
        get() = cart.sumOf { it.item.price * it.qty }

    fun qtyOf(itemId: String): Int = cart.firstOrNull { it.item.id == itemId }?.qty ?: 0

    fun addToCart(vendor: DeliveryVendor, item: DeliveryMenuItem) {
        val currentVendorId = cart.firstOrNull()?.vendorId
        if (currentVendorId != null && currentVendorId != vendor.id) {
            cart.clear()
        }
        val idx = cart.indexOfFirst { it.item.id == item.id }
        if (idx >= 0) {
            val existing = cart[idx]
            cart[idx] = existing.copy(qty = existing.qty + 1)
        } else {
            cart.add(CartLine(vendorId = vendor.id, item = item, qty = 1))
        }
    }

    fun decrementItem(itemId: String) {
        val idx = cart.indexOfFirst { it.item.id == itemId }
        if (idx < 0) return
        val existing = cart[idx]
        if (existing.qty <= 1) cart.removeAt(idx)
        else cart[idx] = existing.copy(qty = existing.qty - 1)
    }

    fun clearCart() {
        cart.clear()
        appliedVoucher = null
    }

    fun applyVoucher(code: String?) {
        val clean = code?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        appliedVoucher = if (clean == appliedVoucher) null else clean
    }

    fun deliveryFeeAmount(): Int {
        val v = cartVendor ?: return 0
        if (cart.isEmpty()) return 0
        if (appliedVoucher == "FREEDEL") return 0
        return v.deliveryFee
    }

    fun discountAmount(): Int {
        val sub = cartSubtotal
        if (sub <= 0) return 0
        return when (appliedVoucher) {
            "JANATA25" -> (sub * 25 / 100).coerceAtMost(160)
            else -> 0
        }
    }

    fun grandTotal(): Int = (cartSubtotal + deliveryFeeAmount() - discountAmount()).coerceAtLeast(0)

    fun placeOrder(address: String, location: LatLng, note: String): DeliveryOrder {
        val vendor = cartVendor ?: error("Cart is empty")
        val prefix = if (vendor.kind == DeliveryKind.FOOD) "JSP-F" else "JSP-G"
        val code = "$prefix${(1000 + (orders.size * 17 + (System.currentTimeMillis() % 899)).toInt())}"
        val order = DeliveryOrder(
            id = UUID.randomUUID().toString(),
            code = code,
            kind = vendor.kind,
            vendorId = vendor.id,
            vendorName = vendor.nameEn,
            vendorLocation = vendor.location,
            items = cart.toList(),
            subtotal = cartSubtotal,
            deliveryFee = deliveryFeeAmount(),
            discount = discountAmount(),
            total = grandTotal(),
            voucherCode = appliedVoucher,
            address = address.trim().ifBlank { selectedAddress },
            customerLocation = location,
            note = note.trim(),
            status = "placed",
            createdAt = Instant.now().toString()
        )
        orders.add(0, order)
        updateAddress(order.address, location)
        persistOrders()
        clearCart()
        AppEventHub.scheduleDynamicFoodRiderAssignment(order.id, order.code, order.vendorName)
        return order
    }

    /** Places an order directly from a parsed shop message without disturbing an active cart. */
    fun placeDirectOrder(
        vendor: DeliveryVendor,
        lines: List<CartLine>,
        address: String = selectedAddress,
        location: LatLng = selectedLocation,
        note: String = "Auto-ordered via message",
    ): DeliveryOrder {
        val subtotal = lines.sumOf { it.item.price * it.qty }
        val fee = vendor.deliveryFee
        val code = "JSP-M${(1000 + (orders.size * 17 + (System.currentTimeMillis() % 899)).toInt())}"
        val order = DeliveryOrder(
            id = UUID.randomUUID().toString(),
            code = code,
            kind = vendor.kind,
            vendorId = vendor.id,
            vendorName = vendor.nameEn,
            vendorLocation = vendor.location,
            items = lines,
            subtotal = subtotal,
            deliveryFee = fee,
            discount = 0,
            total = subtotal + fee,
            voucherCode = null,
            address = address.trim().ifBlank { selectedAddress },
            customerLocation = location,
            note = note.trim(),
            status = "placed",
            createdAt = Instant.now().toString()
        )
        orders.add(0, order)
        updateAddress(order.address, location)
        persistOrders()
        AppEventHub.scheduleDynamicFoodRiderAssignment(order.id, order.code, order.vendorName)
        return order
    }

    fun orderById(id: String): DeliveryOrder? = orders.firstOrNull { it.id == id }

    fun advanceOrderStatus(orderId: String) {
        val idx = orders.indexOfFirst { it.id == orderId }
        if (idx < 0) return
        val cur = orders[idx]
        val next = when (cur.status) {
            "placed" -> "preparing"
            "preparing" -> "on_the_way"
            "on_the_way" -> "delivered"
            else -> "delivered"
        }
        orders[idx] = cur.copy(status = next)
        persistOrders()
    }

    private fun persistOrders() {
        val arr = JSONArray()
        orders.take(30).forEach { o ->
            val itemsArr = JSONArray()
            o.items.forEach { line ->
                itemsArr.put(
                    JSONObject()
                        .put("vendor_id", line.vendorId)
                        .put("item_id", line.item.id)
                        .put("qty", line.qty)
                )
            }
            arr.put(
                JSONObject()
                    .put("id", o.id)
                    .put("code", o.code)
                    .put("kind", o.kind.name)
                    .put("vendor_id", o.vendorId)
                    .put("vendor_name", o.vendorName)
                    .put("v_lat", o.vendorLocation.lat)
                    .put("v_lng", o.vendorLocation.lng)
                    .put("items", itemsArr)
                    .put("subtotal", o.subtotal)
                    .put("delivery_fee", o.deliveryFee)
                    .put("discount", o.discount)
                    .put("total", o.total)
                    .put("voucher", o.voucherCode ?: "")
                    .put("address", o.address)
                    .put("c_lat", o.customerLocation.lat)
                    .put("c_lng", o.customerLocation.lng)
                    .put("note", o.note)
                    .put("status", o.status)
                    .put("created_at", o.createdAt)
            )
        }
        prefs?.edit()?.putString(KEY_ORDERS, arr.toString())?.apply()
    }

    private fun parseOrder(o: JSONObject): DeliveryOrder? {
        val vendorId = o.optString("vendor_id")
        val vendor = DeliveryCatalog.vendorById(vendorId) ?: return null
        val kind = runCatching { DeliveryKind.valueOf(o.optString("kind", "FOOD")) }.getOrDefault(vendor.kind)
        val itemsArr = o.optJSONArray("items") ?: JSONArray()
        val lines = buildList {
            for (i in 0 until itemsArr.length()) {
                val lo = itemsArr.getJSONObject(i)
                val iid = lo.optString("item_id")
                val item = vendor.items.firstOrNull { it.id == iid } ?: continue
                add(CartLine(vendorId = vendorId, item = item, qty = lo.optInt("qty", 1)))
            }
        }
        return DeliveryOrder(
            id = o.optString("id"),
            code = o.optString("code"),
            kind = kind,
            vendorId = vendorId,
            vendorName = o.optString("vendor_name", vendor.nameEn),
            vendorLocation = LatLng(o.optDouble("v_lat", vendor.location.lat), o.optDouble("v_lng", vendor.location.lng)),
            items = lines,
            subtotal = o.optInt("subtotal"),
            deliveryFee = o.optInt("delivery_fee"),
            discount = o.optInt("discount"),
            total = o.optInt("total"),
            voucherCode = o.optString("voucher").takeIf { it.isNotBlank() },
            address = o.optString("address"),
            customerLocation = LatLng(o.optDouble("c_lat", DEFAULT_DHAKA.lat), o.optDouble("c_lng", DEFAULT_DHAKA.lng)),
            note = o.optString("note"),
            status = o.optString("status", "placed"),
            createdAt = o.optString("created_at")
        )
    }
}
