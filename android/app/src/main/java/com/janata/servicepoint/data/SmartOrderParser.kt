package com.janata.servicepoint.data

import com.janata.servicepoint.ui.theme.I18nState

sealed class ParsedMessageIntent {
    data class ShopFoodOrder(
        val vendor: DeliveryVendor,
        val lines: List<CartLine>,
        val subtotal: Int,
        val deliveryFee: Int,
        val total: Int,
    ) : ParsedMessageIntent()

    data class ServiceWorkOrder(
        val work: ServiceWork,
        val addOns: List<SelectedAddOnQty>,
        val prepTools: List<String>,
        val total: Int,
    ) : ParsedMessageIntent()

    data class RentListingMatch(
        val listing: PlatformRentListing,
        val months: Int,
    ) : ParsedMessageIntent()
}

/**
 * Deterministic bilingual (English + বাংলা) message parser that recognizes shop food orders,
 * service jobs + add-ins, and monthly rent enquiries so customers can auto-order via text message.
 */
object SmartOrderParser {
    private val bnDigits = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )

    private val synonymAliases = mapOf(
        "kacchi" to listOf("kacchi", "কাচ্চি", "mutton", "খাসির"),
        "biryani" to listOf("biryani", "বিরিয়ানি", "polao", "পোলাও", "roast"),
        "khichuri" to listOf("khichuri", "খিচুড়ি", "ilish", "ইলিশ", "bhuna"),
        "borhani" to listOf("borhani", "বোরহানি"),
        "tehari" to listOf("tehari", "তেহারি"),
        "pizza" to listOf("pizza", "পিৎজা", "bbq"),
        "burger" to listOf("burger", "বার্গার", "smash", "zinger", "জিঙ্গার"),
        "chicken" to listOf("chicken", "চিকেন", "fried", "ফ্রাইড", "grill", "গ্রিল"),
        "soup" to listOf("soup", "স্যুপ"),
        "tea" to listOf("tea", "চা", "cha", "singara", "শিঙ্গাড়া", "coffee"),
        "pasta" to listOf("pasta", "পাস্তা"),
    )

    private fun normalize(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw.lowercase()) {
            sb.append(bnDigits[ch] ?: ch)
        }
        return sb.toString()
    }

    private fun extractQuantity(clause: String): Int {
        val m = Regex("""(\d+)""").find(clause)
        val n = m?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
        return n.coerceIn(1, 20)
    }

    fun parse(rawText: String, scopedVendorId: String? = null, i18n: I18nState? = null): ParsedMessageIntent? {
        val text = normalize(rawText).trim()
        if (text.length < 2) return null

        // 1. Scoped or matched Food Shop order
        val scopedVendor = scopedVendorId?.let { DeliveryCatalog.vendorById(it) }
        val candidateVendors = if (scopedVendor != null) {
            listOf(scopedVendor)
        } else {
            DeliveryCatalog.foodVendors
        }

        // Check if text explicitly mentions a food vendor name or food keywords
        val shopOrder = parseShopOrder(text, candidateVendors, scopedVendor != null)
        if (shopOrder != null) return shopOrder

        // 2. Service Work + Add-ins match (skipped if explicitly scoped to a food shop and didn't match)
        if (scopedVendor == null) {
            parseServiceWork(text, i18n)?.let { return it }
            parseRentListing(text)?.let { return it }
        }

        return null
    }

    private fun scoreItemMatch(clause: String, item: DeliveryMenuItem): Int {
        val haystack = "${item.nameEn} ${item.nameBn} ${item.categoryTag}".lowercase()
        var score = 0
        val tokens = clause.split(Regex("""[\s,+.&/]+""")).filter { it.length >= 2 }
        for (tok in tokens) {
            if (tok.all { it.isDigit() }) continue
            if (haystack.contains(tok)) score += 3
            for ((canonical, variants) in synonymAliases) {
                if (variants.any { tok.contains(it) || it == tok }) {
                    if (haystack.contains(canonical) || variants.any { haystack.contains(it) }) {
                        score += 5
                    }
                }
            }
        }
        return score
    }

    private fun parseShopOrder(
        text: String,
        vendors: List<DeliveryVendor>,
        forceScopedFallback: Boolean,
    ): ParsedMessageIntent.ShopFoodOrder? {
        val clauses = text.split(Regex("""[,+&]|(\band\b)|(এবং)|(আর)"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        // Pick best matching vendor if multiple vendors exist
        val chosenVendor = if (vendors.size == 1) {
            vendors.first()
        } else {
            vendors.maxByOrNull { v ->
                var s = 0
                val vName = "${v.nameEn} ${v.nameBn} ${v.cuisines.joinToString(" ")}".lowercase()
                text.split(Regex("""\s+""")).filter { it.length >= 3 }.forEach { w ->
                    if (vName.contains(w)) s += 6
                }
                for (clause in clauses) {
                    val bestItemScore = v.items.maxOfOrNull { scoreItemMatch(clause, it) } ?: 0
                    if (bestItemScore > 0) s += bestItemScore
                }
                s
            }?.takeIf { v ->
                val best = clauses.maxOfOrNull { c -> v.items.maxOfOrNull { scoreItemMatch(c, it) } ?: 0 } ?: 0
                val nameMatched = text.contains(v.nameEn.split(" ").first().lowercase())
                best >= 3 || nameMatched
            } ?: return null
        }

        val matchedLines = mutableListOf<CartLine>()
        for (clause in clauses) {
            var bestItem: DeliveryMenuItem? = null
            var bestScore = 0
            for (item in chosenVendor.items) {
                val sc = scoreItemMatch(clause, item)
                if (sc > bestScore) {
                    bestScore = sc
                    bestItem = item
                }
            }
            if (bestItem != null && bestScore >= 3) {
                val qty = extractQuantity(clause)
                val existingIdx = matchedLines.indexOfFirst { it.item.id == bestItem.id }
                if (existingIdx >= 0) {
                    val cur = matchedLines[existingIdx]
                    matchedLines[existingIdx] = cur.copy(qty = (cur.qty + qty).coerceAtMost(20))
                } else {
                    matchedLines.add(CartLine(vendorId = chosenVendor.id, item = bestItem, qty = qty))
                }
            }
        }

        if (matchedLines.isEmpty()) {
            val looksLikeOrder = forceScopedFallback ||
                text.contains("order") || text.contains("অর্ডার") ||
                text.contains(chosenVendor.nameEn.split(" ").first().lowercase())
            if (looksLikeOrder && chosenVendor.items.isNotEmpty()) {
                val qty = extractQuantity(text)
                val topItem = chosenVendor.items.firstOrNull { it.isPopular } ?: chosenVendor.items.first()
                matchedLines.add(CartLine(vendorId = chosenVendor.id, item = topItem, qty = qty))
            } else {
                return null
            }
        }

        val subtotal = matchedLines.sumOf { it.item.price * it.qty }
        val fee = chosenVendor.deliveryFee
        return ParsedMessageIntent.ShopFoodOrder(
            vendor = chosenVendor,
            lines = matchedLines,
            subtotal = subtotal,
            deliveryFee = fee,
            total = subtotal + fee
        )
    }

    private fun parseServiceWork(text: String, i18n: I18nState?): ParsedMessageIntent.ServiceWorkOrder? {
        val workKeywords = mapOf(
            "work_ac_servicing" to listOf("ac", "এসি", "air condition", "cooling"),
            "work_fan_wiring" to listOf("fan", "ফ্যান", "electric", "ইলেকট্রিক", "wiring", "switch", "light"),
            "work_plumbing_fix" to listOf("plumb", "প্লাম্ব", "tap", "কল", "leak", "pipe", "পাইপ", "sink"),
            "work_deep_cleaning" to listOf("clean", "ক্লিন", "পরিষ্কার", "sofa", "সোফা", "water tank"),
            "work_fridge_oven" to listOf("fridge", "ফ্রিজ", "oven", "ওভেন", "microwave"),
            "work_painting" to listOf("paint", "রঙ", "damp", "ড্যাম্প"),
            "work_paperwork" to listOf("paper", "কাগজ", "nid", "passport", "license"),
        )

        val matchedWork = ServiceWorkCatalog.works.firstOrNull { w ->
            val keys = workKeywords[w.id] ?: emptyList()
            keys.any { text.contains(it) } ||
                text.contains(w.titleEn.lowercase()) ||
                text.contains(w.titleBn)
        } ?: return null

        val selectedAddOns = matchedWork.addOns.mapNotNull { addOn ->
            val hay = "${addOn.nameEn} ${addOn.nameBn} ${addOn.descEn}".lowercase()
            val hit = when {
                (text.contains("foam") || text.contains("ফোম") || text.contains("jet")) && hay.contains("foam") -> true
                (text.contains("gas") || text.contains("গ্যাস")) && hay.contains("gas") -> true
                (text.contains("drain") || text.contains("পাইপ")) && hay.contains("drain") -> true
                (text.contains("kitchen") || text.contains("রান্নাঘর")) && hay.contains("kitchen") -> true
                (text.contains("sofa") || text.contains("সোফা")) && hay.contains("sofa") -> true
                (text.contains("bathroom") || text.contains("বাথরুম")) && hay.contains("bathroom") -> true
                addOn.nameEn.lowercase().split(" ").any { tok -> tok.length >= 4 && text.contains(tok) } -> true
                else -> false
            }
            if (hit) SelectedAddOnQty(addOn, 1) else null
        }

        val prep = buildList {
            if (i18n != null) addAll(matchedWork.basePrepTools(i18n)) else addAll(matchedWork.basePrepToolsEn)
            selectedAddOns.forEach { sel ->
                add(if (i18n != null) sel.addOn.prepTool(i18n) else sel.addOn.prepToolEn)
            }
        }.distinct()

        val total = matchedWork.basePrice + selectedAddOns.sumOf { it.addOn.price * it.qty }
        return ParsedMessageIntent.ServiceWorkOrder(
            work = matchedWork,
            addOns = selectedAddOns,
            prepTools = prep,
            total = total
        )
    }

    private fun parseRentListing(text: String): ParsedMessageIntent.RentListingMatch? {
        val isRent = listOf("rent", "ভাড়া", "office", "অফিস", "flat", "ফ্ল্যাট", "shop", "দোকান", "room", "রুম", "sublet")
            .any { text.contains(it) }
        if (!isRent) return null

        val listings = RentStore.allLocalListings()
        if (listings.isEmpty()) return null

        val target = listings.firstOrNull { l ->
            text.contains(l.propertyType) ||
                text.contains(l.areaName.lowercase()) ||
                (l.propertyType == "office" && text.contains("অফিস")) ||
                (l.propertyType == "flat" && text.contains("ফ্ল্যাট")) ||
                (l.propertyType == "shop" && text.contains("দোকান"))
        } ?: listings.first()

        val monthsMatch = Regex("""(\d+)\s*(month|months|mon|মাস)""").find(text)
        val months = monthsMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(target.minMonths, 36)
            ?: target.minMonths
        return ParsedMessageIntent.RentListingMatch(listing = target, months = months)
    }
}
