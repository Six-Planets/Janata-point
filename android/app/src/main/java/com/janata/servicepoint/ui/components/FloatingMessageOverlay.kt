package com.janata.servicepoint.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.janata.servicepoint.data.AppEventHub
import com.janata.servicepoint.data.ChatAndMessageStore
import com.janata.servicepoint.data.DeliveryCatalog
import com.janata.servicepoint.data.DeliveryStore
import com.janata.servicepoint.data.MessageOrderItem
import com.janata.servicepoint.data.ParsedMessageIntent
import com.janata.servicepoint.data.ServiceWorkStore
import com.janata.servicepoint.data.SmartOrderParser
import com.janata.servicepoint.ui.theme.ElectricLime
import com.janata.servicepoint.ui.theme.Emerald600
import com.janata.servicepoint.ui.theme.Emerald700
import com.janata.servicepoint.ui.theme.HeroEmeraldBrush
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.OnElectricLime
import com.janata.servicepoint.ui.theme.PromoRose
import com.janata.servicepoint.ui.theme.Royal600
import com.janata.servicepoint.ui.theme.SuccessGreen
import com.janata.servicepoint.ui.theme.formatMoney
import com.janata.servicepoint.ui.theme.formatWhen
import kotlinx.coroutines.launch

/**
 * Persistent Messenger-style floating bubble button sitting on Customer screens.
 */
