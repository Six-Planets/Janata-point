package com.janata.servicepoint.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.UUID

data class MessageOrderItem(
    val id: String,
    val code: String,
    val source: String, // "app" | "facebook_page" | "whatsapp"
    val category: String,
    val messageText: String,
    val status: String, // "new" | "reviewing" | "converted" | "closed"
    val senderName: String,
    val senderPhone: String,
    val externalSenderId: String? = null,
    val adminReply: String? = null,
    val createdAt: String,
)

data class OrderChatMessage(
    val id: String,
    val threadType: String, // "booking" | "food_delivery" | "service_work" | "message_order"
    val threadId: String,
    val senderRole: String, // "customer" | "worker" | "rider" | "admin" | "system"
    val senderName: String,
    val body: String,
    val createdAt: String,
)

object ChatAndMessageStore {
    private const val PREF_NAME = "jsp_chat_msg_store"
    private const val KEY_MSG_ORDERS = "message_orders_v1"
    private const val KEY_CHAT_THREADS = "chat_threads_v1"

    private var prefs: SharedPreferences? = null
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val messageOrders = mutableStateListOf<MessageOrderItem>()
    private val chatMap = mutableStateMapOf<String, SnapshotStateList<OrderChatMessage>>()

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        loadFromPrefs()
    }

    private fun threadKey(threadType: String, threadId: String) = "$threadType::$threadId"

    fun messagesFor(threadType: String, threadId: String): SnapshotStateList<OrderChatMessage> {
        val key = threadKey(threadType, threadId)
        return chatMap.getOrPut(key) { mutableStateListOf() }
    }

    private fun parseMessageOrder(o: JSONObject): MessageOrderItem = MessageOrderItem(
        id = o.optString("id"),
        code = o.optString("code"),
        source = o.optString("source", "app"),
        category = o.optString("category", "general"),
        messageText = o.optString("message_text"),
        status = o.optString("status", "new"),
        senderName = o.optString("sender_name"),
        senderPhone = o.optString("sender_phone"),
        externalSenderId = o.optString("external_sender_id").takeIf { it.isNotBlank() && it != "null" },
        adminReply = o.optString("admin_reply").takeIf { it.isNotBlank() && it != "null" },
        createdAt = o.optString("created_at", Instant.now().toString())
    )

    private fun toJson(item: MessageOrderItem): JSONObject = JSONObject()
        .put("id", item.id)
        .put("code", item.code)
        .put("source", item.source)
        .put("category", item.category)
        .put("message_text", item.messageText)
        .put("status", item.status)
        .put("sender_name", item.senderName)
        .put("sender_phone", item.senderPhone)
        .put("external_sender_id", item.externalSenderId ?: JSONObject.NULL)
        .put("admin_reply", item.adminReply ?: JSONObject.NULL)
        .put("created_at", item.createdAt)

    private fun parseChatMessage(o: JSONObject): OrderChatMessage = OrderChatMessage(
        id = o.optString("id"),
        threadType = o.optString("thread_type"),
        threadId = o.optString("thread_id"),
        senderRole = o.optString("sender_role", "customer"),
        senderName = o.optString("sender_name"),
        body = o.optString("body"),
        createdAt = o.optString("created_at", Instant.now().toString())
    )

    private fun toJson(m: OrderChatMessage): JSONObject = JSONObject()
        .put("id", m.id)
        .put("thread_type", m.threadType)
        .put("thread_id", m.threadId)
        .put("sender_role", m.senderRole)
        .put("sender_name", m.senderName)
        .put("body", m.body)
        .put("created_at", m.createdAt)

    private fun persistOrders() {
        val arr = JSONArray()
        messageOrders.take(60).forEach { arr.put(toJson(it)) }
        prefs?.edit()?.putString(KEY_MSG_ORDERS, arr.toString())?.apply()
    }

    private fun persistChats() {
        val root = JSONObject()
        chatMap.forEach { (k, list) ->
            val arr = JSONArray()
            list.takeLast(80).forEach { arr.put(toJson(it)) }
            root.put(k, arr)
        }
        prefs?.edit()?.putString(KEY_CHAT_THREADS, root.toString())?.apply()
    }

    private fun loadFromPrefs() {
        runCatching {
            val rawOrders = prefs?.getString(KEY_MSG_ORDERS, null)
            if (!rawOrders.isNullOrBlank()) {
                val arr = JSONArray(rawOrders)
                messageOrders.clear()
                for (i in 0 until arr.length()) {
                    messageOrders.add(parseMessageOrder(arr.getJSONObject(i)))
                }
            }
        }
        runCatching {
            val rawChats = prefs?.getString(KEY_CHAT_THREADS, null)
            if (!rawChats.isNullOrBlank()) {
                val root = JSONObject(rawChats)
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val arr = root.getJSONArray(key)
                    val list = mutableStateListOf<OrderChatMessage>()
                    for (i in 0 until arr.length()) {
                        list.add(parseChatMessage(arr.getJSONObject(i)))
                    }
                    chatMap[key] = list
                }
            }
        }
    }

    suspend fun submitMessageOrder(
        category: String,
        messageText: String,
        senderName: String,
        senderPhone: String,
    ): MessageOrderItem {
        val cleanText = messageText.trim()
        val payload = JSONObject()
            .put("category", category)
            .put("message_text", cleanText)
            .put("sender_name", senderName)
            .put("sender_phone", senderPhone)

        val created = runCatching {
            parseMessageOrder(ApiClient.postObj("/message-orders", payload))
        }.getOrElse {
            val hex = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
            MessageOrderItem(
                id = UUID.randomUUID().toString(),
                code = "MSG-$hex",
                source = "app",
                category = category,
                messageText = cleanText,
                status = "new",
                senderName = senderName.ifBlank { "Customer" },
                senderPhone = senderPhone,
                createdAt = Instant.now().toString()
            )
        }

        val existingIdx = messageOrders.indexOfFirst { it.id == created.id || it.code == created.code }
        if (existingIdx >= 0) messageOrders[existingIdx] = created else messageOrders.add(0, created)
        persistOrders()
        return created
    }

    suspend fun refreshMessageOrders(sourceFilter: String? = null) {
        val path = "/message-orders${ApiClient.qs("source" to sourceFilter)}"
        val resp = ApiClient.getObj(path)
        val arr = resp.optJSONArray("items") ?: JSONArray()
        val remote = (0 until arr.length()).map { parseMessageOrder(arr.getJSONObject(it)) }
        if (sourceFilter.isNullOrBlank()) {
            val remoteIds = remote.map { it.id }.toSet()
            val localOnly = messageOrders.filter { it.id !in remoteIds && !it.id.contains("-") }
            messageOrders.clear()
            messageOrders.addAll(remote)
            messageOrders.addAll(localOnly)
        } else {
            remote.forEach { r ->
                val idx = messageOrders.indexOfFirst { it.id == r.id }
                if (idx >= 0) messageOrders[idx] = r else messageOrders.add(r)
            }
            messageOrders.sortByDescending { it.createdAt }
        }
        persistOrders()
    }

    suspend fun adminUpdateMessageOrder(id: String, status: String?, adminReply: String?) {
        val payload = JSONObject().apply {
            if (!status.isNullOrBlank()) put("status", status)
            if (!adminReply.isNullOrBlank()) put("admin_reply", adminReply.trim())
        }
        val updated = parseMessageOrder(ApiClient.patchObj("/admin/message-orders/$id", payload))
        val idx = messageOrders.indexOfFirst { it.id == updated.id }
        if (idx >= 0) messageOrders[idx] = updated else messageOrders.add(0, updated)
        persistOrders()
    }

    fun seedInitialGreetingIfNeeded(
        threadType: String,
        threadId: String,
        counterpartRole: String,
        counterpartName: String,
        greeting: String?,
    ) {
        if (greeting.isNullOrBlank()) return
        val list = messagesFor(threadType, threadId)
        if (list.isEmpty()) {
            list.add(
                OrderChatMessage(
                    id = "seed-$threadType-$threadId",
                    threadType = threadType,
                    threadId = threadId,
                    senderRole = counterpartRole,
                    senderName = counterpartName,
                    body = greeting,
                    createdAt = Instant.now().toString()
                )
            )
            persistChats()
        }
    }

    suspend fun refreshChat(threadType: String, threadId: String) {
        runCatching {
            val resp = ApiClient.getObj("/chat/$threadType/$threadId")
            val arr = resp.optJSONArray("items") ?: JSONArray()
            if (arr.length() > 0) {
                val remote = (0 until arr.length()).map { parseChatMessage(arr.getJSONObject(it)) }
                val list = messagesFor(threadType, threadId)
                val seed = list.filter { it.id.startsWith("seed-") }
                val remoteBodies = remote.map { it.body to it.senderRole }.toSet()
                val keptLocal = list.filter { m ->
                    m.id.startsWith("local-") && (m.body to m.senderRole) !in remoteBodies
                }
                list.clear()
                if (remote.isEmpty()) list.addAll(seed) else list.addAll(remote)
                list.addAll(keptLocal)
                persistChats()
            }
        }
    }

    suspend fun sendChat(
        threadType: String,
        threadId: String,
        senderRole: String,
        senderName: String,
        body: String,
        demoReplyName: String? = null,
        demoReplyRole: String? = null,
    ) {
        val clean = body.trim()
        if (clean.isEmpty()) return

        val list = messagesFor(threadType, threadId)
        val localMsg = OrderChatMessage(
            id = "local-${UUID.randomUUID()}",
            threadType = threadType,
            threadId = threadId,
            senderRole = senderRole,
            senderName = senderName,
            body = clean,
            createdAt = Instant.now().toString()
        )
        list.add(localMsg)
        persistChats()

        val payload = JSONObject()
            .put("body", clean)
            .put("sender_role", senderRole)
            .put("sender_name", senderName)

        runCatching {
            val saved = parseChatMessage(ApiClient.postObj("/chat/$threadType/$threadId", payload))
            val idx = list.indexOfFirst { it.id == localMsg.id }
            if (idx >= 0) list[idx] = saved
            persistChats()
        }

        if (!demoReplyName.isNullOrBlank() && !demoReplyRole.isNullOrBlank()) {
            ioScope.launch {
                delay(1_400)
                val replyText = buildContextualAutoReply(threadType, clean)
                val replyMsg = OrderChatMessage(
                    id = "local-reply-${UUID.randomUUID()}",
                    threadType = threadType,
                    threadId = threadId,
                    senderRole = demoReplyRole,
                    senderName = demoReplyName,
                    body = replyText,
                    createdAt = Instant.now().toString()
                )
                list.add(replyMsg)
                persistChats()
                runCatching {
                    ApiClient.postObj(
                        "/chat/$threadType/$threadId",
                        JSONObject()
                            .put("body", replyText)
                            .put("sender_role", demoReplyRole)
                            .put("sender_name", demoReplyName)
                    )
                }
            }
        }
    }

    private fun buildContextualAutoReply(threadType: String, userMsg: String): String {
        val low = userMsg.lowercase()
        return if (threadType == "food_delivery") {
            when {
                low.contains("min") || low.contains("where") || low.contains("কত") || low.contains("কোথায়") ->
                    "I'm about 6 minutes away near the main road! Heading straight to your gate 🛵"
                low.contains("gate") || low.contains("গেট") ->
                    "Got it! I will call you as soon as I reach the main gate."
                low.contains("call") || low.contains("কল") ->
                    "Sure, I'll give you a call 2 minutes before arriving 📞"
                else ->
                    "Noted, thank you! Your food bag is sealed warm and on the way 👍"
            }
        } else {
            when {
                low.contains("min") || low.contains("when") || low.contains("কখন") || low.contains("কত") ->
                    "Almost there! Reaching your address in ~10 minutes with all requested tools 🧰"
                low.contains("ladder") || low.contains("tool") || low.contains("gas") || low.contains("মই") ->
                    "Yes, I have packed the full toolkit and preparation items on my checklist!"
                else ->
                    "Received, thank you! I'll call right when I reach your gate 👍"
            }
        }
    }
}
