package com.janata.servicepoint.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

data class PostSignals(
    val todaysOrders: Int = 0,
    val fbMessages7d: Int = 0,
    val totalMessages7d: Int = 0,
    val activeWorkers: Int = 0,
)

data class PostSuggestionItem(
    val id: String,
    val category: String,
    val occasionType: String?,
    val badgeLabel: String,
    val titleEn: String,
    val titleBn: String,
    val captionEn: String,
    val captionBn: String,
    val hashtags: String,
)

data class FacebookPostRecord(
    val id: String,
    val category: String,
    val occasionType: String?,
    val title: String,
    val captionBn: String,
    val captionEn: String,
    val hashtags: String,
    val imageUrl: String?,
    val status: String,
    val fbPostId: String?,
    val publishedAt: String?,
    val createdAt: String,
)

object PostSuggestionStore {
    var signals by mutableStateOf(PostSignals())
        private set

    val suggestions = mutableStateListOf<PostSuggestionItem>()
    val posts = mutableStateListOf<FacebookPostRecord>()

    private fun optStr(o: JSONObject, key: String): String? =
        o.optString(key).takeIf { it.isNotBlank() && it != "null" }

    private fun parsePost(o: JSONObject): FacebookPostRecord = FacebookPostRecord(
        id = o.optString("id"),
        category = o.optString("category", "custom"),
        occasionType = optStr(o, "occasion_type"),
        title = o.optString("title"),
        captionBn = o.optString("caption_bn"),
        captionEn = o.optString("caption_en"),
        hashtags = o.optString("hashtags"),
        imageUrl = optStr(o, "image_url"),
        status = o.optString("status", "draft"),
        fbPostId = optStr(o, "fb_post_id"),
        publishedAt = optStr(o, "published_at"),
        createdAt = o.optString("created_at")
    )

    suspend fun refreshSuggestions() {
        val resp = ApiClient.getObj("/admin/post-suggestions")
        resp.optJSONObject("signals")?.let { s ->
            signals = PostSignals(
                todaysOrders = s.optInt("todays_orders", 0),
                fbMessages7d = s.optInt("fb_messages_7d", 0),
                totalMessages7d = s.optInt("total_messages_7d", 0),
                activeWorkers = s.optInt("active_workers", 0)
            )
        }
        val arr = resp.optJSONArray("suggestions") ?: JSONArray()
        suggestions.clear()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            suggestions.add(
                PostSuggestionItem(
                    id = o.optString("id"),
                    category = o.optString("category"),
                    occasionType = optStr(o, "occasion_type"),
                    badgeLabel = o.optString("badge_label"),
                    titleEn = o.optString("title_en"),
                    titleBn = o.optString("title_bn"),
                    captionEn = o.optString("caption_en"),
                    captionBn = o.optString("caption_bn"),
                    hashtags = o.optString("hashtags")
                )
            )
        }
    }

    suspend fun refreshPosts(statusFilter: String? = null) {
        val resp = ApiClient.getObj("/admin/posts${ApiClient.qs("status" to statusFilter)}")
        val arr = resp.optJSONArray("items") ?: JSONArray()
        posts.clear()
        for (i in 0 until arr.length()) {
            posts.add(parsePost(arr.getJSONObject(i)))
        }
    }

    suspend fun saveOrPublishPost(
        editingId: String?,
        category: String,
        occasionType: String?,
        title: String,
        captionBn: String,
        captionEn: String,
        hashtags: String,
        imageUrl: String?,
        publishNow: Boolean,
    ): FacebookPostRecord {
        val body = JSONObject()
            .put("category", category)
            .put("occasion_type", occasionType ?: JSONObject.NULL)
            .put("title", title.trim())
            .put("caption_bn", captionBn.trim())
            .put("caption_en", captionEn.trim())
            .put("hashtags", hashtags.trim())
            .put("image_url", imageUrl ?: JSONObject.NULL)
            .put("publish_now", publishNow)

        val record = if (editingId.isNullOrBlank()) {
            parsePost(ApiClient.postObj("/admin/posts", body))
        } else {
            parsePost(ApiClient.patchObj("/admin/posts/$editingId", body))
        }
        val idx = posts.indexOfFirst { it.id == record.id }
        if (idx >= 0) posts[idx] = record else posts.add(0, record)
        return record
    }

    suspend fun publishExisting(id: String): FacebookPostRecord {
        val record = parsePost(ApiClient.postObj("/admin/posts/$id/publish"))
        val idx = posts.indexOfFirst { it.id == record.id }
        if (idx >= 0) posts[idx] = record else posts.add(0, record)
        return record
    }
}