@Composable
fun FloatingMessageFab(
    chatCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        shadowElevation = 10.dp,
        color = Emerald700,
        modifier = modifier.size(60.dp)
    ) {
        Box(
            modifier = Modifier.background(HeroEmeraldBrush),
            contentAlignment = Alignment.Center
        ) {
            BadgedBox(
                badge = {
                    if (chatCount > 0) {
                        Badge(containerColor = ElectricLime, contentColor = OnElectricLime) {
                            Text(if (chatCount > 9) "9+" else "$chatCount")
                        }
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Chat,
                    contentDescription = "Floating Message",
                    tint = Color.White,
                    modifier = Modifier.size(27.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatingMessageSheet(
    senderName: String,
    senderPhone: String,
    onOpenDeliveryOrder: (String) -> Unit,
    onOpenWorkJob: (String) -> Unit,
    onOpenRentListing: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val i18n = LocalI18n.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var activeTab by remember(AppEventHub.preselectedTab) { mutableStateOf(AppEventHub.preselectedTab) }
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var sentBanner by remember { mutableStateOf<MessageOrderItem?>(null) }

    val scopedVendor = AppEventHub.preselectedVendorId?.let { DeliveryCatalog.vendorById(it) }
    val parsed = remember(text, scopedVendor?.id, i18n.lang) {
        SmartOrderParser.parse(text, scopedVendorId = scopedVendor?.id, i18n = i18n)
    }

    LaunchedEffect(Unit) {
        runCatching { ChatAndMessageStore.refreshMessageOrders() }
    }

    val activeFoodChats = DeliveryStore.orders.filter { it.status != "placed" }
    val activeWorkChats = ServiceWorkStore.jobs.filter { it.status != "requested" }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sheet Title Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = i18n.t("Floating Message & Auto-Order", "ফ্লোটিং মেসেজ ও অটো-অর্ডার"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = i18n.t(
                            "Type an order for instant shop checkout or chat with rider/worker",
                            "দোকানের নাম বা খাবার লিখে সরাসরি অটো-অর্ডার করুন বা রাইডার-কর্মীর সাথে কথা বলুন"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Royal600.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = Royal600, modifier = Modifier.size(13.dp))
                        Text("FB Ready", style = MaterialTheme.typography.labelSmall, color = Royal600, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Tab switcher: Auto-Order Message | Live Rider & Worker Chats
            SegmentedPills(
                options = listOf(
                    "order" to "⚡ ${i18n.t("Auto-Order", "অটো-অর্ডার")}",
                    "chats" to "💬 ${i18n.t("Live Chats", "লাইভ চ্যাট")} (${activeFoodChats.size + activeWorkChats.size})"
                ),
                selected = activeTab,
                onSelect = { activeTab = it }
            )

            if (activeTab == "chats") {
                if (activeFoodChats.isEmpty() && activeWorkChats.isEmpty()) {
                    EmptyStateBox(
                        icon = Icons.AutoMirrored.Rounded.Chat,
                        title = i18n.t("No active rider/worker chats yet", "এখনো কোনো রাইডার বা কর্মীর চ্যাট নেই"),
                        subtitle = i18n.t(
                            "Place any Food or Service order — a rider/technician is assigned automatically in seconds so you can chat live.",
                            "খাবার বা সার্ভিস অর্ডার দিন — কয়েক সেকেন্ডেই রাইডার/কর্মী যুক্ত হয়ে লাইভ চ্যাট চালু হবে।"
                        )
                    )
                } else {
                    activeFoodChats.forEach { order ->
                        val lastMsg = ChatAndMessageStore.messagesFor("food_delivery", order.id).lastOrNull()?.body
                            ?: i18n.t("Rider Rafiqul Islam · Tap to chat", "রাইডার রফিকুল ইসলাম · চ্যাট করতে ট্যাপ করুন")
                        JanataCard(
                            onClick = {
                                onDismiss()
                                onOpenDeliveryOrder(order.id)
                            },
                            padding = 14.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AvatarBadge(url = null, name = "Rafiqul Islam", size = 40.dp)
                                    Column {
                                        Text(
                                            text = "🛵 Rafiq · ${order.vendorName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = lastMsg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                StatusPill(status = order.status)
                            }
                        }
                    }
                    activeWorkChats.forEach { job ->
                        val lastMsg = ChatAndMessageStore.messagesFor("service_work", job.id).lastOrNull()?.body
                            ?: i18n.t("Technician Karim · Tap to chat", "কর্মী করিম · চ্যাট করতে ট্যাপ করুন")
                        JanataCard(
                            onClick = {
                                onDismiss()
                                onOpenWorkJob(job.id)
                            },
                            padding = 14.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AvatarBadge(url = null, name = "Karim Ahmed", size = 40.dp)
                                    Column {
                                        Text(
                                            text = "🧰 Karim · ${job.workTitle}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = lastMsg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                StatusPill(status = job.status)
                            }
                        }
                    }
                }
                return@Column
            }

            // Tab 1: Auto-Order Message Box
            if (scopedVendor != null) {
                Surface(
                    shape = CircleShape,
                    color = PromoRose.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${scopedVendor.emoji} ${i18n.t("Shop", "দোকান")}: ${scopedVendor.name(i18n)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = PromoRose,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = { AppEventHub.clearVendorScope() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear shop", tint = PromoRose, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }

            // Quick Smart Suggestion Chips (tailored to shop if opened inside a shop!)
            val quickExamples = if (scopedVendor != null) {
                scopedVendor.items.take(3).map { "2 ${it.nameEn.split("(").first().trim()}" }
            } else {
                listOf(
                    "2 Kacchi & 1 Borhani",
                    "AC servicing + foam cleaning",
                    "2 Smash Burger",
                    "Office rent 3 months"
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickExamples.forEach { sample ->
                    Surface(
                        onClick = { text = sample },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = "⚡ $sample",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(i18n.t("Type what you want to order", "কী অর্ডার করবেন লিখুন")) },
                placeholder = {
                    Text(
                        i18n.t(
                            "e.g. 2 Basmati Mutton Kacchi and 1 Borhani...",
                            "যেমন: ২টা কাচ্চি ও ১টা বোরহানি, অথবা এসি সার্ভিসিং..."
                        )
                    )
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Live Automatic Shop / Service / Rent Order Detection Card
            AnimatedVisibility(visible = parsed != null) {
                when (val intent = parsed) {
                    is ParsedMessageIntent.ShopFoodOrder -> {
                        JanataCard(
                            padding = 14.dp,
                            containerColor = Emerald600.copy(alpha = 0.1f),
                            borderColor = Emerald600.copy(alpha = 0.4f)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Emerald700, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${intent.vendor.emoji} ${i18n.t("Auto-Order Ready from", "অটো-অর্ডার প্রস্তুত:")} ${intent.vendor.name(i18n)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Emerald700,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            intent.lines.forEach { line ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${line.qty}× ${line.item.name(i18n)}", style = MaterialTheme.typography.bodySmall)
                                    Text(formatMoney(line.item.price * line.qty), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(i18n.t("Delivery fee + Total", "ডেলিভারি সহ সর্বমোট"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(formatMoney(intent.total), style = MaterialTheme.typography.titleMedium, color = Emerald700, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    if (sending) return@Button
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    scope.launch {
                                        sending = true
                                        val note = "[Auto-Order] ${text.trim()}"
                                        val order = DeliveryStore.placeDirectOrder(
                                            vendor = intent.vendor,
                                            lines = intent.lines,
                                            note = note
                                        )
                                        runCatching {
                                            ChatAndMessageStore.submitMessageOrder(
                                                category = "food",
                                                messageText = "[Auto-Order ${order.code} @ ${intent.vendor.nameEn}] ${text.trim()}",
                                                senderName = senderName,
                                                senderPhone = senderPhone
                                            )
                                        }
                                        text = ""
                                        sending = false
                                        onDismiss()
                                        onOpenDeliveryOrder(order.id)
                                    }
                                },
                                enabled = !sending,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${i18n.t("Auto-Order Now", "এখনই অটো-অর্ডার করুন")} · ${formatMoney(intent.total)}",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    is ParsedMessageIntent.ServiceWorkOrder -> {
                        JanataCard(
                            padding = 14.dp,
                            containerColor = Emerald600.copy(alpha = 0.1f),
                            borderColor = Emerald600.copy(alpha = 0.4f)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Emerald700, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${intent.work.emoji} ${i18n.t("Auto-Order Work:", "সার্ভিস অটো-অর্ডার:")} ${intent.work.title(i18n)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Emerald700,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "🧰 ${intent.prepTools.size} ${i18n.t("prep tools included", "প্রস্তুতি টুল যুক্ত")} · ${
                                    if (intent.addOns.isEmpty()) i18n.t("Base job", "মূল কাজ")
                                    else intent.addOns.joinToString(", ") { it.addOn.name(i18n) }
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    if (sending) return@Button
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    scope.launch {
                                        sending = true
                                        val job = ServiceWorkStore.placeJobOrder(
                                            work = intent.work,
                                            selectedAddOns = intent.addOns,
                                            prepTools = intent.prepTools,
                                            total = intent.total,
                                            address = DeliveryStore.selectedAddress,
                                            location = DeliveryStore.selectedLocation,
                                            scheduledText = i18n.t("As soon as possible", "যত দ্রুত সম্ভব"),
                                            note = "[Message Auto-Order] ${text.trim()}",
                                            i18n = i18n
                                        )
                                        runCatching {
                                            ChatAndMessageStore.submitMessageOrder(
                                                category = "service",
                                                messageText = "[Auto-Order ${job.code} · ${intent.work.titleEn}] ${text.trim()}",
                                                senderName = senderName,
                                                senderPhone = senderPhone
                                            )
                                        }
                                        text = ""
                                        sending = false
                                        onDismiss()
                                        onOpenWorkJob(job.id)
                                    }
                                },
                                enabled = !sending,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${i18n.t("Auto-Order Work", "কাজ অটো-অর্ডার করুন")} · ${formatMoney(intent.total)}",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    is ParsedMessageIntent.RentListingMatch -> {
                        JanataCard(
                            padding = 14.dp,
                            containerColor = Royal600.copy(alpha = 0.08f),
                            borderColor = Royal600.copy(alpha = 0.35f)
                        ) {
                            Text(
                                text = "${intent.listing.emoji} ${intent.listing.title(i18n)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = Royal600,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${formatMoney(intent.listing.rentAmount)}/mo · ${intent.months} ${i18n.t("months", "মাস")} · ৳0 ${i18n.t("Platform Fee", "প্ল্যাটফর্ম ফি")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    onDismiss()
                                    onOpenRentListing(intent.listing.id)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(i18n.t("Open Property & Book Monthly (0% Fee)", "বিস্তারিত দেখে মাসিক ভাড়া নিন"))
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    null -> {}
                }
            }

            // Standard Message Order Send Button (always available -> Admin + FB Page unified inbox)
            OutlinedButton(
                onClick = {
                    if (text.isBlank() || sending) return@OutlinedButton
                    scope.launch {
                        sending = true
                        val cat = when {
                            scopedVendor != null || parsed is ParsedMessageIntent.ShopFoodOrder -> "food"
                            parsed is ParsedMessageIntent.ServiceWorkOrder -> "service"
                            parsed is ParsedMessageIntent.RentListingMatch -> "rent"
                            else -> "general"
                        }
                        val saved = ChatAndMessageStore.submitMessageOrder(
                            category = cat,
                            messageText = text,
                            senderName = senderName,
                            senderPhone = senderPhone
                        )
                        sentBanner = saved
                        text = ""
                        sending = false
                    }
                },
                enabled = text.isNotBlank() && !sending,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (sending) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(i18n.t("Send as Message Order to Team", "টিমের ইনবক্সে মেসেজ অর্ডার পাঠান"))
                }
            }

            AnimatedVisibility(visible = sentBanner != null) {
                sentBanner?.let { s ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SuccessGreen.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                            Text(
                                text = i18n.t(
                                    "Saved ${s.code}! Admin can view & reply in real time.",
                                    "${s.code} সংরক্ষণ হয়েছে! অ্যাডমিন এখনই দেখতে ও উত্তর দিতে পারবেন।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = SuccessGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (ChatAndMessageStore.messageOrders.isNotEmpty()) {
                Text(
                    text = i18n.t("Recent Message Orders", "সাম্প্রতিক মেসেজ অর্ডার"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                MessageOrdersList(limit = 3)
            }
        }
    }
}

@Composable
fun MessageOrdersList(
    limit: Int = 50,
    onOpenFloatingSheet: (() -> Unit)? = null,
) {
    val i18n = LocalI18n.current
    val items = ChatAndMessageStore.messageOrders.take(limit)
    if (items.isEmpty()) {
        EmptyStateBox(
            icon = Icons.AutoMirrored.Rounded.Chat,
            title = i18n.t("No message orders yet", "এখনো কোনো মেসেজ অর্ডার নেই"),
            subtitle = i18n.t(
                "Tap the floating chat bubble anytime to auto-order by typing a message.",
                "যে কোনো স্ক্রিন থেকে ভাসমান চ্যাট বাটনে ট্যাপ করে মেসেজ লিখে অটো-অর্ডার করুন।"
            ),
            actionLabel = if (onOpenFloatingSheet != null) i18n.t("Open Floating Message", "ভাসমান মেসেজ খুলুন") else null,
            onAction = onOpenFloatingSheet
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { item ->
            JanataCard(padding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${if (item.source == "facebook_page") "📘" else "💬"} ${item.code} · ${item.category.uppercase()}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    StatusPill(status = item.status)
                }
                Spacer(Modifier.height(4.dp))
                Text(text = item.messageText, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = formatWhen(item.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!item.adminReply.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    SuccessBanner("💬 ${i18n.t("Reply", "উত্তর")}: ${item.adminReply}")
                }
            }
        }
    }
}
