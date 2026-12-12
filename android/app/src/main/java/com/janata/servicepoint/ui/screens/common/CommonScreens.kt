package com.janata.servicepoint.ui.screens.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.data.NotificationItem
import com.janata.servicepoint.data.Paged
import com.janata.servicepoint.data.UserMe
import com.janata.servicepoint.data.parseNotification
import com.janata.servicepoint.data.parsePaged
import com.janata.servicepoint.ui.components.EmptyStateBox
import com.janata.servicepoint.ui.components.ErrorBanner
import com.janata.servicepoint.ui.components.JanataCard
import com.janata.servicepoint.ui.components.PagerBar
import com.janata.servicepoint.ui.components.SegmentedPills
import com.janata.servicepoint.ui.components.ShimmerListPlaceholder
import com.janata.servicepoint.ui.components.SinglePhotoField
import com.janata.servicepoint.ui.components.StatusPill
import com.janata.servicepoint.ui.components.SuccessBanner
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.formatWhen
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun NotificationsScreen(
    role: String,
    onUnreadChanged: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()
    var page by remember { mutableIntStateOf(1) }
    var paged by remember { mutableStateOf<Paged<NotificationItem>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        loading = true
        error = null
        try {
            paged = parsePaged(ApiClient.getObj("/notifications${ApiClient.qs("page" to page)}"), ::parseNotification)
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    LaunchedEffect(page) { load() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = i18n.t("Notifications", "বার্তা"), style = MaterialTheme.typography.headlineMedium)
            FilledTonalButton(
                onClick = {
                    scope.launch {
                        runCatching { ApiClient.postObj("/notifications/read-all") }
                        onUnreadChanged()
                        load()
                    }
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(i18n.t("Mark all read", "সব পড়া হয়েছে"))
            }
        }

        ErrorBanner(error)

        when {
            loading && paged == null -> ShimmerListPlaceholder(4)
            paged != null && paged!!.data.isEmpty() -> EmptyStateBox(
                icon = Icons.Rounded.NotificationsNone,
                title = i18n.t("All caught up!", "কোনো নতুন বার্তা নেই"),
                subtitle = i18n.t(
                    "Updates about bookings, workers, and rentals appear here.",
                    "বুকিং, কর্মী ও বাসা ভাড়ার সব আপডেট এখানে পাবেন।"
                )
            )
            paged != null -> {
                paged!!.data.forEach { n ->
                    val unread = n.readAt == null
                    JanataCard(
                        borderColor = if (unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        onClick = {
                            scope.launch {
                                if (unread) {
                                    runCatching { ApiClient.postObj("/notifications/${n.id}/read") }
                                    onUnreadChanged()
                                }
                                when {
                                    n.bookingId != null -> onNavigate(
                                        if (role == "worker") "worker/job/${n.bookingId}"
                                        else if (role == "admin") "admin/booking/${n.bookingId}"
                                        else "customer/booking/${n.bookingId}"
                                    )
                                    n.listingId != null -> onNavigate(
                                        if (role == "admin") "admin/rentals" else "rent/detail/${n.listingId}"
                                    )
                                    n.complaintId != null && role == "admin" -> onNavigate("admin/complaints")
                                    n.settlementId != null && role == "worker" -> onNavigate("worker/earnings")
                                    else -> load()
                                }
                            }
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (unread) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = n.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (unread) FontWeight.Bold else FontWeight.SemiBold
                                )
                                Text(text = n.body, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = formatWhen(n.createdAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                PagerBar(page = paged!!.page, perPage = paged!!.perPage, total = paged!!.total, onPage = { page = it })
            }
        }
    }
}

@Composable
fun ProfileScreen(
    me: UserMe,
    onSaved: suspend () -> Unit,
    onSignOut: suspend () -> Unit,
) {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()
    var name by remember(me.id) { mutableStateOf(me.name ?: "") }
    var photo by remember(me.id) { mutableStateOf(me.photoUrl) }
    var selectedLang by remember(me.id) { mutableStateOf(i18n.lang) }
    var busy by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(text = i18n.t("Profile & Settings", "প্রোফাইল ও সেটিংস"), style = MaterialTheme.typography.headlineMedium)

        JanataCard(padding = 20.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SinglePhotoField(
                    value = photo,
                    onChange = { photo = it; saved = false },
                    label = i18n.t("Profile photo", "আপনার ছবি"),
                    round = true
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = me.phone,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                StatusPill(status = "active")
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; saved = false },
                label = { Text(i18n.t("Your name", "নাম")) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = i18n.t("App & SMS Language", "অ্যাপ ও SMS ভাষা"),
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(Modifier.height(6.dp))
            SegmentedPills(
                options = listOf("bn" to "বাংলা (Bangla)", "en" to "English"),
                selected = selectedLang,
                onSelect = { selectedLang = it; saved = false }
            )

            Spacer(Modifier.height(14.dp))
            ErrorBanner(error)
            if (saved) {
                SuccessBanner(i18n.t("Profile updated!", "প্রোফাইল সংরক্ষিত হয়েছে!"))
                Spacer(Modifier.height(8.dp))
            }
            Button(
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        saved = false
                        try {
                            ApiClient.patchObj(
                                "/me",
                                JSONObject()
                                    .put("name", name.trim())
                                    .put("language", selectedLang)
                                    .put("photo_url", photo ?: "")
                            )
                            i18n.setLang(selectedLang)
                            onSaved()
                            saved = true
                        } catch (e: Exception) {
                            error = e.message
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = !busy && name.trim().isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 13.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(i18n.t("Save changes", "পরিবর্তন সংরক্ষণ"), style = MaterialTheme.typography.titleMedium)
            }
        }

        JanataCard(padding = 18.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = i18n.t("Dark appearance", "ডার্ক মোড"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = i18n.t("Easy on the eyes at night", "রাতের বেলা চোখের আরামের জন্য"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = i18n.isDark, onCheckedChange = { i18n.toggleDark() })
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${i18n.t("Connected server", "সার্ভার")}: ${ApiClient.getServer()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedButton(
            onClick = { scope.launch { onSignOut() } },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            contentPadding = PaddingValues(vertical = 13.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(i18n.t("Log out", "লগ আউট"), style = MaterialTheme.typography.titleMedium)
        }
    }
}
