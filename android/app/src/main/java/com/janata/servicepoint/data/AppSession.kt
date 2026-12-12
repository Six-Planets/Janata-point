package com.janata.servicepoint.data

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

class AppSession(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var me by mutableStateOf<UserMe?>(null)
        private set

    var loading by mutableStateOf(true)
        private set

    var lang by mutableStateOf(ApiClient.getLang())
        private set

    var darkOverride by mutableStateOf(ApiClient.getDarkMode())
        private set

    var unreadCount by mutableIntStateOf(0)
        private set

    var newJobToast by mutableStateOf<BookingItem?>(null)
        private set

    private var knownWorkerJobIds: Set<String>? = null

    init {
        ApiClient.onSessionExpired = {
            me = null
            unreadCount = 0
            knownWorkerJobIds = null
        }
        scope.launch {
            reloadMe()
            loading = false
        }
        // Background unread badge polling (every 20s)
        scope.launch {
            while (true) {
                if (me != null) refreshUnread()
                delay(20_000)
            }
        }
        // Worker new-job watcher (every 15s, SRS UC-05)
        scope.launch {
            while (true) {
                if (me?.role == "worker") checkWorkerNewJobs()
                delay(15_000)
            }
        }
    }

    fun updateLang(newLang: String) {
        lang = newLang
        ApiClient.setLang(newLang)
    }

    fun toggleDark(currentlyDark: Boolean) {
        val next = !currentlyDark
        darkOverride = next
        ApiClient.setDarkMode(next)
    }

    fun dismissJobToast() {
        newJobToast = null
    }

    suspend fun reloadMe() {
        if (!ApiClient.hasTokens()) {
            me = null
            return
        }
        try {
            val u = parseMe(ApiClient.getObj("/me"))
            me = u
            if (u.language == "bn" || u.language == "en") {
                updateLang(u.language)
            }
            refreshUnread()
        } catch (_: Exception) {
            me = null
        }
    }

    suspend fun signInWithTokens(access: String, refresh: String) {
        ApiClient.saveTokens(access, refresh)
        knownWorkerJobIds = null
        reloadMe()
    }

    suspend fun signOut() {
        val rt = ApiClient.getRefreshToken()
        if (!rt.isNullOrBlank()) {
            runCatching { ApiClient.postObj("/auth/logout", JSONObject().put("refresh_token", rt)) }
        }
        ApiClient.saveTokens(null, null)
        me = null
        unreadCount = 0
        knownWorkerJobIds = null
    }

    fun refreshUnreadAsync() {
        scope.launch { refreshUnread() }
    }

    private suspend fun refreshUnread() {
        runCatching {
            val r = ApiClient.getObj("/notifications/unread-count")
            unreadCount = r.optInt("count", 0)
        }
    }

    private suspend fun checkWorkerNewJobs() {
        runCatching {
            val obj = ApiClient.getObj("/worker/jobs${ApiClient.qs("status" to "active", "per_page" to 50)}")
            val jobs = parsePaged(obj, ::parseBooking).data
            val currentIds = jobs.map { it.id }.toSet()
            val prev = knownWorkerJobIds
            if (prev != null) {
                val fresh = jobs.firstOrNull { it.id !in prev && it.status == "assigned" }
                if (fresh != null) {
                    triggerAlertFeedback()
                    newJobToast = fresh
                }
            }
            knownWorkerJobIds = currentIds
        }
    }

    private fun triggerAlertFeedback() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 350)
        }
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 240, 120, 240), -1))
        }
    }
}
