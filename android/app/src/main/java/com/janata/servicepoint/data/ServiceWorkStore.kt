package com.janata.servicepoint.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Color
import com.janata.servicepoint.ui.theme.I18nState
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.UUID

data class WorkCategoryChip(
    val id: String,
    val emoji: String,
    val labelEn: String,
    val labelBn: String,
) {
    fun label(i18n: I18nState): String = i18n.t(labelEn, labelBn)
}

data class WorkAddOn(
    val id: String,
    val emoji: String,
    val nameEn: String,
    val nameBn: String,
    val descEn: String,
    val descBn: String,
    val price: Int,
    val prepToolEn: String,
    val prepToolBn: String,
) {
    fun name(i18n: I18nState): String = i18n.t(nameEn, nameBn)
    fun desc(i18n: I18nState): String = i18n.t(descEn, descBn)
    fun prepTool(i18n: I18nState): String = i18n.t(prepToolEn, prepToolBn)
}

data class ServiceWork(
    val id: String,
    val categoryId: String,
    val emoji: String,
    val titleEn: String,
    val titleBn: String,
    val subtitleEn: String,
    val subtitleBn: String,
    val basePrice: Int,
    val originalPrice: Int? = null,
    val durationMin: Int,
    val durationMax: Int,
    val rating: Double,
    val ratingCount: Int,
    val promoBadgeEn: String? = null,
    val promoBadgeBn: String? = null,
    val accentColor: Color,
    val basePrepToolsEn: List<String>,
    val basePrepToolsBn: List<String>,
    val includedEn: List<String>,
    val includedBn: List<String>,
    val addOns: List<WorkAddOn>,
) {
    fun title(i18n: I18nState): String = i18n.t(titleEn, titleBn)
    fun subtitle(i18n: I18nState): String = i18n.t(subtitleEn, subtitleBn)
    fun promoBadge(i18n: I18nState): String? =
        if (promoBadgeEn != null && promoBadgeBn != null) i18n.t(promoBadgeEn, promoBadgeBn) else null
    fun basePrepTools(i18n: I18nState): List<String> = if (i18n.lang == "en") basePrepToolsEn else basePrepToolsBn
    fun included(i18n: I18nState): List<String> = if (i18n.lang == "en") includedEn else includedBn
}

data class SelectedAddOnQty(
    val addOn: WorkAddOn,
    val qty: Int,
)

data class OrderedServiceJob(
    val id: String,
    val code: String,
    val workId: String,
    val workTitle: String,
    val basePrice: Int,
    val selectedAddOns: List<SelectedAddOnQty>,
    val prepTools: List<String>,
    val total: Int,
    val address: String,
    val location: LatLng,
    val scheduledText: String,
    val note: String,
    val status: String, // "requested" | "assigned" | "on_the_way" | "in_progress" | "completed"
    val createdAt: String,
    val backendBookingId: String? = null,
)

object ServiceWorkCatalog {
    val categories = listOf(
        WorkCategoryChip("ac", "❄️", "AC & Fridge", "এসি ও ফ্রিজ"),
        WorkCategoryChip("electrical", "⚡", "Electrical", "ইলেকট্রিক্যাল"),
        WorkCategoryChip("plumbing", "🚰", "Plumbing", "প্লাম্বিং"),
        WorkCategoryChip("cleaning", "🧹", "Cleaning", "পরিষ্কার"),
        WorkCategoryChip("appliance", "🧺", "Appliance", "অ্যাপ্লায়েন্স"),
        WorkCategoryChip("painting", "🎨", "Painting", "রঙ ও ড্যাম্প"),
        WorkCategoryChip("paperwork", "📄", "Paperwork", "কাগজপত্র"),
    )

