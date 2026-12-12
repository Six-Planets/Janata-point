package com.janata.servicepoint.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.janata.servicepoint.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ApiException(
    override val message: String,
    val code: String = "ERROR",
    val status: Int = 0
) : Exception(message)

object ApiClient {
    private const val PREFS = "jsp_native_prefs"
    private const val KEY_SERVER = "server_url"
    private const val KEY_ACCESS = "access_token"
    private const val KEY_REFRESH = "refresh_token"
    private const val KEY_LANG = "lang"
    private const val KEY_DARK = "dark_mode"

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val refreshMutex = Mutex()

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    var onSessionExpired: (() -> Unit)? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun prefs() = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isProbablyEmulator(): Boolean {
        return Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.lowercase().contains("emulator") ||
            Build.MODEL.contains("Emulator") ||
            Build.MODEL.contains("sdk_gphone") ||
            Build.MODEL.contains("Android SDK built for")
    }

    fun getServer(): String {
        val saved = prefs()?.getString(KEY_SERVER, null)?.trim()?.trimEnd('/')
        if (!saved.isNullOrBlank()) return saved
        return if (isProbablyEmulator()) "http://10.0.2.2:3000" else BuildConfig.DEFAULT_API_BASE.trimEnd('/')
    }

    fun setServer(url: String) {
        val cleaned = url.trim().trimEnd('/')
        prefs()?.edit()?.apply {
            if (cleaned.isEmpty()) remove(KEY_SERVER) else putString(KEY_SERVER, cleaned)
            apply()
        }
    }

    fun getLang(): String = prefs()?.getString(KEY_LANG, "bn") ?: "bn"
    fun setLang(lang: String) {
        prefs()?.edit()?.putString(KEY_LANG, lang)?.apply()
    }

    fun getDarkMode(): Boolean? =
        if (prefs()?.contains(KEY_DARK) == true) prefs()?.getBoolean(KEY_DARK, false) else null

    fun setDarkMode(dark: Boolean) {
        prefs()?.edit()?.putBoolean(KEY_DARK, dark)?.apply()
    }

    fun hasTokens(): Boolean = !prefs()?.getString(KEY_ACCESS, null).isNullOrBlank()
    fun getAccessToken(): String? = prefs()?.getString(KEY_ACCESS, null)
    fun getRefreshToken(): String? = prefs()?.getString(KEY_REFRESH, null)

    fun saveTokens(access: String?, refresh: String?) {
        prefs()?.edit()?.apply {
            if (access.isNullOrBlank()) remove(KEY_ACCESS) else putString(KEY_ACCESS, access)
            if (refresh.isNullOrBlank()) remove(KEY_REFRESH) else putString(KEY_REFRESH, refresh)
            apply()
        }
    }

    fun fileUrl(relativeOrAbs: String?): String {
        if (relativeOrAbs.isNullOrBlank()) return ""
        return if (relativeOrAbs.startsWith("/")) "${getServer()}$relativeOrAbs" else relativeOrAbs
    }

    fun qs(vararg pairs: Pair<String, Any?>): String {
        val parts = pairs.mapNotNull { (k, v) ->
            val s = v?.toString()?.trim()
            if (s.isNullOrEmpty() || s == "null") null
            else "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(s, "UTF-8")}"
        }
        return if (parts.isEmpty()) "" else "?" + parts.joinToString("&")
    }

