package com.janata.servicepoint.ui.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.ui.components.ErrorBanner
import com.janata.servicepoint.ui.components.JanataCard
import com.janata.servicepoint.ui.components.MintChip
import com.janata.servicepoint.ui.components.SegmentedPills
import com.janata.servicepoint.ui.components.ShimmerListPlaceholder
import com.janata.servicepoint.ui.components.EmptyStateBox
import com.janata.servicepoint.ui.components.SuccessBanner
import com.janata.servicepoint.ui.theme.LocalI18n
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** One knowledge-book row (UC-25), as returned by GET /admin/agent/knowledge. */
data class KbEntry(
    val id: String,
    val category: String,
    val question: String,
    val answer: String,
    val language: String,
    val tags: List<String>,
    val active: Boolean,
    val source: String,
)

private fun parseKb(o: JSONObject): KbEntry {
    val tags = o.optJSONArray("tags") ?: JSONArray()
    return KbEntry(
        id = o.optString("id"),
        category = o.optString("category", "General"),
        question = o.optString("question"),
        answer = o.optString("answer"),
        language = o.optString("language", "bn"),
        tags = List(tags.length()) { tags.optString(it) },
        active = o.optBoolean("active", true),
        source = o.optString("source", "manual"),
    )
}

private data class ImportPreview(val name: String, val csv: String, val added: Int, val updated: Int, val errors: List<Pair<Int, String>>)

/**
 * Admin → Knowledge book: the AI agent's question/answer table.
 * Search, filter by category and on/off, add/edit/delete rows, export CSV, export JSONL for AI training,
 * and import a CSV (with a preview of what will change).
 */