    val works: List<ServiceWork> = listOf(
        ServiceWork(
            id = "work_ac_servicing",
            categoryId = "ac",
            emoji = "❄️",
            titleEn = "AC Servicing",
            titleBn = "এসি সার্ভিসিং",
            subtitleEn = "Complete split & window AC checkup, filter wash & cooling test",
            subtitleBn = "স্প্লিট ও উইন্ডো এসি চেকআপ, ফিল্টার ওয়াশ ও কুলিং টেস্ট",
            basePrice = 500,
            originalPrice = 650,
            durationMin = 45,
            durationMax = 60,
            rating = 4.9,
            ratingCount = 480,
            promoBadgeEn = "20% OFF · Top Pick",
            promoBadgeBn = "২০% ছাড় · জনপ্রিয়",
            accentColor = Color(0xFF006B2C),
            basePrepToolsEn = listOf("AC Technician Toolkit", "Air Filter Brush & Thermometer"),
            basePrepToolsBn = listOf("এসি টেকনিশিয়ান টুলকিট", "ফিল্টার ব্রাশ ও থার্মোমিটার"),
            includedEn = listOf(
                "Indoor cooling & airflow check",
                "Air filter dust wash & sanitization",
                "Thermostat & remote sensor check",
                "Ampere & compressor health test"
            ),
            includedBn = listOf(
                "ইনডোর কুলিং ও বাতাস প্রবাহ পরীক্ষা",
                "এয়ার ফিল্টার পরিষ্কার ও জীবাণুমুক্তকরণ",
                "থার্মোস্ট্যাট ও রিমোট সেন্সর পরীক্ষা",
                "অ্যাম্পিয়ার ও কম্প্রেসার হেলথ চেক"
            ),
            addOns = listOf(
                WorkAddOn(
                    id = "ac_cleaning",
                    emoji = "🫧",
                    nameEn = "AC Deep Foam / Jet Cleaning",
                    nameBn = "এসি ডিপ ফোম / জেট ক্লিনিং",
                    descEn = "High-pressure water jet wash with waterproof jacket & foam spray",
                    descBn = "ওয়াটারপ্রুফ জ্যাকেট ও ফোম স্প্রে দিয়ে হাই-প্রেশার জেট ওয়াশ",
                    price = 400,
                    prepToolEn = "Jet Pressure Pump & Foam Cleaner",
                    prepToolBn = "জেট প্রেশার পাম্প ও ফোম ক্লিনার"
                ),
                WorkAddOn(
                    id = "ac_gas_refill",
                    emoji = "❄️",
                    nameEn = "AC Gas Refill (R32 / R410A)",
                    nameBn = "এসি গ্যাস রিফিল (R32 / R410A)",
                    descEn = "Top-up or full refrigerant refill with pressure leak check",
                    descBn = "লিকেজ পরীক্ষা সহ রেফ্রিজারেন্ট গ্যাস রিফিল",
                    price = 1200,
                    prepToolEn = "Gas Cylinder & Manifold Gauge",
                    prepToolBn = "গ্যাস সিলিন্ডার ও প্রেশার মিটার"
                ),
                WorkAddOn(
                    id = "ac_drain_pipe",
                    emoji = "🚿",
                    nameEn = "Water Leak & Drain Pipe Unblock",
                    nameBn = "পানি পড়া ও ড্রেন পাইপ পরিষ্কার",
                    descEn = "Clear clogged indoor drain pipe and seal water drip",
                    descBn = "ইনডোর ড্রেন পাইপের ব্লক পরিষ্কার ও পানি পড়া বন্ধ",
                    price = 250,
                    prepToolEn = "Drain Blower & Sealant Tape",
                    prepToolBn = "ড্রেন ব্লোয়ার ও সিল্যান্ট টেপ"
                ),
                WorkAddOn(
                    id = "ac_capacitor",
                    emoji = "⚡",
                    nameEn = "Capacitor / PCB Health Check",
                    nameBn = "ক্যাপাসিটর / পিসিবি চেক",
                    descEn = "Test & replace weak starter capacitor if needed",
                    descBn = "দুর্বল ক্যাপাসিটর বা সার্কিট পরীক্ষা ও পরিবর্তন",
                    price = 350,
                    prepToolEn = "Multimeter & Spare Capacitor",
                    prepToolBn = "মাল্টিমিটার ও স্পেয়ার ক্যাপাসিটর"
                ),
                WorkAddOn(
                    id = "ac_outdoor_wash",
                    emoji = "🧊",
                    nameEn = "Outdoor Condenser Unit Wash",
                    nameBn = "আউটডোর কনডেনসার ইউনিট ওয়াশ",
                    descEn = "Deep coil wash of balcony/wall outdoor unit",
                    descBn = "বারান্দা বা দেয়ালের আউটডোর কয়েল পরিষ্কার",
                    price = 300,
                    prepToolEn = "Folding Ladder & Coil Brush",
                    prepToolBn = "মই ও কয়েল ব্রাশ"
                )
            )
        ),
        ServiceWork(
            id = "work_fan_wiring",
            categoryId = "electrical",
            emoji = "⚡",
            titleEn = "Ceiling Fan & Wiring Repair",
            titleBn = "সিলিং ফ্যান ও ওয়্যারিং মেরামত",
            subtitleEn = "Fix slow fan, humming noise, sparking switch or short circuit",
            subtitleBn = "ধীরে চলা ফ্যান, শব্দ, স্পার্কিং সুইচ বা শর্ট সার্কিট মেরামত",
            basePrice = 300,
            originalPrice = 380,
            durationMin = 30,
            durationMax = 45,
            rating = 4.8,
            ratingCount = 390,
            promoBadgeEn = "45 min Arrival",
            promoBadgeBn = "৪৫ মিনিটে হাজির",
            accentColor = Color(0xFF082B0E),
            basePrepToolsEn = listOf("Insulated Electrician Kit", "Voltage Tester"),
            basePrepToolsBn = listOf("ইলেকট্রিশিয়ান টুলকিট", "ভোল্টেজ টেস্টার"),
            includedEn = listOf(
                "Motor coil & bearing noise check",
                "Switch & wall connection tightening",
                "Safety insulation inspection"
            ),
            includedBn = listOf(
                "মোটর কয়েল ও বিয়ারিং পরীক্ষা",
                "সুইচ ও তারের সংযোগ ঠিক করা",
                "নিরাপদ ইনসুলেশন যাচাই"
            ),
            addOns = listOf(
                WorkAddOn("elec_cap", "🔋", "Fan Capacitor Replacement", "ফ্যান ক্যাপাসিটর পরিবর্তন", "Boost slow fan speed with new 2.5uF capacitor", "ধীর ফ্যানের গতি বাড়াতে নতুন ক্যাপাসিটর", 150, "2.5uF & 3.15uF Capacitors", "নতুন ক্যাপাসিটর সেট"),
                WorkAddOn("elec_dimmer", "🎛️", "Regulator / Dimmer Install", "রেগুলেটর / ডিমার লাগানো", "Install smooth step-type fan regulator", "নতুন স্টেপ ফ্যান রেগুলেটর লাগানো", 180, "Step Regulator & Wall Screws", "স্টেপ রেগুলেটর ও স্ক্রু"),
                WorkAddOn("elec_switchboard", "🔌", "Switchboard & Socket Repair", "সুইচবোর্ড ও সকেট মেরামত", "Replace burnt switches or loose 3-pin sockets", "পোড়া সুইচ বা ঢিলা সকেট পরিবর্তন", 220, "Spare Switches & PVC Tape", "স্পেয়ার সুইচ ও পিভিসি টেপ"),
                WorkAddOn("elec_ips", "🪫", "IPS / Inverter Line Check", "আইপিএস লাইন চেক", "Balance load & fix flickering backup line", "আইপিএস লোড ও ফ্লিকারিং ঠিক করা", 280, "Clamp Meter & Connector Kit", "ক্ল্যাম্প মিটার ও কানেক্টর")
            )
        ),
        ServiceWork(
            id = "work_plumbing",
            categoryId = "plumbing",
            emoji = "🚰",
            titleEn = "Plumbing & Tap/Pipe Repair",
            titleBn = "প্লাম্বিং ও কল/পাইপ মেরামত",
            subtitleEn = "Leaking taps, blocked sinks, shower mixers & water lines",
            subtitleBn = "পানি পড়া কল, জ্যাম সিঙ্ক, শাওয়ার ও পানির লাইন মেরামত",
            basePrice = 300,
            originalPrice = null,
            durationMin = 30,
            durationMax = 50,
            rating = 4.7,
            ratingCount = 315,
            promoBadgeEn = "No Mess Fix",
            promoBadgeBn = "পরিচ্ছন্ন কাজ",
            accentColor = Color(0xFF00873A),
            basePrepToolsEn = listOf("Pipe Wrench & Spanners", "Thread Seal Tape & Washers"),
            basePrepToolsBn = listOf("পাইপ রেঞ্চ ও স্প্যানার", "থ্রেড টেপ ও ওয়াশার"),
            includedEn = listOf(
                "Tap spindle / washer replacement",
                "Visible pipe joint leak inspection",
                "Water pressure flow check"
            ),
            includedBn = listOf(
                "কলের স্পিন্ডল ও ওয়াশার পরিবর্তন",
                "পাইপের জয়েন্ট লিকেজ পরীক্ষা",
                "পানির চাপ ও প্রবাহ যাচাই"
            ),
            addOns = listOf(
                WorkAddOn("plm_sink", "🧽", "Kitchen Sink Pipe Unblock", "কিচেন সিঙ্ক পাইপ পরিষ্কার", "Clear grease and food trap blockage", "তেল-চর্বি ও জ্যাম হওয়া পাইপ পরিষ্কার", 250, "Drain Snake & Plunger", "ড্রেইন স্প্রিং ও প্লাঞ্জার"),
                WorkAddOn("plm_flush", "🚽", "Commode Flush Kit Service", "কমোড ফ্লাশ কিট মেরামত", "Fix running flush tank or weak push button", "ফ্লাশ ট্যাংক লিকেজ বা বাটন ঠিক করা", 350, "Universal Flush Seal & Valve", "ফ্লাশ সিল ও ভালভ কিট"),
                WorkAddOn("plm_motor", "⚙️", "Water Motor & Tank Line Check", "পানির মোটর ও ট্যাংক লাইন চেক", "Check airlock, foot valve & rooftop float switch", "এয়ারলক, ফুট ভালভ ও ফ্লোট সুইচ চেক", 350, "Non-Return Valve & Sealant", "চেক ভালভ ও সিল্যান্ট"),
                WorkAddOn("plm_mixer", "🚿", "Bathroom Mixer & Shower Swap", "বাথরুম মিক্সার ও শাওয়ার লাগানো", "Mount new wall mixer or hand shower neatly", "নতুন ওয়াল মিক্সার বা হ্যান্ড শাওয়ার স্থাপন", 300, "Masonry Drill & Silicone", "ড্রিল মেশিন ও সিলিকন")
            )
        ),
        ServiceWork(
            id = "work_deep_cleaning",
            categoryId = "cleaning",
            emoji = "🧹",
            titleEn = "Home & Sofa Deep Cleaning",
            titleBn = "বাসা ও সোফা ডিপ ক্লিনিং",
            subtitleEn = "Full room sanitization, floor scrubbing & dust-free finish",
            subtitleBn = "রুম জীবাণুমুক্তকরণ, মেঝে ঘষা ও ধুলামুক্ত পরিষ্কার",
            basePrice = 900,
            originalPrice = 1150,
            durationMin = 90,
            durationMax = 150,
            rating = 4.9,
            ratingCount = 260,
            promoBadgeEn = "Save ৳250",
            promoBadgeBn = "৳২৫০ সাশ্রয়",
            accentColor = Color(0xFF111111),
            basePrepToolsEn = listOf("Eco Floor Scrubbers & Mops", "Microfiber Cloths & Disinfectant"),
            basePrepToolsBn = listOf("স্ক্রাবার ও মপ", "মাইক্রোফাইবার কাপড় ও জীবাণুনাশক"),
            includedEn = listOf(
                "Deep sweeping & wet disinfection mop",
                "Ceiling cobwebs & fan blade wipe",
                "Balcony & door frame dusting"
            ),
            includedBn = listOf(
                "ডিপ ঝাড়ু ও জীবাণুনাশক মপিং",
                "সিলিং ঝুল ও ফ্যানের পাখা মোছা",
                "বারান্দা ও দরজার ফ্রেম পরিষ্কার"
            ),
            addOns = listOf(
                WorkAddOn("cln_kitchen", "🍳", "Kitchen Hood & Grease Removal", "রান্নাঘরের তেল-কালি পরিষ্কার", "Degrease stove tiles, exhaust fan & cabinets", "চুলা, টাইলস ও এক্সজস্ট ফ্যানের তেল-কালি তোলা", 500, "Heavy Degreaser & Steam Brush", "ডিগ্রিজার স্প্রে ও স্টিম ব্রাশ"),
                WorkAddOn("cln_bath", "🛁", "2-Bathroom Acid-Free Wash", "২টি বাথরুম ডিপ ওয়াশ", "Remove hard-water stains from tiles & basins", "টাইলস ও বেসিনের দাগ তোলা", 450, "Tile Descaler & Grout Brushes", "টাইলস ক্লিনার ও গ্রাউট ব্রাশ"),
                WorkAddOn("cln_sofa", "🛋️", "5-Seater Sofa Shampooing", "৫ সিটের সোফা শ্যাম্পু ওয়াশ", "Foam extraction & vacuum cleaning for fabric sofas", "ভ্যাকুয়াম ও ফোম শ্যাম্পু ওয়াশ", 600, "Wet/Dry Vacuum & Upholstery Foam", "ভ্যাকুয়াম ক্লিনার ও সোফা ফোম"),
                WorkAddOn("cln_window", "🪟", "Window Glass & Grill Polish", "জানালার কাঁচ ও গ্রিল পরিষ্কার", "Streak-free glass & mosquito net wash", "কাঁচ ও মশার জালি পরিষ্কার", 300, "Glass Squeegee & Spray", "গ্লাস স্কুইজি ও স্প্রে")
            )
        ),
        ServiceWork(
            id = "work_fridge_oven",
            categoryId = "appliance",
            emoji = "🧊",
            titleEn = "Refrigerator & Oven Repair",
            titleBn = "ফ্রিজ ও ওভেন মেরামত",
            subtitleEn = "No-cooling fridge, frost build-up, or microwave heating fix",
            subtitleBn = "ফ্রিজ ঠান্ডা না হওয়া, অতিরিক্ত বরফ বা ওভেন গরম না হওয়া",
            basePrice = 400,
            originalPrice = null,
            durationMin = 40,
            durationMax = 65,
            rating = 4.8,
            ratingCount = 210,
            promoBadgeEn = "30-Day Warranty",
            promoBadgeBn = "৩০ দিন ওয়ারেন্টি",
            accentColor = Color(0xFF436743),
            basePrepToolsEn = listOf("Appliance Diagnostics Kit", "Clamp Meter & Leak Detector"),
            basePrepToolsBn = listOf("অ্যাপ্লায়েন্স ডায়াগনস্টিক কিট", "ক্ল্যাম্প মিটার"),
            includedEn = listOf(
                "Cooling & compressor relay check",
                "Thermostat & defrost heater test",
                "Power cord & earthing check"
            ),
            includedBn = listOf(
                "কুলিং ও কম্প্রেসার রিলে পরীক্ষা",
                "থার্মোস্ট্যাট ও ডিফ্রস্ট পরীক্ষা",
                "পাওয়ার কর্ড ও আর্থিং চেক"
            ),
            addOns = listOf(
                WorkAddOn("app_gas", "❄️", "Fridge R600a / R134a Gas Refill", "ফ্রিজ গ্যাস রিফিল", "Vacuum flush & exact refrigerant charging", "ভ্যাকুয়াম করে সঠিক গ্যাস চার্জ", 1100, "R600a/R134a Cylinder & Vacuum Pump", "গ্যাস সিলিন্ডার ও ভ্যাকুয়াম পাম্প"),
                WorkAddOn("app_gasket", "🚪", "Door Rubber Gasket Fix", "দরজার রাবার গ্যাসকেট ঠিক করা", "Fix warm air leak from loose fridge door seal", "দরজার রাবার সিল ঠিক করা", 300, "Hot Air Gun & Seal Clips", "হট এয়ার গান ও ক্লিপ"),
                WorkAddOn("app_relay", "🔌", "Relay & Overload Protector Swap", "রিলে ও ওভারলোড পরিবর্তন", "Replace burnt compressor start relay", "নতুন রিলে ও ওভারলোড লাগানো", 350, "Spare Relay & Overload Set", "স্পেয়ার রিলে সেট")
            )
        ),
        ServiceWork(
            id = "work_painting",
            categoryId = "painting",
            emoji = "🎨",
            titleEn = "Wall Touch-Up & Damp Proofing",
            titleBn = "দেয়াল রঙ ও ড্যাম্প মেরামত",
            subtitleEn = "Fix peeling damp patches, cracks & refresh room walls",
            subtitleBn = "ড্যাম্প দেয়াল, ফাটল ও ঘরের রঙ টাচ-আপ",
            basePrice = 800,
            originalPrice = 950,
            durationMin = 90,
            durationMax = 150,
            rating = 4.7,
            ratingCount = 145,
            promoBadgeEn = "Anti-Damp",
            promoBadgeBn = "ড্যাম্প প্রতিরোধী",
            accentColor = Color(0xFF006B2C),
            basePrepToolsEn = listOf("Putty Knife & Sandpaper", "Rollers, Brushes & Drop Sheet"),
            basePrepToolsBn = listOf("পুটিং নাইফ ও সিরিশ কাগজ", "রোলার, ব্রাশ ও পলিথিন"),
            includedEn = listOf(
                "Wall moisture & crack inspection",
                "Loose paint scraping & sanding",
                "1-wall touch-up preparation"
            ),
            includedBn = listOf(
                "দেয়ালের ড্যাম্প ও ফাটল পরীক্ষা",
                "আলগা রঙ তোলা ও ঘষা",
                "এক দেয়াল টাচ-আপ প্রস্তুতি"
            ),
            addOns = listOf(
                WorkAddOn("pnt_damp", "🧱", "Damp Wall Sealer Coat", "ড্যাম্প সিলার কোট", "Waterproof damp-block chemical primer before paint", "রঙের আগে ড্যাম্প-প্রুফ সিলার প্রাইমার", 550, "Damp-Block Sealer & Putty Mix", "ড্যাম্প-ব্লক সিলার ও পুটিং"),
                WorkAddOn("pnt_putty", "🪣", "Smooth Putty Skim Coat", "মসৃণ পুটিং কোট", "Fill cracks and level uneven plaster", "ফাটল ভরাট ও দেয়াল সমান করা", 400, "Wall Putty & Wide Trowel", "ওয়াল পুটিং ও ট্রাওয়েল"),
                WorkAddOn("pnt_door", "🚪", "Door / Grill Enamel Touch-Up", "দরজা ও গ্রিল এনামেল রঙ", "Anti-rust primer & glossy enamel touch-up", "মরিচা প্রতিরোধী ও গ্লসি এনামেল", 350, "Enamel Paint & Thinner", "এনামেল পেইন্ট ও থিনার")
            )
        ),
        ServiceWork(
            id = "work_paperwork",
            categoryId = "paperwork",
            emoji = "📄",
            titleEn = "Govt Paperwork & Utility Help",
            titleBn = "সরকারি কাগজপত্র ও বিল সহায়তা",
            subtitleEn = "Doorstep document prep, online forms, NID & utility support",
            subtitleBn = "বাসায় বসে ফর্ম পূরণ, এনআইডি ও ইউটিলিটি সহায়তা",
            basePrice = 250,
            originalPrice = null,
            durationMin = 30,
            durationMax = 45,
            rating = 4.9,
            ratingCount = 195,
            promoBadgeEn = "Hassle-Free",
            promoBadgeBn = "ঝামেলামুক্ত",
            accentColor = Color(0xFF082B0E),
            basePrepToolsEn = listOf("Mobile Scanner & Document Folder", "Printed Application Checklist"),
            basePrepToolsBn = listOf("মোবাইল স্ক্যানার ও ফাইল ফোল্ডার", "আবেদন ফর্ম চেকলিস্ট"),
            includedEn = listOf(
                "Document verification & photocopy check",
                "Online portal form submission guidance",
                "Tracking receipt handover"
            ),
            includedBn = listOf(
                "কাগজপত্র যাচাই ও ফটোকপি চেক",
                "অনলাইন পোর্টালে ফর্ম পূরণ সহায়তা",
                "ট্র্যাকিং রসিদ প্রদান"
            ),
            addOns = listOf(
                WorkAddOn("pap_nid", "🪪", "NID / Birth Cert Correction Form", "এনআইডি / জন্ম নিবন্ধন সংশোধন", "Full online application + fee challan setup", "সম্পূর্ণ অনলাইন আবেদন ও চালান", 200, "NID Correction Forms & Fee Guide", "সংশোধন ফর্ম ও ফি গাইড"),
                WorkAddOn("pap_elec", "💡", "Electricity / Gas Name Transfer", "বিদ্যুৎ / গ্যাস মিটার নাম পরিবর্তন", "Prepare owner affidavit & meter documents", "মিটার নাম পরিবর্তনের কাগজপত্র প্রস্তুতি", 300, "Utility Transfer Stamp Forms", "ট্রান্সফার ফর্ম ও স্ট্যাম্প"),
                WorkAddOn("pap_trade", "🏪", "Trade License / Holding Tax Help", "ট্রেড লাইসেন্স / হোল্ডিং ট্যাক্স", "Municipality renewal file preparation", "পৌরসভা নবায়ন ফাইল প্রস্তুতি", 350, "Municipal Renewal File Kit", "পৌরসভা ফাইল কিট")
            )
        ),
    )

