package com.janata.servicepoint.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import java.text.DecimalFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val LightColors = lightColorScheme(
    primary = Emerald700,
    onPrimary = Color.White,
    primaryContainer = Emerald200,
    onPrimaryContainer = ForestDeep,
    secondary = SageSecondary,
    onSecondary = Color.White,
    secondaryContainer = Emerald200,
    onSecondaryContainer = Color(0xFF153719),
    tertiary = Color(0xFF506300),
    onTertiary = Color.White,
    tertiaryContainer = ElectricLime,
    onTertiaryContainer = OnElectricLime,
    // Stitch light surfaces: off-white canvas, pure-white cards, soft neutral containers.
    background = StitchCanvas,
    onBackground = StitchInk,
    surface = Color.White,
    onSurface = StitchInk,
    surfaceVariant = Color(0xFFF1F4EF),
    onSurfaceVariant = Color(0xFF3E4A3E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F4EF),
    surfaceContainer = Color(0xFFECEFEA),
    surfaceContainerHigh = Color(0xFFE6E9E4),
    surfaceContainerHighest = Color(0xFFE0E3DE),
    // Stitch hairline border (light-outline-variant #BDCABB) is the card/input border.
    outline = StitchHairline,
    outlineVariant = Color(0xFFE0E3DE),
    inverseSurface = Color(0xFF2B322B),
    inverseOnSurface = Color(0xFFECF3E7),
    inversePrimary = Emerald400,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerSoft,
    onErrorContainer = Color(0xFF93000A),
)

/**
 * Default look: a minimal dark app body with Janata's emerald as the brand colour
 * (solid emerald header and buttons, near-black canvas, dark cards, white text).
 */
private val DarkColors = darkColorScheme(
    primary = Emerald600,                 // brand fill: buttons, selected tabs, header
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0F3D1E),
    onPrimaryContainer = Emerald200,
    secondary = SageDark,
    onSecondary = Color(0xFF153719),
    secondaryContainer = Color(0xFF26302A),
    onSecondaryContainer = Color(0xFFCDE8CA),
    tertiary = ElectricLime,
    onTertiary = OnElectricLime,
    tertiaryContainer = Color(0xFF3A4500),
    onTertiaryContainer = Color(0xFFE4FF8A),
    background = MinimalCanvas,
    onBackground = Color(0xFFF2F2F2),
    surface = MinimalSurface,
    onSurface = Color(0xFFF2F2F2),
    surfaceVariant = MinimalSurfaceHigh,
    onSurfaceVariant = Color(0xFFB4B4BC),
    surfaceContainerLowest = Color(0xFF0C0C0F),
    surfaceContainerLow = MinimalSurface,
    surfaceContainer = Color(0xFF222227),
    surfaceContainerHigh = MinimalSurfaceHigh,
    surfaceContainerHighest = Color(0xFF34343B),
    outline = Color(0xFF4A4A52),
    outlineVariant = Color(0xFF2C2C32),
    inverseSurface = Color(0xFFF2F2F2),
    inverseOnSurface = Color(0xFF1C1C21),
    inversePrimary = Emerald700,
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3B0000),
    errorContainer = Color(0xFF5C1414),
    onErrorContainer = Color(0xFFFFDAD6),
)

