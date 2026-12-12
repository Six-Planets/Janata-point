package com.janata.servicepoint.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janata.servicepoint.ui.theme.CharcoalDock
import com.janata.servicepoint.ui.theme.ElectricLime
import com.janata.servicepoint.ui.theme.ForestDeep
import com.janata.servicepoint.ui.theme.MonoNumbers
import com.janata.servicepoint.ui.theme.OnElectricLime
import com.janata.servicepoint.ui.theme.OnStitchMint
import com.janata.servicepoint.ui.theme.StitchMint

/*
 * Stitch design-system building blocks (Stitch project 235160797687054256).
 * Flat surfaces, hairline borders, forest-deep editorial blocks, charcoal docks with electric-lime CTAs.
 */

/** Electric-lime status badge, e.g. "0% FEE", "TOP PICK". */
@Composable
fun LimeBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(ElectricLime)
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = OnElectricLime, maxLines = 1)
    }
}

/** Red promo badge (Stitch light-error), e.g. "20% OFF". */
@Composable
fun PromoBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.error)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onError, maxLines = 1)
    }
}

/** Mint chip (Stitch secondary-container), e.g. "5 add-ins", or an added prep tool. */
@Composable
fun MintChip(text: String, modifier: Modifier = Modifier, outlined: Boolean = false) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (outlined) MaterialTheme.colorScheme.surface else StitchMint)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = if (outlined) MaterialTheme.colorScheme.onSurface else OnStitchMint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Money in the Stitch mono token, optional strikethrough original. */
@Composable
fun PriceText(
    amount: String,
    modifier: Modifier = Modifier,
    original: String? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    style: TextStyle = MonoNumbers,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        Text(amount, style = style, color = color, maxLines = 1)
        if (original != null) {
            Text(
                original,
                style = MonoNumbers.copy(fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Normal),
                textDecoration = TextDecoration.LineThrough,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/** Section header: headline + optional trailing action. */
@Composable
fun StitchSectionTitle(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
        if (action != null) {
            Text(
                action,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = if (onAction != null) Modifier.clickable(onClick = onAction) else Modifier
            )
        }
    }
}

/** Forest-deep editorial block (promo / hero). */
@Composable
fun ForestBlock(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(ForestDeep)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

/** Lime pill button (primary conversion CTA). */
@Composable
fun LimeButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (enabled) ElectricLime else ElectricLime.copy(alpha = 0.5f))
            .clickable(enabled = enabled && !busy, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = OnElectricLime, strokeWidth = 2.dp)
        } else {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = OnElectricLime, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, color = OnElectricLime, maxLines = 1)
        }
    }
}

/** Sticky charcoal dock: caption + amount + sub on the left, lime CTA on the right. */
@Composable
fun CharcoalDockBar(
    caption: String,
    amount: String,
    sub: String?,
    cta: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .shadow(12.dp, CircleShape)
            .clip(CircleShape)
            .background(CharcoalDock)
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(caption, style = MaterialTheme.typography.labelSmall, color = StitchMint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(amount, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 1)
                if (sub != null) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = StitchMint, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 3.dp))
                }
            }
        }
        LimeButton(text = cta, onClick = onClick, icon = icon, enabled = enabled, busy = busy)
    }
}

/** Compact charcoal info strip (e.g. "Pay ৳900 cash after the work"). */
@Composable
fun CharcoalInfoStrip(text: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(CharcoalDock)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

/** Round quantity stepper (Stitch stepper-small). */
@Composable
fun StitchStepper(qty: Int, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(enabled = qty > 0, onClick = onMinus),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Remove, contentDescription = "Decrease", modifier = Modifier.size(16.dp)) }
        Text("$qty", style = MonoNumbers, modifier = Modifier.width(16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onPlus),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Add, contentDescription = "Increase", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp)) }
    }
}

/** 4-column metric strip between hairlines (rating · time · price · trust). */
@Composable
fun MetricStrip(items: List<Triple<ImageVector?, String, String>>, modifier: Modifier = Modifier, iconTint: (Int) -> Color = { Color.Unspecified }) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            items.forEachIndexed { i, (icon, value, label) ->
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (icon != null) {
                            val t = iconTint(i)
                            Icon(icon, contentDescription = null, tint = if (t == Color.Unspecified) MaterialTheme.colorScheme.primary else t, modifier = Modifier.size(15.dp))
                        }
                        Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    }
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
    }
}

/** Prep-tool chips: base tools outlined, added tools mint. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrepToolChips(base: List<String>, added: List<String>, modifier: Modifier = Modifier) {
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        base.forEach { MintChip(it, outlined = true) }
        added.forEach { MintChip(it) }
    }
}

/** Card header row: emerald icon + title (+ trailing label). */
@Composable
fun IconTitleRow(icon: ImageVector, title: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}