    fun workById(id: String): ServiceWork? = works.firstOrNull { it.id == id }
}

object ServiceWorkStore {
    private const val PREFS = "jsp_service_jobs_prefs"
    private const val KEY_JOBS = "jobs_json"

    private var prefs: android.content.SharedPreferences? = null
    val jobs = mutableStateListOf<OrderedServiceJob>()

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        runCatching {
            val arr = JSONArray(p.getString(KEY_JOBS, "[]") ?: "[]")
            jobs.clear()
            for (i in 0 until arr.length()) {
                parseJob(arr.getJSONObject(i))?.let { jobs.add(it) }
            }
        }
    }

    fun placeJobOrder(
        work: ServiceWork,
        selectedAddOns: List<SelectedAddOnQty>,
        prepTools: List<String>,
        total: Int,
        address: String,
        location: LatLng,
        scheduledText: String,
        note: String,
        i18n: I18nState,
        backendBookingId: String? = null,
    ): OrderedServiceJob {
        val code = "JSP-W${1000 + (jobs.size * 13 + (System.currentTimeMillis() % 899)).toInt()}"
        val job = OrderedServiceJob(
            id = UUID.randomUUID().toString(),
            code = code,
            workId = work.id,
            workTitle = work.title(i18n),
            basePrice = work.basePrice,
            selectedAddOns = selectedAddOns,
            prepTools = prepTools,
            total = total,
            address = address.trim().ifBlank { DeliveryStore.selectedAddress },
            location = location,
            scheduledText = scheduledText,
            note = note.trim(),
            status = "requested",
            createdAt = Instant.now().toString(),
            backendBookingId = backendBookingId,
        )
        jobs.add(0, job)
        DeliveryStore.updateAddress(job.address, location)
        persist()
        AppEventHub.scheduleDynamicServiceWorkerAssignment(job.id, job.code, job.workTitle)
        return job
    }

    fun jobById(id: String): OrderedServiceJob? = jobs.firstOrNull { it.id == id }

    fun advanceJobStatus(jobId: String) {
        val idx = jobs.indexOfFirst { it.id == jobId }
        if (idx < 0) return
        val cur = jobs[idx]
        val next = when (cur.status) {
            "requested" -> "assigned"
            "assigned" -> "on_the_way"
            "on_the_way" -> "in_progress"
            "in_progress" -> "completed"
            else -> "completed"
        }
        jobs[idx] = cur.copy(status = next)
        persist()
    }

    private fun persist() {
        val arr = JSONArray()
        jobs.take(30).forEach { j ->
            val addonsArr = JSONArray()
            j.selectedAddOns.forEach { sel ->
                addonsArr.put(JSONObject().put("id", sel.addOn.id).put("qty", sel.qty))
            }
            arr.put(
                JSONObject()
                    .put("id", j.id)
                    .put("code", j.code)
                    .put("work_id", j.workId)
                    .put("work_title", j.workTitle)
                    .put("base_price", j.basePrice)
                    .put("addons", addonsArr)
                    .put("prep", JSONArray(j.prepTools))
                    .put("total", j.total)
                    .put("address", j.address)
                    .put("lat", j.location.lat)
                    .put("lng", j.location.lng)
                    .put("scheduled", j.scheduledText)
                    .put("note", j.note)
                    .put("status", j.status)
                    .put("created_at", j.createdAt)
                    .put("backend_id", j.backendBookingId ?: "")
            )
        }
        prefs?.edit()?.putString(KEY_JOBS, arr.toString())?.apply()
    }

    private fun parseJob(o: JSONObject): OrderedServiceJob? {
        val workId = o.optString("work_id")
        val work = ServiceWorkCatalog.workById(workId) ?: return null
        val addonsArr = o.optJSONArray("addons") ?: JSONArray()
        val selected = buildList {
            for (i in 0 until addonsArr.length()) {
                val ao = addonsArr.getJSONObject(i)
                val addOn = work.addOns.firstOrNull { it.id == ao.optString("id") } ?: continue
                add(SelectedAddOnQty(addOn = addOn, qty = ao.optInt("qty", 1)))
            }
        }
        val prepArr = o.optJSONArray("prep") ?: JSONArray()
        val prep = List(prepArr.length()) { prepArr.optString(it) }.filter { it.isNotBlank() }
        return OrderedServiceJob(
            id = o.optString("id"),
            code = o.optString("code"),
            workId = workId,
            workTitle = o.optString("work_title", work.titleEn),
            basePrice = o.optInt("base_price", work.basePrice),
            selectedAddOns = selected,
            prepTools = prep,
            total = o.optInt("total"),
            address = o.optString("address"),
            location = LatLng(o.optDouble("lat", DEFAULT_DHAKA.lat), o.optDouble("lng", DEFAULT_DHAKA.lng)),
            scheduledText = o.optString("scheduled"),
            note = o.optString("note"),
            status = o.optString("status", "requested"),
            createdAt = o.optString("created_at"),
            backendBookingId = o.optString("backend_id").takeIf { it.isNotBlank() }
        )
    }
}
