package com.janata.servicepoint.ui.screens.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.data.PostSuggestionStore
import com.janata.servicepoint.ui.components.EmptyStateBox
import com.janata.servicepoint.ui.components.ErrorBanner
import com.janata.servicepoint.ui.components.HeroMeshCard
import com.janata.servicepoint.ui.components.JanataCard
import com.janata.servicepoint.ui.components.SegmentedPills
import com.janata.servicepoint.ui.components.ShimmerListPlaceholder
import com.janata.servicepoint.ui.components.SinglePhotoField
import com.janata.servicepoint.ui.components.StatusPill
import com.janata.servicepoint.ui.components.SuccessBanner
import com.janata.servicepoint.ui.theme.Emerald700
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.Royal600
import com.janata.servicepoint.ui.theme.formatWhen
import kotlinx.coroutines.launch

@Composable
fun AdminPostSuggestionScreen() {
    val i18n = LocalI18n.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf("suggestions") }
    var catFilter by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }

    // Composer / Edit state
    var editingId by remember { mutableStateOf<String?>(null) }
    var category by remember { mutableStateOf("todays_order") }
    var occasionType by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var captionBn by remember { mutableStateOf("") }
    var captionEn by remember { mutableStateOf("") }
    var hashtags by remember { mutableStateOf("#JanataServicePoint") }
    var imageUrl by remember { mutableStateOf<String?>(null) }

    suspend fun reloadAll() {
        loading = true
        error = null
        try {
            PostSuggestionStore.refreshSuggestions()
            PostSuggestionStore.refreshPosts()
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { reloadAll() }

    fun loadIntoComposer(
        editPostId: String?,
        cat: String,
        occ: String?,
        t: String,
        bn: String,
        en: String,
        tags: String,
        img: String?,
    ) {
        editingId = editPostId
        category = cat
        occasionType = occ
        title = t
        captionBn = bn
        captionEn = en
        hashtags = tags
        imageUrl = img
        tab = "compose"
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        toast = i18n.t("Copied caption to clipboard!", "ক্যাপশন কপি করা হয়েছে!")
    }

    val categoryOptions = listOf(
        "todays_order" to i18n.t("Today's Order", "আজকের অর্ডার"),
        "page_activity" to i18n.t("FB Activity", "পেজ অ্যাক্টিভিটি"),
        "new_deal" to i18n.t("New Deal", "নতুন ডিল"),
        "current_deal" to i18n.t("Current Deal", "চলমান ডিল"),
        "promo" to i18n.t("Promo", "প্রোমো"),
        "special_occasion" to i18n.t("Special Occasion", "বিশেষ উপলক্ষ্য"),
        "notice" to i18n.t("Notice", "বিজ্ঞপ্তি"),
        "custom" to i18n.t("Custom", "কাস্টম"),
    )

    val occasionOptions = listOf(
        "new_joining" to i18n.t("New Joining", "নতুন যোগদান"),
        "group_response" to i18n.t("Group Response", "গ্রুপ রেসপন্স"),
        "customer_response" to i18n.t("Customer Response", "গ্রাহক মতামত"),
        "other" to i18n.t("Festival / Other", "উৎসব / অন্যান্য"),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HeroMeshCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = i18n.t("FB Post Suggestions", "ফেসবুক পোস্ট সাজেশন"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = i18n.t(
                            "Live ideas from today's orders, deals, promos & Page activity — edit & post directly",
                            "আজকের অর্ডার, ডিল, প্রোমো ও পেজ অ্যাক্টিভিটি থেকে পোস্ট তৈরি ও প্রকাশ করুন"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
                IconButton(onClick = { scope.launch { reloadAll() } }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White)
                }
            }

            Spacer(Modifier.height(10.dp))
            val sig = PostSuggestionStore.signals
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SignalPill("📦 ${i18n.t("Today", "আজ")}: ${sig.todaysOrders}")
                SignalPill("📘 FB (7d): ${sig.fbMessages7d}")
                SignalPill("💬 ${i18n.t("Msgs", "মেসেজ")}: ${sig.totalMessages7d}")
                SignalPill("👷 ${i18n.t("Team", "কর্মী")}: ${sig.activeWorkers}")
            }
        }

        AnimatedVisibility(visible = toast != null) {
            toast?.let { SuccessBanner(it) }
        }
        ErrorBanner(error)

        SegmentedPills(
            options = listOf(
                "suggestions" to "✨ ${i18n.t("Suggestions", "সাজেশন")} (${PostSuggestionStore.suggestions.size})",
                "compose" to "✏️ ${if (editingId != null) i18n.t("Update", "আপডেট") else i18n.t("Compose", "লিখুন")}",
                "posts" to "📘 ${i18n.t("Posts", "পোস্ট")} (${PostSuggestionStore.posts.size})"
            ),
            selected = tab,
            onSelect = { tab = it }
        )

        when (tab) {
            "suggestions" -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = catFilter.isBlank(),
                        onClick = { catFilter = "" },
                        label = { Text(i18n.t("All", "সব")) }
                    )
                    categoryOptions.forEach { (id, label) ->
                        FilterChip(
                            selected = catFilter == id,
                            onClick = { catFilter = id },
                            label = { Text(label) }
                        )
                    }
                }

                val filtered = PostSuggestionStore.suggestions.filter {
                    catFilter.isBlank() || it.category == catFilter
                }

                when {
                    loading && PostSuggestionStore.suggestions.isEmpty() -> ShimmerListPlaceholder(3)
                    filtered.isEmpty() -> EmptyStateBox(
                        icon = Icons.Rounded.AutoAwesome,
                        title = i18n.t("No suggestions in this filter", "এই ফিল্টারে কোনো সাজেশন নেই"),
                        actionLabel = i18n.t("Create Custom Post", "কাস্টম পোস্ট লিখুন"),
                        onAction = { tab = "compose" }
                    )
                    else -> filtered.forEach { sug ->
                        JanataCard(padding = 15.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Royal600.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = sug.badgeLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Royal600,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        copyToClipboard(
                                            sug.titleEn,
                                            "${sug.captionBn}\n\n${sug.captionEn}\n\n${sug.hashtags}"
                                        )
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = i18n.t(sug.titleEn, sug.titleBn),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = i18n.t(sug.captionEn, sug.captionBn),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (sug.hashtags.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = sug.hashtags,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        loadIntoComposer(
                                            editPostId = null,
                                            cat = sug.category,
                                            occ = sug.occasionType,
                                            t = i18n.t(sug.titleEn, sug.titleBn),
                                            bn = sug.captionBn,
                                            en = sug.captionEn,
                                            tags = sug.hashtags,
                                            img = null
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(i18n.t("Edit & Update", "এডিট করুন"))
                                }
                                Button(
                                    onClick = {
                                        scope.launch {
                                            busy = true
                                            error = null
                                            try {
                                                val posted = PostSuggestionStore.saveOrPublishPost(
                                                    editingId = null,
                                                    category = sug.category,
                                                    occasionType = sug.occasionType,
                                                    title = i18n.t(sug.titleEn, sug.titleBn),
                                                    captionBn = sug.captionBn,
                                                    captionEn = sug.captionEn,
                                                    hashtags = sug.hashtags,
                                                    imageUrl = null,
                                                    publishNow = true
                                                )
                                                toast = i18n.t(
                                                    "Posted to Facebook Page (${posted.fbPostId ?: posted.status})!",
                                                    "ফেসবুক পেজে পোস্ট হয়েছে (${posted.fbPostId ?: posted.status})!"
                                                )
                                            } catch (e: Exception) {
                                                error = e.message
                                            } finally {
                                                busy = false
                                            }
                                        }
                                    },
                                    enabled = !busy,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Royal600),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(i18n.t("Post to FB", "পেজে পোস্ট"))
                                }
                            }
                        }
                    }
                }
            }

            "compose" -> {
                if (editingId != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Royal600.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = i18n.t("Updating saved post", "সংরক্ষিত পোস্ট আপডেট করছেন"),
                                style = MaterialTheme.typography.labelLarge,
                                color = Royal600,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = { editingId = null },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cancel edit", tint = Royal600)
                            }
                        }
                    }
                }

                Text(text = i18n.t("Post Category", "পোস্টের ধরন"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categoryOptions.forEach { (id, label) ->
                        FilterChip(
                            selected = category == id,
                            onClick = {
                                category = id
                                if (id != "special_occasion") occasionType = null
                                else if (occasionType == null) occasionType = "new_joining"
                            },
                            label = { Text(label) }
                        )
                    }
                }

                AnimatedVisibility(visible = category == "special_occasion") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = i18n.t("Special Occasion Type", "বিশেষ উপলক্ষ্যের ধরন"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            occasionOptions.forEach { (oid, oLabel) ->
                                FilterChip(
                                    selected = occasionType == oid,
                                    onClick = { occasionType = oid },
                                    label = { Text(oLabel) }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(i18n.t("Post Title (internal reference)", "পোস্টের শিরোনাম")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = captionBn,
                    onValueChange = { captionBn = it },
                    label = { Text(i18n.t("Facebook Caption (Bangla)", "ফেসবুক ক্যাপশন (বাংলা)")) },
                    minLines = 3,
                    maxLines = 7,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = captionEn,
                    onValueChange = { captionEn = it },
                    label = { Text(i18n.t("Facebook Caption (English)", "ফেসবুক ক্যাপশন (ইংরেজি)")) },
                    minLines = 3,
                    maxLines = 7,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hashtags,
                    onValueChange = { hashtags = it },
                    label = { Text(i18n.t("Hashtags", "হ্যাশট্যাগ")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                SinglePhotoField(
                    value = imageUrl,
                    onChange = { imageUrl = it },
                    label = i18n.t("Attach Post Photo (optional)", "পোস্টের ছবি যোগ করুন (ঐচ্ছিক)")
                )

                // Live Facebook Page Preview Card
                JanataCard(
                    padding = 14.dp,
                    borderColor = Royal600.copy(alpha = 0.35f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Emerald700,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("জ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Janata Service Point", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = i18n.t("Facebook Page Preview · Just now", "ফেসবুক পেজ প্রিভিউ · এইমাত্র"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(
                            onClick = {
                                copyToClipboard(
                                    "FB Post",
                                    listOf(captionBn.trim(), captionEn.trim(), hashtags.trim())
                                        .filter { it.isNotBlank() }
                                        .joinToString("\n\n")
                                )
                            }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val previewText = listOf(captionBn.trim(), captionEn.trim(), hashtags.trim())
                        .filter { it.isNotBlank() }
                        .joinToString("\n\n")
                    Text(
                        text = previewText.ifBlank { i18n.t("Your Facebook Page caption will appear here…", "আপনার পোস্ট এখানে প্রিভিউ হবে…") },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (!imageUrl.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        AsyncImage(
                            model = ApiClient.fileUrl(imageUrl),
                            contentDescription = "Post image preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Text("👍 Like", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("💬 Comment", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("↗ Share", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    PostSuggestionStore.saveOrPublishPost(
                                        editingId = editingId,
                                        category = category,
                                        occasionType = occasionType,
                                        title = title,
                                        captionBn = captionBn,
                                        captionEn = captionEn,
                                        hashtags = hashtags,
                                        imageUrl = imageUrl,
                                        publishNow = false
                                    )
                                    toast = i18n.t(
                                        if (editingId != null) "Post updated!" else "Saved as draft!",
                                        if (editingId != null) "পোস্ট আপডেট হয়েছে!" else "ড্রাফট সংরক্ষণ হয়েছে!"
                                    )
                                    editingId = null
                                    tab = "posts"
                                } catch (e: Exception) {
                                    error = e.message
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy && (captionBn.isNotBlank() || captionEn.isNotBlank()),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (editingId != null) i18n.t("Update Draft", "আপডেট") else i18n.t("Save Draft", "ড্রাফট"))
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    val published = PostSuggestionStore.saveOrPublishPost(
                                        editingId = editingId,
                                        category = category,
                                        occasionType = occasionType,
                                        title = title,
                                        captionBn = captionBn,
                                        captionEn = captionEn,
                                        hashtags = hashtags,
                                        imageUrl = imageUrl,
                                        publishNow = true
                                    )
                                    toast = i18n.t(
                                        "Published to Facebook Page (${published.fbPostId ?: "OK"})!",
                                        "ফেসবুক পেজে প্রকাশিত হয়েছে (${published.fbPostId ?: "OK"})!"
                                    )
                                    editingId = null
                                    tab = "posts"
                                } catch (e: Exception) {
                                    error = e.message
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy && (captionBn.isNotBlank() || captionEn.isNotBlank()),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Royal600),
                        contentPadding = PaddingValues(vertical = 13.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        if (busy) {
                            CircularProgressIndicator(modifier = Modifier.size(17.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(i18n.t("Post to FB Page", "ফেসবুকে পোস্ট"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            "posts" -> {
                if (PostSuggestionStore.posts.isEmpty()) {
                    EmptyStateBox(
                        icon = Icons.Rounded.Public,
                        title = i18n.t("No Facebook posts yet", "এখনো কোনো ফেসবুক পোস্ট নেই"),
                        subtitle = i18n.t("Pick any suggestion or compose a custom post.", "সাজেশন থেকে বাছাই করুন অথবা কাস্টম পোস্ট লিখুন।"),
                        actionLabel = i18n.t("Browse Suggestions", "সাজেশন দেখুন"),
                        onAction = { tab = "suggestions" }
                    )
                } else {
                    PostSuggestionStore.posts.forEach { p ->
                        JanataCard(padding = 14.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = p.title.ifBlank { p.category.replace('_', ' ').uppercase() },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = buildString {
                                            append(p.category)
                                            if (!p.occasionType.isNullOrBlank()) append(" · ${p.occasionType}")
                                            if (!p.fbPostId.isNullOrBlank()) append(" · ${p.fbPostId}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(status = if (p.status == "published") "approved" else "pending")
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = i18n.t(p.captionEn.ifBlank { p.captionBn }, p.captionBn.ifBlank { p.captionEn }),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = formatWhen(p.publishedAt ?: p.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        loadIntoComposer(
                                            editPostId = p.id,
                                            cat = p.category,
                                            occ = p.occasionType,
                                            t = p.title,
                                            bn = p.captionBn,
                                            en = p.captionEn,
                                            tags = p.hashtags,
                                            img = p.imageUrl
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(i18n.t("Update", "আপডেট"))
                                }
                                if (p.status != "published") {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                busy = true
                                                try {
                                                    val pub = PostSuggestionStore.publishExisting(p.id)
                                                    toast = i18n.t(
                                                        "Published (${pub.fbPostId ?: "OK"})!",
                                                        "প্রকাশিত হয়েছে (${pub.fbPostId ?: "OK"})!"
                                                    )
                                                } catch (e: Exception) {
                                                    error = e.message
                                                } finally {
                                                    busy = false
                                                }
                                            }
                                        },
                                        enabled = !busy,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Royal600),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(i18n.t("Publish", "পোস্ট"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignalPill(text: String) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.16f)
    ) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