data class I18nState(
    val lang: String = "bn",
    val isDark: Boolean = false,
    val setLang: (String) -> Unit = {},
    val toggleDark: () -> Unit = {},
) {
    fun t(en: String, bn: String): String = if (lang == "en") en else bn

    fun statusLabel(status: String): String = when (status) {
        "requested" -> t("Requested", "অনুরোধ করা হয়েছে")
        "assigned" -> t("Worker assigned", "কর্মী নিয়োগ হয়েছে")
        "on_the_way" -> t("On the way", "রওনা দিয়েছেন")
        "in_progress" -> t("Work in progress", "কাজ চলছে")
        "completed" -> t("Completed", "সম্পন্ন")
        "cancelled" -> t("Cancelled", "বাতিল")
        "open" -> t("Open", "খোলা")
        "resolved" -> t("Resolved", "সমাধান হয়েছে")
        "rejected" -> t("Rejected", "বাতিল")
        "paid" -> t("Paid", "পরিশোধিত")
        "unpaid" -> t("Unpaid", "অপরিশোধিত")
        "active" -> t("Active", "সক্রিয়")
        "blocked" -> t("Blocked", "ব্লক করা")
        "pending" -> t("Waiting approval", "অনুমোদনের অপেক্ষায়")
        "approved" -> t("Live", "প্রকাশিত")
        "rented" -> t("Rented", "ভাড়া হয়ে গেছে")
        "archived" -> t("Deleted", "মুছে ফেলা")
        "placed" -> t("Order placed", "অর্ডার গৃহীত")
        "preparing" -> t("Preparing", "প্রস্তুত হচ্ছে")
        "delivered" -> t("Delivered", "ডেলিভারি সম্পন্ন")
        "owner_approved" -> t("Owner approved", "মালিক অনুমোদিত")
        "agreement_ready" -> t("Agreement ready", "চুক্তি প্রস্তুত")
        "active_lease" -> t("Active lease", "ভাড়া চলমান")
        else -> status
    }

    fun rentTypeLabel(type: String): String = when (type) {
        "flat" -> t("Flat", "ফ্ল্যাট")
        "house" -> t("House", "বাড়ি")
        "room" -> t("Room", "রুম")
        "sublet" -> t("Sublet", "সাবলেট")
        "shop" -> t("Shop", "দোকান")
        "office" -> t("Office", "অফিস")
        else -> type
    }

    fun tenantLabel(tenant: String): String = when (tenant) {
        "family" -> t("Family", "পরিবার")
        "bachelor" -> t("Bachelor", "ব্যাচেলর")
        "office" -> t("Office / Commercial", "অফিস / বাণিজ্যিক")
        "any" -> t("Anyone", "যে কেউ")
        else -> tenant
    }
}

val LocalI18n = staticCompositionLocalOf { I18nState() }

@Composable
fun JanataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    lang: String = "bn",
    onSetLang: (String) -> Unit = {},
    onToggleDark: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val i18n = I18nState(
        lang = lang,
        isDark = darkTheme,
        setLang = onSetLang,
        toggleDark = onToggleDark
    )
    CompositionLocalProvider(LocalI18n provides i18n) {
        MaterialTheme(
            colorScheme = colors,
            typography = if (lang == "en") JanataTypography else JanataTypographyBn,
            content = content
        )
    }
}

private val moneyFormat = DecimalFormat("#,##,##0.##")
private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM, hh:mm a", Locale.ENGLISH)

fun formatMoney(raw: Any?): String {
    if (raw == null) return "—"
    val s = raw.toString().trim()
    if (s.isEmpty() || s == "null") return "—"
    val n = s.toDoubleOrNull() ?: return "৳$s"
    return "৳${moneyFormat.format(n)}"
}

fun formatPriceRule(
    type: String?,
    min: String?,
    max: String?,
    i18n: I18nState
): String {
    return when (type) {
        "fixed" -> formatMoney(min)
        "range" -> "${formatMoney(min)} – ${formatMoney(max)}"
        else -> i18n.t(
            "Visit ${formatMoney(min)}, final after inspection",
            "ভিজিট ${formatMoney(min)}, পরীক্ষার পর চূড়ান্ত দাম"
        )
    }
}

fun formatWhen(iso: String?): String {
    if (iso.isNullOrBlank() || iso == "null") return "—"
    return try {
        val inst = Instant.parse(iso)
        dateTimeFormatter.format(inst.atZone(ZoneId.systemDefault()))
    } catch (_: Exception) {
        iso.take(16).replace('T', ' ')
    }
}
