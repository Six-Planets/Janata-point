package com.janata.servicepoint.ui.components

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.janata.servicepoint.data.ChatAndMessageStore
import com.janata.servicepoint.data.MessageOrderItem
import com.janata.servicepoint.ui.theme.Emerald600
import com.janata.servicepoint.ui.theme.Emerald700
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.Royal600
import com.janata.servicepoint.ui.theme.SuccessGreen
import com.janata.servicepoint.ui.theme.formatWhen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Customer Home message-based order text box.
 * Supports ordering directly via text message in Bangla/English and shares the same
 * backend inbox (`message_orders`) connected to the business Facebook Page webhook.
 */
@Composable
fun QuickMessageOrderCard(
    senderName: String,
    senderPhone: String,
    modifier: Modifier = Modifier,
) {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()

    var category by remember { mutableStateOf("service") }
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var lastSubmitted by remember { mutableStateOf<MessageOrderItem?>(null) }
    var showRecent by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { ChatAndMessageStore.refreshMessageOrders() }
    }

    val categories = listOf(
        "service" to "🔧 ${i18n.t("Service", "সার্ভিস")}",
        "food" to "🍲 ${i18n.t("Food", "খাবার")}",
        "rent" to "🏢 ${i18n.t("Rent", "ভাড়া")}",
        "general" to "💬 ${i18n.t("Other", "অন্যান্য")}",
    )

    JanataCard(
        modifier = modifier,
        padding = 16.dp,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Emerald600.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = null,
                        tint = Emerald700,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column {
                    Text(
                        text = i18n.t("Order by Message", "মেসেজ লিখে অর্ডার দিন"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = i18n.t(
                            "Type your need or message our Facebook Page",
                            "কী লাগবে লিখে পাঠান — ফেসবুক পেজ থেকেও অর্ডার করা যায়"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                    Text(
                        text = "FB Page",
                        style = MaterialTheme.typography.labelSmall,
                        color = Royal600,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { (id, label) ->
                FilterChip(
                    selected = category == id,
                    onClick = { category = id },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = {
                Text(
                    i18n.t(
                        "e.g. AC servicing + foam cleaning today 4pm, or 2 plates Kacchi...",
                        "যেমন: আজ বিকাল ৪টায় এসি সার্ভিসিং + ফোম ওয়াশ চাই, অথবা ২ প্লেট কাচ্চি..."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val recentCount = ChatAndMessageStore.messageOrders.size
            if (recentCount > 0) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showRecent = !showRecent }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = i18n.t("My messages ($recentCount)", "আমার মেসেজ ($recentCount)"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = if (showRecent) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            Button(
                onClick = {
                    if (text.trim().isEmpty() || sending) return@Button
                    scope.launch {
                        sending = true
                        val saved = ChatAndMessageStore.submitMessageOrder(
                            category = category,
                            messageText = text,
                            senderName = senderName,
                            senderPhone = senderPhone
                        )
                        lastSubmitted = saved
                        text = ""
                        showRecent = true
                        sending = false
                    }
                },
                enabled = text.isNotBlank() && !sending,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
            ) {
                if (sending) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(i18n.t("Send Order", "অর্ডার পাঠান"), fontWeight = FontWeight.Bold)
                }
            }
        }

        AnimatedVisibility(visible = lastSubmitted != null) {
            lastSubmitted?.let { sent ->
                Column(modifier = Modifier.padding(top = 10.dp)) {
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
                                    "Order message ${sent.code} sent! Our team will confirm shortly.",
                                    "অর্ডার মেসেজ ${sent.code} পাঠানো হয়েছে! শীঘ্রই কনফার্ম করা হবে।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = SuccessGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = showRecent && ChatAndMessageStore.messageOrders.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider()
                ChatAndMessageStore.messageOrders.take(3).forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${item.code} · ${item.category.uppercase()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                StatusPill(status = item.status)
                            }
                            Text(text = item.messageText, style = MaterialTheme.typography.bodySmall)
                            if (!item.adminReply.isNullOrBlank()) {
                                Text(
                                    text = "💬 ${i18n.t("Reply", "উত্তর")}: ${item.adminReply}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuccessGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable live conversation box for Food Delivery Riders, Service Workers, and Bookings.
 */
@Composable
fun OrderChatBox(
    threadType: String,
    threadId: String,
    counterpartName: String,
    counterpartRoleLabel: String,
    counterpartPhone: String?,
    myRole: String,
    myName: String,
    initialGreeting: String? = null,
    enableDemoAutoReply: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val i18n = LocalI18n.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    val messages = ChatAndMessageStore.messagesFor(threadType, threadId)

    LaunchedEffect(threadType, threadId) {
        val counterpartRole = when (threadType) {
            "food_delivery" -> "rider"
            "booking", "service_work" -> if (myRole == "worker") "customer" else "worker"
            else -> "admin"
        }
        ChatAndMessageStore.seedInitialGreetingIfNeeded(
            threadType = threadType,
            threadId = threadId,
            counterpartRole = counterpartRole,
            counterpartName = counterpartName,
            greeting = initialGreeting
        )
        while (true) {
            ChatAndMessageStore.refreshChat(threadType, threadId)
            delay(6_000)
        }
    }

    val quickChips = when (threadType) {
        "food_delivery" -> if (myRole == "customer") listOf(
            i18n.t("I'm at the gate 🚪", "আমি গেটে আছি 🚪"),
            i18n.t("Call when nearby 📞", "কাছে এসে কল দিন 📞"),
            i18n.t("How many mins? ⏱️", "আর কত মিনিট লাগবে? ⏱️"),
            i18n.t("Leave at flat door 🚪", "দরজার সামনে রেখে দিন 🚪"),
            i18n.t("Please bring napkins 🧻", "টিস্যু/সস আনবেন 🧻")
        ) else listOf(
            i18n.t("Picked up order 🛵", "অর্ডার রিসিভ করেছি 🛵"),
            i18n.t("On my way now 🚀", "ঠিকানার দিকে রওনা দিয়েছি 🚀"),
            i18n.t("Arrived at building 🏢", "বাসার সামনে এসেছি 🏢"),
            i18n.t("Please come down 📲", "নিচে আসুন প্লিজ 📲")
        )
        else -> if (myRole == "customer") listOf(
            i18n.t("I'm home 🏡", "আমি বাসায় আছি 🏡"),
            i18n.t("Call on arrival 📞", "পৌঁছে কল দেবেন 📞"),
            i18n.t("Bring full tools 🧰", "সব টুলস সাথে আনবেন 🧰")
        ) else listOf(
            i18n.t("Heading to address 🛵", "ঠিকানায় যাচ্ছি 🛵"),
            i18n.t("Arrived at site 🧰", "পৌঁছেছি 🧰"),
            i18n.t("Work starting ⚡", "কাজ শুরু করছি ⚡")
        )
    }

    fun dispatch(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || sending) return
        scope.launch {
            sending = true
            val replyRole = if (threadType == "food_delivery") "rider" else "worker"
            ChatAndMessageStore.sendChat(
                threadType = threadType,
                threadId = threadId,
                senderRole = myRole,
                senderName = myName.ifBlank { myRole },
                body = clean,
                demoReplyName = if (enableDemoAutoReply) counterpartName else null,
                demoReplyRole = if (enableDemoAutoReply) replyRole else null
            )
            draft = ""
            sending = false
        }
    }

    JanataCard(
        modifier = modifier,
        padding = 16.dp,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)
    ) {
        // Header with counterpart name, live status & call button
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
                AvatarBadge(url = null, name = counterpartName, size = 40.dp)
                Column {
                    Text(
                        text = counterpartName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(SuccessGreen)
                        )
                        Text(
                            text = "$counterpartRoleLabel · ${i18n.t("Live Chat", "লাইভ চ্যাট")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuccessGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            if (!counterpartPhone.isNullOrBlank()) {
                IconButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$counterpartPhone")))
                        }
                    },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = "Call", modifier = Modifier.size(19.dp))
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

        // Message bubbles
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                Text(
                    text = i18n.t(
                        "Start a conversation with $counterpartName below.",
                        "$counterpartName-এর সাথে কথা বলা শুরু করুন।"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                messages.takeLast(12).forEach { msg ->
                    val isMine = msg.senderRole == myRole
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = 16.dp,
                                bottomStart = if (isMine) 16.dp else 4.dp,
                                bottomEnd = if (isMine) 4.dp else 16.dp
                            ),
                            color = if (isMine) Emerald700 else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.widthIn(max = 270.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                if (!isMine) {
                                    Text(
                                        text = msg.senderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = msg.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = formatWhen(msg.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isMine) Color.White.copy(alpha = 0.72f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Quick tap message chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickChips.forEach { chip ->
                Surface(
                    onClick = { dispatch(chip) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = chip,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Input row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = {
                    Text(
                        i18n.t("Type a message…", "মেসেজ লিখুন…"),
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { dispatch(draft) }),
                shape = CircleShape,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { dispatch(draft) },
                enabled = draft.isNotBlank() && !sending,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier.size(46.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
            }
        }
    }
}