@Composable
fun AdminKnowledgeScreen() {
    val i18n = LocalI18n.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var rows by remember { mutableStateOf<List<KbEntry>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var show by remember { mutableStateOf("all") }
    var editing by remember { mutableStateOf<KbEntry?>(null) }      // id "" = new row
    var deleting by remember { mutableStateOf<KbEntry?>(null) }
    var preview by remember { mutableStateOf<ImportPreview?>(null) }

    LaunchedEffect(reloadKey) {
        try {
            val arr = ApiClient.getArr("/admin/agent/knowledge")
            rows = List(arr.length()) { parseKb(arr.getJSONObject(it)) }
            error = null
        } catch (e: Exception) {
            error = e.message
        }
    }

    fun run(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            error = null
            try { block() } catch (e: Exception) { error = e.message } finally { busy = false }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        run {
            val csv = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: throw IllegalStateException(i18n.t("Could not read the file", "ফাইলটি পড়া গেল না"))
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "file.csv"
            val r = ApiClient.postObj("/admin/agent/knowledge/import", JSONObject().put("csv", csv).put("dry_run", true))
            val errs = r.optJSONArray("errors") ?: JSONArray()
            preview = ImportPreview(
                name, csv, r.optInt("added"), r.optInt("updated"),
                List(errs.length()) { errs.getJSONObject(it).let { e -> e.optInt("line") to e.optString("message") } }
            )
        }
    }

    val all = rows ?: emptyList()
    val categories = all.map { it.category }.distinct().sortedBy { it.lowercase() }
    val needle = query.trim().lowercase()
    val shown = all.filter { r ->
        (category.isEmpty() || r.category == category) &&
            (show == "all" || (show == "on") == r.active) &&
            (needle.isEmpty() || listOf(r.question, r.answer, r.category, r.tags.joinToString(" ")).any { it.lowercase().contains(needle) })
    }
    val today = LocalDate.now().toString()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(i18n.t("Knowledge book", "নলেজ বুক"), style = MaterialTheme.typography.headlineLarge)
                Text(
                    "${all.size} ${i18n.t("rows", "টি সারি")} · ${all.count { it.active }} ${i18n.t("active", "চালু")} · ${categories.size} ${i18n.t("categories", "ক্যাটাগরি")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionPill(Icons.Rounded.Add, i18n.t("Add row", "সারি যোগ"), primary = true) {
                    editing = KbEntry("", category.ifEmpty { "General" }, "", "", "bn", emptyList(), true, "manual")
                }
                ActionPill(Icons.Rounded.Download, i18n.t("Export CSV", "CSV এক্সপোর্ট")) {
                    run { ApiClient.downloadAndShareCsv(context, "/admin/agent/knowledge/export?format=csv", "janata-knowledge-book-$today.csv") }
                }
                ActionPill(Icons.Rounded.AutoAwesome, i18n.t("Export for AI (JSONL)", "AI-এর জন্য (JSONL)")) {
                    run {
                        ApiClient.downloadAndShareCsv(
                            context, "/admin/agent/knowledge/export?format=jsonl",
                            "janata-knowledge-training-$today.jsonl", mimeType = "application/x-ndjson"
                        )
                    }
                }
                ActionPill(Icons.Rounded.Upload, i18n.t("Import CSV", "CSV ইমপোর্ট")) {
                    importLauncher.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream"))
                }
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(i18n.t("Search question, answer, tag…", "প্রশ্ন, উত্তর, ট্যাগ খুঁজুন…")) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = "Clear") } },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPill(i18n.t("All", "সব"), category.isEmpty()) { category = "" }
                categories.forEach { c -> FilterPill(c, category == c) { category = if (category == c) "" else c } }
            }
        }
        item {
            SegmentedPills(
                options = listOf("all" to i18n.t("All", "সব"), "on" to i18n.t("Active", "চালু"), "off" to i18n.t("Off", "বন্ধ")),
                selected = show,
                onSelect = { show = it }
            )
        }
        item {
            ErrorBanner(error)
            info?.let { SuccessBanner(it) }
            if (busy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(i18n.t("Working…", "কাজ চলছে…"), style = MaterialTheme.typography.bodySmall)
            }
        }

        when {
            rows == null && error == null -> item { ShimmerListPlaceholder(4) }
            shown.isEmpty() -> item {
                EmptyStateBox(
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    title = if (all.isEmpty()) i18n.t("The knowledge book is empty", "নলেজ বুক খালি") else i18n.t("No rows match", "কোনো সারি মেলেনি"),
                    subtitle = if (all.isEmpty()) i18n.t("Add your timings, prices and policies, or import a CSV.", "আপনার সময়, দাম ও নীতি যোগ করুন, বা CSV ইমপোর্ট করুন।") else null
                )
            }
            else -> items(shown, key = { it.id }) { r ->
                KbCard(
                    row = r,
                    onToggle = { on -> run { ApiClient.patchObj("/admin/agent/knowledge/${r.id}", JSONObject().put("active", on)); reloadKey++ } },
                    onEdit = { editing = r },
                    onDelete = { deleting = r }
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    editing?.let { e ->
        KbEditDialog(
            entry = e,
            categories = categories,
            busy = busy,
            onDismiss = { editing = null },
            onSave = { cat, q, a, lang, tags, active ->
                run {
                    val body = JSONObject()
                        .put("category", cat).put("question", q).put("answer", a)
                        .put("language", lang).put("tags", JSONArray(tags)).put("active", active)
                    if (e.id.isEmpty()) ApiClient.postObj("/admin/agent/knowledge", body)
                    else ApiClient.patchObj("/admin/agent/knowledge/${e.id}", body)
                    editing = null
                    info = i18n.t("Saved", "সেভ হয়েছে")
                    reloadKey++
                }
            }
        )
    }

    deleting?.let { d ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(i18n.t("Delete this row?", "এই সারিটি মুছবেন?")) },
            text = { Text(d.question, maxLines = 3, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                Button(onClick = {
                    deleting = null
                    run { ApiClient.delete("/admin/agent/knowledge/${d.id}"); reloadKey++ }
                }) { Text(i18n.t("Delete", "মুছুন")) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(i18n.t("Cancel", "বাতিল")) } }
        )
    }

    preview?.let { p ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text("${i18n.t("Import", "ইমপোর্ট")}: ${p.name}") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(i18n.t("Will add ${p.added} and update ${p.updated} rows.", "${p.added}টি নতুন যোগ হবে, ${p.updated}টি বদলাবে।"))
                    if (p.errors.isNotEmpty()) {
                        Text(
                            i18n.t("${p.errors.size} rows have problems and will be skipped:", "${p.errors.size}টি সারিতে সমস্যা, বাদ যাবে:"),
                            color = MaterialTheme.colorScheme.error
                        )
                        p.errors.take(20).forEach { (line, msg) ->
                            Text("${i18n.t("Line", "লাইন")} $line: $msg", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = p.added + p.updated > 0,
                    onClick = {
                        preview = null
                        run {
                            val r = ApiClient.postObj("/admin/agent/knowledge/import", JSONObject().put("csv", p.csv))
                            info = i18n.t("Imported: ${r.optInt("added")} added, ${r.optInt("updated")} updated", "ইমপোর্ট হয়েছে: ${r.optInt("added")}টি যোগ, ${r.optInt("updated")}টি বদল")
                            reloadKey++
                        }
                    }
                ) { Text(i18n.t("Import now", "এখনই ইমপোর্ট")) }
            },
            dismissButton = { TextButton(onClick = { preview = null }) { Text(i18n.t("Cancel", "বাতিল")) } }
        )
    }
}

@Composable
private fun ActionPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, primary: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val fg = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
    }
}

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KbCard(row: KbEntry, onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val i18n = LocalI18n.current
    JanataCard(padding = 14.dp, containerColor = if (row.active) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MintChip(row.category)
            Text(
                "${row.language} · " + when (row.source) {
                    "unanswered" -> i18n.t("Taught", "শেখানো")
                    "import" -> i18n.t("Imported", "ইমপোর্ট")
                    else -> i18n.t("Manual", "নিজে লেখা")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Switch(checked = row.active, onCheckedChange = onToggle)
        }
        Spacer(Modifier.height(6.dp))
        Text(row.question, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(row.answer, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (row.tags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                row.tags.forEach { MintChip("#$it", outlined = true) }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(i18n.t("Edit", "সম্পাদনা"))
            }
            TextButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(4.dp))
                Text(i18n.t("Delete", "মুছুন"), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun KbEditDialog(
    entry: KbEntry,
    categories: List<String>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (category: String, question: String, answer: String, language: String, tags: List<String>, active: Boolean) -> Unit,
) {
    val i18n = LocalI18n.current
    var cat by remember { mutableStateOf(entry.category) }
    var q by remember { mutableStateOf(entry.question) }
    var a by remember { mutableStateOf(entry.answer) }
    var lang by remember { mutableStateOf(entry.language) }
    var tags by remember { mutableStateOf(entry.tags.joinToString(", ")) }
    var active by remember { mutableStateOf(entry.active) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (entry.id.isEmpty()) i18n.t("Add row", "সারি যোগ করুন") else i18n.t("Edit row", "সারি সম্পাদনা")) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = cat, onValueChange = { cat = it },
                    label = { Text(i18n.t("Category", "ক্যাটাগরি")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
                )
                if (categories.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { c -> FilterPill(c, c == cat) { cat = c } }
                    }
                }
                OutlinedTextField(
                    value = q, onValueChange = { q = it },
                    label = { Text(i18n.t("Question", "প্রশ্ন")) },
                    placeholder = { Text(i18n.t("e.g. Do you work on Fridays?", "যেমন: শুক্রবার কি কাজ করেন?")) },
                    minLines = 2, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = a, onValueChange = { a = it },
                    label = { Text(i18n.t("Answer", "উত্তর")) },
                    minLines = 3, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
                )
                Text(i18n.t("Language", "ভাষা"), style = MaterialTheme.typography.labelMedium)
                SegmentedPills(
                    options = listOf("bn" to "বাংলা (bn)", "en" to "English (en)", "both" to i18n.t("Both", "দুটোই")),
                    selected = lang,
                    onSelect = { lang = it }
                )
                OutlinedTextField(
                    value = tags, onValueChange = { tags = it },
                    label = { Text(i18n.t("Tags (comma separated)", "ট্যাগ (কমা দিয়ে)")) },
                    placeholder = { Text("ac, price") }, singleLine = true,
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(i18n.t("Agent uses this row", "এজেন্ট এই সারি ব্যবহার করবে"), modifier = Modifier.weight(1f))
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && q.isNotBlank() && a.isNotBlank(),
                onClick = {
                    onSave(cat.trim().ifEmpty { "General" }, q.trim(), a.trim(), lang, tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }, active)
                }
            ) { Text(i18n.t("Save", "সেভ")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(i18n.t("Cancel", "বাতিল")) } }
    )
}