    private suspend fun tryRefreshToken(): Boolean = refreshMutex.withLock {
        val rt = getRefreshToken() ?: return@withLock false
        return@withLock withContext(Dispatchers.IO) {
            try {
                val body = JSONObject().put("refresh_token", rt).toString().toRequestBody(jsonMedia)
                val req = Request.Builder()
                    .url("${getServer()}/v1/auth/refresh")
                    .post(body)
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use false
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    val acc = json.optString("access_token")
                    val ref = json.optString("refresh_token")
                    if (acc.isNotBlank() && ref.isNotBlank()) {
                        saveTokens(acc, ref)
                        true
                    } else false
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    suspend fun requestRaw(
        method: String,
        path: String,
        jsonBody: Any? = null,
        rawBody: RequestBody? = null
    ): String = withContext(Dispatchers.IO) {
        val lang = getLang()
        fun buildReq(): Request {
            val builder = Request.Builder()
                .url("${getServer()}/v1$path")
                .header("Accept-Language", lang)
            getAccessToken()?.let { builder.header("Authorization", "Bearer $it") }

            val body: RequestBody? = when {
                rawBody != null -> rawBody
                jsonBody != null -> jsonBody.toString().toRequestBody(jsonMedia)
                method == "POST" || method == "PATCH" || method == "PUT" -> "{}".toRequestBody(jsonMedia)
                else -> null
            }
            builder.method(method, body)
            return builder.build()
        }

        fun executeOnce(): Pair<Int, String> {
            try {
                httpClient.newCall(buildReq()).execute().use { resp ->
                    return resp.code to (resp.body?.string() ?: "")
                }
            } catch (_: Exception) {
                val msg = if (lang == "en") {
                    "Cannot reach server (${getServer()}). Check Wi-Fi or tap Server settings."
                } else {
                    "সার্ভারে সংযোগ করা যাচ্ছে না (${getServer()})। সার্ভার ঠিকানা বা Wi-Fi দেখুন।"
                }
                throw ApiException(msg, "NETWORK", 0)
            }
        }

        var (status, text) = executeOnce()
        if (status == 401 && !path.startsWith("/auth/")) {
            if (tryRefreshToken()) {
                val retry = executeOnce()
                status = retry.first
                text = retry.second
            } else {
                saveTokens(null, null)
                withContext(Dispatchers.Main) { onSessionExpired?.invoke() }
            }
        }
        if (status == 204) return@withContext ""
        if (status !in 200..299) {
            val errObj = runCatching { JSONObject(text).optJSONObject("error") }.getOrNull()
            val message = errObj?.optString("message")?.takeIf { it.isNotBlank() }
                ?: "Request failed ($status)"
            val code = errObj?.optString("code")?.takeIf { it.isNotBlank() } ?: "ERROR"
            throw ApiException(message, code, status)
        }
        text
    }

    suspend fun getObj(path: String): JSONObject =
        JSONObject(requestRaw("GET", path).ifBlank { "{}" })

    suspend fun getArr(path: String): JSONArray =
        JSONArray(requestRaw("GET", path).ifBlank { "[]" })

    suspend fun postObj(path: String, body: JSONObject = JSONObject()): JSONObject {
        val raw = requestRaw("POST", path, jsonBody = body)
        return if (raw.isBlank()) JSONObject() else JSONObject(raw)
    }

    suspend fun patchObj(path: String, body: JSONObject): JSONObject {
        val raw = requestRaw("PATCH", path, jsonBody = body)
        return if (raw.isBlank()) JSONObject() else JSONObject(raw)
    }

    suspend fun delete(path: String) {
        requestRaw("DELETE", path)
    }

    /** Compresses large camera photos to <= 1400px JPEG on-device, then uploads to POST /v1/uploads. */
    suspend fun uploadPhoto(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw ApiException("Could not read image", "INVALID_IMAGE", 400)

        val jpegBytes = runCatching {
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching bytes
            val maxDim = 1400
            val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1))
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else decoded
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
            out.toByteArray()
        }.getOrDefault(bytes)

        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                "photo.jpg",
                jpegBytes.toRequestBody("image/jpeg".toMediaType())
            )
            .build()

        val resp = JSONObject(requestRaw("POST", "/uploads", rawBody = multipart))
        resp.optString("url")
    }

    /** Downloads a CSV report and opens Android's native Share / Save sheet via FileProvider. */
    suspend fun downloadAndShareCsv(context: Context, path: String, filename: String, mimeType: String = "text/csv") {
        val csvText = requestRaw("GET", path)
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            File(dir, filename).apply { writeText(csvText, Charsets.UTF_8) }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, filename)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, filename).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