/** Label/amount line for bills. */
@Composable
fun BillLine(label: String, amount: String, bold: Boolean = false, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            amount,
            style = if (bold) MonoNumbers.copy(fontSize = 16.sp) else MonoNumbers,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Thin multi-segment progress (Stitch order cards). */
@Composable
fun SegmentProgress(steps: List<String>, current: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            steps.indices.forEach { i ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (i <= current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            steps.forEachIndexed { i, s ->
                Text(
                    s,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (i == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** Generic Stitch row helper used by docks/cards. */
@Composable
fun StitchRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

/**
 * Stitch order card: mono code + status chip, title + amount, optional thin step progress,
 * and a right-aligned action pill under a hairline.
 */
@Composable
fun StitchOrderCard(
    code: String,
    status: String,
    title: String,
    sub: String,
    amount: String?,
    onClick: () -> Unit,
    steps: List<String>? = null,
    currentStep: Int = 0,
    action: String? = null,
    actionPrimary: Boolean = true,
) {
    JanataCard(onClick = onClick, padding = 16.dp) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(code, style = MonoNumbers, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            StatusPill(status = status)
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (amount != null) Text(amount, style = MonoNumbers, color = MaterialTheme.colorScheme.onSurface)
        }
        if (steps != null) {
            Spacer(Modifier.height(10.dp))
            SegmentProgress(steps, currentStep)
        }
        if (action != null) {
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (actionPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClick = onClick)
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    Text(action, style = MaterialTheme.typography.labelMedium, color = if (actionPrimary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/**
 * Photos from the Stitch design (Stitch project 235160797687054256), bundled as compressed WebP
 * in res/drawable-nodpi. Each lookup returns null when no photo fits, so callers fall back to an icon.
 */
object StitchPhotos {
    val technician = com.janata.servicepoint.R.drawable.photo_avatar_technician

    /** Service-work category id ("ac", "electrical", "cleaning", …). */
    fun forWorkCategory(categoryId: String): Int? = when (categoryId) {
        "ac" -> com.janata.servicepoint.R.drawable.photo_hero_ac_service
        "electrical" -> com.janata.servicepoint.R.drawable.photo_service_electrical
        "cleaning" -> com.janata.servicepoint.R.drawable.photo_service_cleaning
        else -> null
    }

    /** Add-in id (e.g. "ac_cleaning" foam/jet wash). */
    fun forAddOn(addOnId: String): Int? = when (addOnId) {
        "ac_cleaning", "ac_outdoor_wash" -> com.janata.servicepoint.R.drawable.photo_addin_foam_wash
        else -> null
    }

    /** Backend catalog service, matched by its English name. */
    fun forServiceName(nameEn: String): Int? {
        val n = nameEn.lowercase()
        return when {
            "ac" in n.split(" ", "/", "&") || "air con" in n -> com.janata.servicepoint.R.drawable.photo_hero_ac_service
            listOf("fan", "electric", "wiring", "switch").any { it in n } -> com.janata.servicepoint.R.drawable.photo_service_electrical
            "clean" in n -> com.janata.servicepoint.R.drawable.photo_service_cleaning
            else -> null
        }
    }

    /** Food by cuisine/category tag. */
    fun forFoodTag(tag: String): Int? = when (tag) {
        "biryani" -> com.janata.servicepoint.R.drawable.photo_food_kacchi
        "khichuri" -> com.janata.servicepoint.R.drawable.photo_food_khichuri
        else -> null
    }

    /** Restaurant: by vendor id, else by its first cuisine. */
    fun forVendor(vendorId: String, cuisines: List<String>): Int? = when (vendorId) {
        "fv_kacchi" -> com.janata.servicepoint.R.drawable.photo_food_kacchi
        "fv_shonar" -> com.janata.servicepoint.R.drawable.photo_food_khichuri
        else -> cuisines.firstNotNullOfOrNull { forFoodTag(it) }
    }

    /** Rental placeholder when the owner uploaded no photo. */
    fun forRentType(propertyType: String): Int =
        if (propertyType in listOf("office", "shop")) com.janata.servicepoint.R.drawable.photo_rent_office
        else com.janata.servicepoint.R.drawable.photo_rent_flat
}

/** Rounded photo thumbnail with an icon/emoji fallback on mint. */
@Composable
fun PhotoThumb(
    photo: Int?,
    modifier: Modifier = Modifier,
    corner: androidx.compose.ui.unit.Dp = 16.dp,
    fallbackIcon: ImageVector? = null,
    fallbackEmoji: String? = null,
) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(corner)).background(StitchMint),
        contentAlignment = Alignment.Center
    ) {
        when {
            photo != null -> androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(photo),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            fallbackIcon != null -> Icon(fallbackIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            fallbackEmoji != null -> Text(fallbackEmoji, fontSize = 28.sp)
        }
    }
}
