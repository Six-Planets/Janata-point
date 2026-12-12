package com.janata.servicepoint.ui.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janata.servicepoint.BuildConfig
import com.janata.servicepoint.data.ApiClient
import com.janata.servicepoint.data.ApiException
import com.janata.servicepoint.ui.components.ErrorBanner
import com.janata.servicepoint.ui.components.InfoBanner
import com.janata.servicepoint.ui.components.JanataCard
import com.janata.servicepoint.ui.theme.Emerald500
import com.janata.servicepoint.ui.theme.Emerald700
import com.janata.servicepoint.ui.theme.Emerald900
import com.janata.servicepoint.ui.theme.LocalI18n
import com.janata.servicepoint.ui.theme.Saffron500
import com.janata.servicepoint.ui.theme.*
import com.janata.servicepoint.ui.components.LimeBadge
import com.janata.servicepoint.ui.theme.SuccessGreen
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun LoginScreen(
    onSignedIn: suspend (access: String, refresh: String) -> Unit,
    previewServerConnected: Boolean? = null,
) {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf("phone") } // "phone" | "code"
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var devCode by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var serverUrl by remember { mutableStateOf(ApiClient.getServer()) }
    var serverSheetOpen by remember { mutableStateOf(false) }
    var serverConnected by remember { mutableStateOf(previewServerConnected) }
    var serverDevLogin by remember { mutableStateOf(true) }

    fun checkServer() {
        if (previewServerConnected != null) return
        scope.launch {
            serverConnected = null
            try {
                val meta = ApiClient.getObj("/meta")
                serverDevLogin = meta.optBoolean("dev_login", false)
                serverConnected = true
                error = null
            } catch (_: Exception) {
                serverConnected = false
            }
        }
    }

    LaunchedEffect(Unit) { checkServer() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Stitch editorial header: flat forest-deep block (no gradient, no decorative rings)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                .background(BrandHeader)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top utility bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier.clickable { serverSheetOpen = !serverSheetOpen }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    when (serverConnected) {
                                        true -> Color(0xFF4ADE80)
                                        false -> Color(0xFFF87171)
                                        null -> Saffron500
                                    }
                                )
                        )
                        Icon(Icons.Rounded.Dns, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text(
                            text = serverUrl.removePrefix("http://").removePrefix("https://"),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = i18n.toggleDark) {
                        Icon(
                            imageVector = if (i18n.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Theme",
                            tint = Color.White
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier.clickable { i18n.setLang(if (i18n.lang == "bn") "en" else "bn") }
                    ) {
                        Text(
                            text = if (i18n.lang == "bn") "English" else "বাংলা",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Brand emblem & hero headline
            Surface(
                shape = CircleShape,
                color = ElectricLime,
                modifier = Modifier.size(68.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "জ",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnElectricLime
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = i18n.t("Janata Service Point", "জনতা সার্ভিস পয়েন্ট"),
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = i18n.t(
                    "Trusted home services & rentals in your town",
                    "আপনার শহরের বিশ্বস্ত হোম সার্ভিস ও বাসা ভাড়া"
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = StitchMint,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            LimeBadge(i18n.t("CASH AFTER WORK · 0% RENT FEE", "কাজ শেষে নগদ · ভাড়ায় ০% ফি"))

            Spacer(Modifier.height(20.dp))

            // Collapsible server config card
            AnimatedVisibility(visible = serverSheetOpen || serverConnected == false) {
                JanataCard(
                    modifier = Modifier.padding(bottom = 14.dp),
                    padding = 16.dp
                ) {
                    Text(
                        text = i18n.t("API Server Address", "সার্ভার ঠিকানা"),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = serverUrl == "http://10.0.2.2:3000",
                            onClick = {
                                serverUrl = "http://10.0.2.2:3000"
                                ApiClient.setServer(serverUrl)
                                checkServer()
                            },
                            label = { Text("Emulator (10.0.2.2)") }
                        )
                        FilterChip(
                            selected = serverUrl == BuildConfig.DEFAULT_API_BASE,
                            onClick = {
                                serverUrl = BuildConfig.DEFAULT_API_BASE
                                ApiClient.setServer(serverUrl)
                                checkServer()
                            },
                            label = { Text("Wi-Fi LAN") }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        singleLine = true,
                        placeholder = { Text("http://192.168.0.10:3000") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                ApiClient.setServer(serverUrl)
                                serverSheetOpen = false
                                checkServer()
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(i18n.t("Save & test", "সংরক্ষণ ও পরীক্ষা"))
                        }
                    }
                }
            }

            // Main OTP Login Card
            JanataCard(padding = 22.dp) {
                if (step == "phone") {
                    Text(
                        text = i18n.t("Sign in with mobile", "মোবাইল নম্বর দিয়ে লগইন"),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = i18n.t(
                            "We'll send a 6-digit verification code via SMS.",
                            "আপনার নম্বরে ৬ সংখ্যার ওটিপি কোড পাঠানো হবে।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(i18n.t("Mobile number", "মোবাইল নম্বর")) },
                        placeholder = { Text("01XXXXXXXXX") },
                        leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    ErrorBanner(error)
                    if (error != null) Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (phone.isBlank()) return@Button
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    val r = ApiClient.postObj("/auth/otp/request", JSONObject().put("phone", phone.trim()))
                                    val dc = r.optString("dev_code").takeIf { it.isNotBlank() }
                                    devCode = dc
                                    if (dc != null) code = dc
                                    step = "code"
                                } catch (e: Exception) {
                                    error = e.message
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy && phone.trim().length >= 10,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (busy) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text(i18n.t("Send OTP code", "কোড পাঠান"), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                } else {
                    Text(
                        text = i18n.t("Enter verification code", "যাচাইকরণ কোড লিখুন"),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${i18n.t("Sent to", "পাঠানো হয়েছে")} $phone",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (devCode != null) {
                        Spacer(Modifier.height(10.dp))
                        InfoBanner("${i18n.t("Test mode OTP:", "টেস্ট মোড কোড:")} $devCode")
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = code,
                        onValueChange = { if (it.length <= 6) code = it.filter(Char::isDigit) },
                        label = { Text(i18n.t("6-digit OTP", "৬ সংখ্যার কোড")) },
                        leadingIcon = { Icon(Icons.Rounded.VerifiedUser, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    ErrorBanner(error)
                    if (error != null) Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    val r = ApiClient.postObj(
                                        "/auth/otp/verify",
                                        JSONObject().put("phone", phone.trim()).put("code", code.trim())
                                    )
                                    onSignedIn(r.getString("access_token"), r.getString("refresh_token"))
                                } catch (e: Exception) {
                                    error = e.message
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy && code.length == 6,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (busy) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text(i18n.t("Verify & Sign In", "যাচাই ও লগইন"), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { step = "phone"; error = null }, modifier = Modifier.fillMaxWidth()) {
                        Text(i18n.t("Change phone number", "নম্বর পরিবর্তন করুন"))
                    }
                }
            }

            // 1-Tap Developer Role Dock (Test builds or server DEV_LOGIN=true)
            if (BuildConfig.DEV_LOGIN || serverDevLogin) {
                Spacer(Modifier.height(16.dp))
                JanataCard(padding = 18.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = i18n.t("Instant Demo Login", "ডেভেলপার ১-ট্যাপ লগইন"),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "DEV",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = i18n.t(
                            "Explore any role immediately with pre-seeded town data:",
                            "এক ট্যাপে যেকোনো ভূমিকায় অ্যাপটি ঘুরে দেখুন:"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))

                    fun devSignIn(role: String) {
                        scope.launch {
                            busy = true
                            error = null
                            try {
                                val r = ApiClient.postObj("/auth/dev-login", JSONObject().put("role", role))
                                onSignedIn(r.getString("access_token"), r.getString("refresh_token"))
                            } catch (e: ApiException) {
                                error = if (e.status == 404 || e.status == 405) {
                                    i18n.t(
                                        "Set DEV_LOGIN=true in backend/.env and restart the server.",
                                        "backend/.env এ DEV_LOGIN=true দিয়ে সার্ভার আবার চালু করুন।"
                                    )
                                } else e.message
                            } catch (e: Exception) {
                                error = e.message
                            } finally {
                                busy = false
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DevRoleTile(
                            icon = Icons.Rounded.Person,
                            title = i18n.t("Customer", "গ্রাহক"),
                            subtitle = i18n.t("Book & rent", "বুকিং ও ভাড়া"),
                            accent = Emerald500,
                            enabled = !busy,
                            onClick = { devSignIn("customer") },
                            modifier = Modifier.weight(1f)
                        )
                        DevRoleTile(
                            icon = Icons.Rounded.Construction,
                            title = i18n.t("Worker", "কর্মী"),
                            subtitle = i18n.t("Jobs & GPS", "কাজ ও আয়"),
                            accent = Saffron500,
                            enabled = !busy,
                            onClick = { devSignIn("worker") },
                            modifier = Modifier.weight(1f)
                        )
                        DevRoleTile(
                            icon = Icons.Rounded.AdminPanelSettings,
                            title = i18n.t("Admin", "অ্যাডমিন"),
                            subtitle = i18n.t("Control", "নিয়ন্ত্রণ"),
                            accent = Color(0xFF3B82F6),
                            enabled = !busy,
                            onClick = { devSignIn("admin") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "v${com.janata.servicepoint.BuildConfig.VERSION_NAME} · Stitch design",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DevRoleTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(text = title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ProfileSetupScreen(onCompleted: suspend () -> Unit) {
    val i18n = LocalI18n.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        JanataCard(padding = 24.dp) {
            Text(text = i18n.t("Welcome!", "স্বাগতম!"), style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = i18n.t("What should workers and neighbours call you?", "আপনার নাম লিখুন:"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(i18n.t("Your full name", "আপনার নাম")) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            ErrorBanner(error)
            Button(
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        try {
                            ApiClient.patchObj(
                                "/me",
                                JSONObject().put("name", name.trim()).put("language", i18n.lang)
                            )
                            onCompleted()
                        } catch (e: Exception) {
                            error = e.message
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = !busy && name.trim().length >= 2,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(i18n.t("Continue", "এগিয়ে যান"), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
