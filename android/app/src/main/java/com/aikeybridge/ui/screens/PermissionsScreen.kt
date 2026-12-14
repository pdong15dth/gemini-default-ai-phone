package com.aikeybridge.ui.screens

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aikeybridge.R
import com.aikeybridge.data.ActiveConfig
import com.aikeybridge.data.AppSettings
import com.aikeybridge.data.PermissionSnapshot
import com.aikeybridge.ui.Intents
import com.aikeybridge.ui.components.BodyText
import com.aikeybridge.ui.components.Gap
import com.aikeybridge.ui.components.LucideIcon
import com.aikeybridge.ui.components.MonoText
import com.aikeybridge.ui.components.OutlineCta
import com.aikeybridge.ui.components.Panel
import com.aikeybridge.ui.components.PrimaryCta
import com.aikeybridge.ui.components.ScreenTitle
import com.aikeybridge.ui.components.SectionLabel
import com.aikeybridge.ui.components.SubHeader
import com.aikeybridge.ui.components.hairlineBottom
import com.aikeybridge.ui.theme.Accent
import com.aikeybridge.ui.theme.CommunityBg
import com.aikeybridge.ui.theme.CommunityLine
import com.aikeybridge.ui.theme.CommunityTitle
import com.aikeybridge.ui.theme.Danger
import com.aikeybridge.ui.theme.DangerBg
import com.aikeybridge.ui.theme.DangerLine
import com.aikeybridge.ui.theme.Hairline
import com.aikeybridge.ui.theme.Ink
import com.aikeybridge.ui.theme.Surface
import com.aikeybridge.ui.theme.Surface2
import com.aikeybridge.ui.theme.TextBody
import com.aikeybridge.ui.theme.TextDim
import com.aikeybridge.ui.theme.TextFaint
import com.aikeybridge.ui.theme.TextMain
import com.aikeybridge.ui.theme.Warn

/** Tọa độ vùng cần chiếu sáng (spotlight) trên khung ảnh gốc 1260 x 2800. */
internal data class SpotlightRect(
    val x1: Int,
    val y1: Int,
    val x2: Int,
    val y2: Int,
)

internal data class GuideImage(
    @DrawableRes val resId: Int,
    val label: String,
    val spotlights: List<SpotlightRect> = emptyList(),
    val warmGlow: Boolean = false,
)

internal data class PermissionGuideItem(
    val id: String,
    val section: String,
    val title: String,
    val subtitle: String,
    val granted: Boolean,
    val required: Boolean,
    val pathSummary: String,
    val steps: List<String>,
    val images: List<GuideImage>,
    val openButtonLabel: String,
    val onOpenSettings: () -> Unit,
)

@Composable
internal fun rememberPermissionGuideItems(
    config: ActiveConfig,
    permissions: PermissionSnapshot,
    settings: AppSettings,
    onRequestShizuku: () -> Unit,
    onConnectShizuku: () -> Unit = onRequestShizuku,
    onStartWirelessPairing: () -> Unit = {},
    onLockDevMode: () -> Unit = {},
): List<PermissionGuideItem> {
    val context = LocalContext.current
    val wakePhrase = config.profile.wakePhrase ?: "Hi Jovi"
    return remember(config, permissions, settings) {
        val gDetail = permissions.googleVivoDetail
        val bDetail = permissions.geminiVivoDetail
        listOf(
            PermissionGuideItem(
                id = "google_perms",
                section = "1. Required permissions (automatic check)",
                title = "Google permissions",
                subtitle = if (permissions.googleVivoGranted) {
                    "Enabled: Auto-start · Floating windows · Lock screen"
                } else {
                    gDetail.missingGoogleSummary() ?: "Enable Auto-start, Floating windows and Lock screen"
                },
                granted = permissions.googleVivoGranted && permissions.googleInstalled,
                required = true,
                pathSummary = "Settings → Apps → Google → Permissions → All permissions (auto-scrolls to the setting)",
                steps = listOf(
                    "Tap “Open Google permissions”. The phone scrolls down and highlights the disabled switch.",
                    "Enable “Auto-start”, “Floating windows” and “Show on lock screen”.",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_vivo_perm_google,
                        label = "Google permissions",
                        spotlights = listOf(
                            SpotlightRect(65, 595, 1195, 850),
                            SpotlightRect(65, 875, 1195, 1130),
                            SpotlightRect(65, 1155, 1195, 1410),
                        ),
                    ),
                ),
                openButtonLabel = "Open Google permissions",
                onOpenSettings = {
                    Intents.openAppPermissions(
                        context,
                        Intents.GOOGLE_PACKAGE,
                        gDetail.firstMissingGooglePerId(),
                    )
                },
            ),
            PermissionGuideItem(
                id = "gemini_perms",
                section = "1. Required permissions (automatic check)",
                title = "Gemini permissions",
                subtitle = if (!permissions.targetInstalled) {
                    "Gemini is not installed"
                } else if (permissions.geminiVivoGranted) {
                    "All 5 device management permissions enabled"
                } else {
                    bDetail.missingGeminiSummary() ?: "Enable all 5 device management permissions"
                },
                granted = permissions.geminiVivoGranted && permissions.targetInstalled,
                required = true,
                pathSummary = "Settings → Apps → Gemini → Permissions → All permissions (auto-scrolls to the setting)",
                steps = listOf(
                    "Tap “Open Gemini permissions” to scroll to the five device management permissions at the bottom.",
                    "Enable Auto-start, Linked startup, Floating windows, Show on lock screen and Background pop-ups.",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_vivo_perm_gemini,
                        label = "5 Gemini permissions",
                        spotlights = listOf(
                            SpotlightRect(65, 595, 1195, 850),
                            SpotlightRect(65, 875, 1195, 1130),
                            SpotlightRect(65, 1155, 1195, 1410),
                            SpotlightRect(65, 1435, 1195, 1690),
                            SpotlightRect(65, 1715, 1195, 1970),
                        ),
                    ),
                ),
                openButtonLabel = if (permissions.targetInstalled) "Open Gemini permissions" else "Install Gemini",
                onOpenSettings = {
                    if (permissions.targetInstalled) {
                        Intents.openAppPermissions(
                            context,
                            Intents.GEMINI_PACKAGE,
                            bDetail.firstMissingGeminiPerId(),
                        )
                    } else {
                        Intents.openPlayStore(context, Intents.GEMINI_PACKAGE)
                    }
                },
            ),
            PermissionGuideItem(
                id = "battery_bg",
                section = "1. Required permissions (automatic check)",
                title = "Background battery use (Google & Gemini)",
                subtitle = when {
                    permissions.bothBatteryUnrestricted -> "Background battery use allowed for both"
                    !permissions.googleBatteryUnrestricted && !permissions.geminiBatteryUnrestricted ->
                        "Off: Tap Enable ↗ to open battery settings for Google, then Gemini"
                    !permissions.googleBatteryUnrestricted ->
                        "Off: Google lacks background battery access"
                    else ->
                        "Off: Gemini lacks background battery access"
                },
                granted = permissions.bothBatteryUnrestricted,
                required = true,
                pathSummary = "App battery usage details → Background power management",
                steps = listOf(
                    "Tap below to open battery settings for the affected app (Google or Gemini). The phone scrolls to and highlights “Background power management”.",
                    "Tap “Background power management” → select the highlighted second option, “Allow background battery use”.",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_battery_usage,
                        label = "1. Background power management",
                        spotlights = listOf(
                            SpotlightRect(65, 595, 1195, 850),
                        ),
                    ),
                    GuideImage(
                        resId = R.drawable.guide_battery_detail,
                        label = "2. Allow background battery use",
                        spotlights = listOf(
                            SpotlightRect(65, 595, 1195, 850),
                        ),
                    ),
                ),
                openButtonLabel = when {
                    !permissions.googleBatteryUnrestricted -> "Open Google battery settings"
                    !permissions.geminiBatteryUnrestricted -> "Open Gemini battery settings"
                    else -> "Open background power management"
                },
                onOpenSettings = {
                    val targetPkg = when {
                        !permissions.googleBatteryUnrestricted -> Intents.GOOGLE_PACKAGE
                        !permissions.geminiBatteryUnrestricted -> Intents.GEMINI_PACKAGE
                        else -> Intents.GOOGLE_PACKAGE
                    }
                    Intents.openBackgroundBatterySettings(context, targetPkg)
                },
            ),
            PermissionGuideItem(
                id = "default_assistant",
                section = "1. Required permissions (automatic check)",
                title = "Default digital assistant",
                subtitle = when {
                    permissions.assistantDefault && permissions.screenContextEnabled ->
                        "Google selected and screen data enabled"
                    !permissions.assistantDefault ->
                        "Missing: Google is not the default assistant"
                    else ->
                        "Off: “Use screen and app data”"
                },
                granted = permissions.assistantDefault && permissions.screenContextEnabled,
                required = true,
                pathSummary = "Settings → Apps → Default apps → Digital assistant",
                steps = listOf(
                    "Tap “Open default assistant settings” below to highlight the required setting.",
                    "Select Google as the default assistant and enable “Use screen and app data” directly below.",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_default_assistant,
                        label = "Default assistant app",
                        spotlights = listOf(
                            SpotlightRect(65, 595, 1195, 850),
                            SpotlightRect(65, 875, 1195, 1130),
                        ),
                    ),
                ),
                openButtonLabel = "Open default assistant settings",
                onOpenSettings = {
                    Intents.openAssistantSettings(
                        context = context,
                        assistantAlreadySelected = permissions.assistantDefault && !permissions.screenContextEnabled,
                    )
                },
            ),
            PermissionGuideItem(
                id = "gemini_lockscreen",
                section = "2. Gemini settings & quick launch keys",
                title = "Gemini on lock screen",
                subtitle = "Gemini → Profile picture → Settings → Device control",
                granted = true,
                required = false,
                pathSummary = "Gemini → Profile picture (top right) → Settings → Device control → Gemini on lock screen",
                steps = listOf(
                    "Open Gemini, tap your profile picture at the top right and select Settings.",
                    "Select Device control → Gemini on lock screen → enable “Use Gemini without unlocking”.",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_gemini_device_control,
                        label = "Step 1: Device control",
                        spotlights = listOf(
                            SpotlightRect(65, 595, 1195, 850),
                            SpotlightRect(65, 875, 1195, 1130),
                        ),
                    ),
                    GuideImage(
                        resId = R.drawable.guide_gemini_lockscreen,
                        label = "Step 2: Enable on lock screen",
                        spotlights = listOf(
                            SpotlightRect(65, 595, 1195, 850),
                        ),
                    ),
                ),
                openButtonLabel = "Open Gemini",
                onOpenSettings = { Intents.openGemini(context) },
            ),
            PermissionGuideItem(
                id = "voice_wakeup",
                section = "2. Gemini settings & quick launch keys",
                title = "Voice wake-up (“$wakePhrase”)",
                subtitle = "Record your voice to invoke Gemini hands-free",
                granted = true,
                required = false,
                pathSummary = "Settings → BlueAI → BlueLM assistant → Voice wake-up",
                steps = listOf(
                    "Tap “Open voice wake-up” below.",
                    "Enable the switch and repeat “$wakePhrase” 4–5 times.",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_voice_wakeup,
                        label = "Voice wake-up",
                        spotlights = listOf(
                            SpotlightRect(65, 595, 1195, 850),
                            SpotlightRect(65, 875, 1195, 1130),
                        ),
                    ),
                ),
                openButtonLabel = "Open voice wake-up",
                onOpenSettings = { Intents.openVoiceWakeSettings(context) },
            ),
            PermissionGuideItem(
                id = "smart_key",
                section = "2. Gemini settings & quick launch keys",
                title = "Smart button / AI side key",
                subtitle = "Assign Press and hold → Voice assistant",
                granted = true,
                required = false,
                pathSummary = "Settings → Shortcuts & accessibility → Smart button",
                steps = listOf(
                    "Tap “Open smart button settings” below.",
                    "Under “Press and hold the smart button”, select “Voice assistant”.",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_smart_key,
                        label = "Smart button",
                        spotlights = listOf(
                            SpotlightRect(65, 595, 1195, 850),
                            SpotlightRect(65, 875, 1195, 1130),
                        ),
                    ),
                ),
                openButtonLabel = "Open smart button settings",
                onOpenSettings = { Intents.openSmartKey(context) },
            ),
            PermissionGuideItem(
                id = "shizuku",
                section = "3. Setup tools & banking security",
                title = "Internal engine (6-digit wireless debugging)",
                subtitle = when {
                    permissions.engineDaemonRunning && !permissions.devOptionsEnabled && !permissions.adbEnabled ->
                        "Engine running in background · debugging off ✓"
                    permissions.engineDaemonRunning ->
                        "Internal engine connected in memory (UID 2000) ✓"
                    permissions.adbWifiEnabled && permissions.wirelessAdbPaired ->
                        "Previously paired · tap to reconnect"
                    else -> "Connect directly with a 6-digit wireless debugging code (no external app)"
                },
                granted = permissions.engineDaemonRunning,
                required = false,
                pathSummary = "Wireless debugging → Enter 6 digits in the AI Key Bridge notification",
                steps = listOf(
                    "Tap below to show the code entry notification and open Developer options → Wireless debugging.",
                    "Enable Wireless debugging → tap “Pair device with pairing code” → enter 6 digits in the AI Key Bridge notification.",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_shizuku,
                        label = "Wireless debugging engine",
                        spotlights = listOf(
                            SpotlightRect(65, 595, 1195, 850),
                            SpotlightRect(65, 875, 1195, 1130),
                            SpotlightRect(65, 1155, 1195, 1410),
                        ),
                    ),
                ),
                openButtonLabel = when {
                    permissions.engineDaemonRunning -> "Check engine connection"
                    permissions.adbWifiEnabled && permissions.wirelessAdbPaired -> "Reconnect engine"
                    else -> "Pair wireless debugging (6 digits)"
                },
                onOpenSettings = {
                    if (permissions.engineDaemonRunning || (permissions.adbWifiEnabled && permissions.wirelessAdbPaired)) {
                        onRequestShizuku()
                    } else {
                        onStartWirelessPairing()
                    }
                },
            ),
            PermissionGuideItem(
                id = "shizuku_app",
                section = "3. Setup tools & banking security",
                title = "Shizuku (external backup)",
                subtitle = when {
                    permissions.shizukuPermissionGranted ->
                        "Shizuku authorized ✓ · automatic backup if the internal engine fails"
                    permissions.shizukuBinderAlive ->
                        "Shizuku running · tap to authorize"
                    permissions.shizukuAppInstalled ->
                        "Shizuku installed · open it and tap Start to enable backup"
                    else ->
                        "Backup if the internal engine fails · tap to download or open Shizuku"
                },
                granted = permissions.shizukuPermissionGranted,
                required = false,
                pathSummary = "Shizuku → Pair wireless debugging → Start",
                steps = listOf(
                    "If the internal engine fails on your ROM, open Shizuku, follow the pairing instructions and tap Start.",
                    "Return to AI Key Bridge and tap “Authorize Shizuku”. The app can switch automatically between the two tools.",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_backup,
                        label = "Shizuku app (backup)",
                        spotlights = listOf(
                            SpotlightRect(65, 595, 1195, 850),
                            SpotlightRect(65, 875, 1195, 1130),
                            SpotlightRect(65, 1155, 1195, 1410),
                        ),
                    ),
                ),
                openButtonLabel = when {
                    permissions.shizukuPermissionGranted -> "Check Shizuku"
                    permissions.shizukuBinderAlive -> "Authorize Shizuku now"
                    permissions.shizukuAppInstalled -> "Open Shizuku"
                    else -> "Download / open Shizuku"
                },
                onOpenSettings = onConnectShizuku,
            ),
            PermissionGuideItem(
                id = "dev_options",
                section = "3. Setup tools & banking security",
                title = "Disable Developer options",
                subtitle = when {
                    !permissions.devOptionsEnabled && !permissions.adbEnabled ->
                        "Off · Ready for banking apps & VNeID ✓"
                    permissions.shizukuGranted ->
                        "On · tap to disable via engine (script keeps running)"
                    else ->
                        "On · disable after starting the background script for banking apps"
                },
                granted = !permissions.devOptionsEnabled && !permissions.adbEnabled,
                required = false,
                pathSummary = "Disable via the internal engine or Settings → Developer options",
                steps = listOf(
                    "If the internal engine is running, tap below to disable USB debugging and Developer options immediately.",
                    "Alternatively, open Developer options and turn off the main switch at the top for banking apps and VNeID.",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_dev_options,
                        label = "Disable Developer options",
                        spotlights = listOf(
                            SpotlightRect(65, 595, 1195, 850),
                        ),
                        warmGlow = true,
                    ),
                ),
                openButtonLabel = if (permissions.shizukuGranted && (permissions.devOptionsEnabled || permissions.adbEnabled)) {
                    "Disable Developer options now"
                } else {
                    "Open Developer options"
                },
                onOpenSettings = {
                    if (permissions.shizukuGranted && (permissions.devOptionsEnabled || permissions.adbEnabled)) {
                        onLockDevMode()
                    } else {
                        Intents.openDeveloperSettings(context)
                    }
                },
            ),
        )
    }
}

@Composable
fun PermissionsScreen(
    config: ActiveConfig,
    permissions: PermissionSnapshot,
    settings: AppSettings,
    onboarding: Boolean,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
    onToggleAutostart: (Boolean) -> Unit,
    onRequestShizuku: () -> Unit,
    onConnectShizuku: () -> Unit = onRequestShizuku,
    onStartWirelessPairing: () -> Unit = {},
    onLockDevMode: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var activeGuideIndex by rememberSaveable { mutableIntStateOf(-1) }
    val items = rememberPermissionGuideItems(
        config = config,
        permissions = permissions,
        settings = settings,
        onRequestShizuku = onRequestShizuku,
        onConnectShizuku = onConnectShizuku,
        onStartWirelessPairing = onStartWirelessPairing,
        onLockDevMode = onLockDevMode,
    )

    val missingRequired = items.filter { it.required && !it.granted }
    val requiredTotal = items.count { it.required }
    val requiredGranted = requiredTotal - missingRequired.size

    Column(modifier.fillMaxSize()) {
        SubHeader(onBack = onBack) {
            MonoText(
                "$requiredGranted / $requiredTotal ENABLED",
                10.sp,
                if (missingRequired.isEmpty()) Accent else Warn,
                letterSpacing = 1.sp,
            )
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 8.dp),
        ) {
            ScreenTitle("Permissions & settings", size = 25.sp)
            Gap(8.dp)

            // Hộp tóm tắt trạng thái cực kỳ gọn gàng
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(if (missingRequired.isEmpty()) CommunityBg else DangerBg)
                    .border(
                        1.dp,
                        if (missingRequired.isEmpty()) CommunityLine else DangerLine,
                        RoundedCornerShape(15.dp),
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background((if (missingRequired.isEmpty()) Accent else Warn).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(
                        if (missingRequired.isEmpty()) R.drawable.lc_check else R.drawable.lc_shield_alert,
                        if (missingRequired.isEmpty()) Accent else Warn,
                        16.dp,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BodyText(
                        if (missingRequired.isEmpty()) {
                            "All $requiredTotal/$requiredTotal required permission groups enabled!"
                        } else {
                            "Enable the remaining ${missingRequired.size} orange items"
                        },
                        13.5.sp,
                        if (missingRequired.isEmpty()) CommunityTitle else TextMain,
                        weight = FontWeight.SemiBold,
                    )
                    BodyText(
                        if (missingRequired.isEmpty()) {
                            "Tap “Image” for an illustration or “Open ↗” to go to settings."
                        } else {
                            "Tap “Enable ↗” on an orange row to open its settings or “Image” for an illustration."
                        },
                        11.5.sp,
                        if (missingRequired.isEmpty()) TextDim else Warn,
                        lineHeight = 16.sp,
                    )
                }
            }

            val sections = remember(items) { items.groupBy { it.section } }
            sections.entries.forEach { (sectionTitle, sectionItems) ->
                SectionLabel(sectionTitle, Modifier.padding(top = 16.dp, bottom = 4.dp))
                Panel {
                    sectionItems.forEachIndexed { idx, item ->
                        val globalIndex = items.indexOf(item)
                        CleanPermRow(
                            item = item,
                            divider = idx != sectionItems.lastIndex,
                            onOpenSettings = item.onOpenSettings,
                            onOpenGuide = { activeGuideIndex = globalIndex },
                        )
                    }
                }
            }

            Gap(20.dp)
        }

        // Thanh dưới đáy chỉ có đúng 1 nút chính rõ ràng
        Column(
            Modifier
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 12.dp),
        ) {
            val nextMissing = missingRequired.firstOrNull()
            PrimaryCta(
                text = when {
                    nextMissing != null -> "Enable now: ${nextMissing.title}"
                    onboarding -> "Continue"
                    else -> "Done"
                },
                onClick = {
                    if (nextMissing != null) {
                        nextMissing.onOpenSettings()
                    } else {
                        onContinue()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = if (nextMissing != null) R.drawable.lc_arrow_up_right else R.drawable.lc_arrow_right,
            )
            if (onboarding) {
                BodyText(
                    if (nextMissing != null) "Skip to next step →" else "Later · enter app",
                    12.5.sp,
                    TextDim,
                    Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = if (nextMissing != null) onContinue else onSkip,
                        )
                        .padding(vertical = 10.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (activeGuideIndex in items.indices) {
        val currentItem = items[activeGuideIndex]
        PermissionGuideDialog(
            item = currentItem,
            stepIndex = activeGuideIndex,
            totalSteps = items.size,
            onDismiss = { activeGuideIndex = -1 },
            onPrev = if (activeGuideIndex > 0) {
                { activeGuideIndex-- }
            } else {
                null
            },
            onNext = if (activeGuideIndex < items.lastIndex) {
                { activeGuideIndex++ }
            } else {
                null
            },
        )
    }
}

@Composable
internal fun CleanPermRow(
    item: PermissionGuideItem,
    divider: Boolean,
    onOpenSettings: () -> Unit,
    onOpenGuide: () -> Unit,
) {
    val missing = item.required && !item.granted
    Row(
        Modifier
            .fillMaxWidth()
            .hairlineBottom(divider)
            .clickable(role = Role.Button, onClick = onOpenSettings)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Biểu tượng trạng thái: Xanh ✓ nếu đã bật, Cam ! nếu đang thiếu
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(
                    when {
                        missing -> Warn.copy(alpha = 0.16f)
                        item.granted -> Accent.copy(alpha = 0.14f)
                        else -> Surface2
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            LucideIcon(
                when {
                    missing -> R.drawable.lc_shield_alert
                    item.granted -> R.drawable.lc_check
                    else -> R.drawable.lc_sparkles
                },
                when {
                    missing -> Warn
                    item.granted -> Accent
                    else -> TextDim
                },
                14.dp,
            )
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BodyText(
                item.title,
                13.5.sp,
                if (missing) Warn else TextMain,
                weight = if (missing) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 2,
                lineHeight = 18.sp,
            )
            MonoText(
                item.subtitle,
                9.5.sp,
                when {
                    missing -> Warn
                    item.granted && item.required -> Accent
                    else -> TextDim
                },
                maxLines = 2,
            )
        }

        // Nút mở Ảnh hướng dẫn
        MonoText(
            "Image",
            9.5.sp,
            TextBody,
            Modifier
                .clip(CircleShape)
                .background(Surface2)
                .border(1.dp, Hairline, CircleShape)
                .clickable(role = Role.Button, onClick = onOpenGuide)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )

        // Nút mở thẳng Cài đặt
        MonoText(
            if (missing) "Enable ↗" else "Open ↗",
            9.5.sp,
            if (missing) Ink else Accent,
            Modifier
                .clip(CircleShape)
                .background(if (missing) Warn else Accent.copy(alpha = 0.12f))
                .border(
                    1.dp,
                    if (missing) Warn else Accent.copy(alpha = 0.35f),
                    CircleShape,
                )
                .clickable(role = Role.Button, onClick = onOpenSettings)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
internal fun PermissionGuideDialog(
    item: PermissionGuideItem,
    stepIndex: Int,
    totalSteps: Int,
    onDismiss: () -> Unit,
    onPrev: (() -> Unit)?,
    onNext: (() -> Unit)?,
) {
    var selectedImageIdx by remember(item.id) { mutableIntStateOf(0) }
    val currentImage = item.images.getOrElse(selectedImageIdx) { item.images.first() }
    val scrollState = rememberScrollState(0)

    LaunchedEffect(item.id, selectedImageIdx, scrollState.maxValue) {
        if (scrollState.maxValue <= 0 || scrollState.maxValue == Int.MAX_VALUE) return@LaunchedEffect
        val firstSpotY = currentImage.spotlights.firstOrNull()?.y1 ?: 0
        when {
            firstSpotY >= 1450 -> scrollState.animateScrollTo((scrollState.maxValue * 0.72f).toInt())
            firstSpotY >= 900 -> scrollState.animateScrollTo((scrollState.maxValue * 0.35f).toInt())
            else -> scrollState.scrollTo(0)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Surface)
                    .border(1.dp, Hairline, RoundedCornerShape(22.dp)),
            ) {
                // 1. Header cố định ở trên cùng
                Column(
                    Modifier
                        .fillMaxWidth()
                        .hairlineBottom(true)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MonoText(
                                "ITEM ${stepIndex + 1} / $totalSteps",
                                10.sp,
                                Accent,
                                Modifier
                                    .clip(CircleShape)
                                    .background(Accent.copy(alpha = 0.12f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                letterSpacing = 1.sp,
                            )
                            if (item.required) {
                                MonoText(
                                    if (item.granted) "ENABLED ✓" else "MISSING",
                                    9.5.sp,
                                    if (item.granted) Accent else Warn,
                                )
                            }
                        }
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Surface2)
                                .clickable(role = Role.Button, onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            LucideIcon(R.drawable.lc_x, TextMain, 14.dp, contentDescription = "Close")
                        }
                    }

                    BodyText(item.title, 16.5.sp, TextMain, weight = FontWeight.SemiBold)

                    if (item.images.size > 1) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item.images.forEachIndexed { idx, img ->
                                val selected = idx == selectedImageIdx
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) Accent.copy(alpha = 0.14f) else Surface2)
                                        .border(1.dp, if (selected) Accent else Hairline, RoundedCornerShape(10.dp))
                                        .clickable(role = Role.Button) { selectedImageIdx = idx }
                                        .padding(vertical = 7.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    MonoText(
                                        img.label,
                                        9.5.sp,
                                        if (selected) Accent else TextDim,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Nội dung ở giữa cho phép cuộn mượt từ đầu đến cuối ảnh & hướng dẫn
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Surface2)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MonoText(item.pathSummary, 9.5.sp, Accent, maxLines = 2)
                        item.steps.forEachIndexed { i, stepText ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                MonoText("${i + 1}.", 10.5.sp, Accent, Modifier.padding(top = 1.dp))
                                BodyText(stepText, 12.sp, TextBody, Modifier.weight(1f), lineHeight = 17.sp)
                            }
                        }
                    }

                    SpotlightScreenshot(
                        image = currentImage,
                        contentDescription = item.title,
                    )
                }

                // 3. Cụm nút Action cố định ở đáy popup (không bao giờ bị trôi hay khuất)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Surface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrimaryCta(
                        text = item.openButtonLabel,
                        onClick = item.onOpenSettings,
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = R.drawable.lc_arrow_up_right,
                        height = 46.dp,
                        radius = 13.dp,
                    )

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlineCta(
                            text = "‹ Previous",
                            onClick = { onPrev?.invoke() },
                            modifier = Modifier.weight(1f),
                            height = 40.dp,
                            radius = 11.dp,
                        )
                        OutlineCta(
                            text = if (onNext != null) "Next ›" else "Close",
                            onClick = { if (onNext != null) onNext() else onDismiss() },
                            modifier = Modifier.weight(1f),
                            height = 40.dp,
                            radius = 11.dp,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Hiển thị ảnh chụp màn hình sạch kết hợp hiệu ứng Spotlight chiếu sáng + hào quang phát sáng mềm (Breathing Light Bloom)
 * thay vì vẽ khung viền xanh thô cứng.
 */
@Composable
private fun SpotlightScreenshot(
    image: GuideImage,
    contentDescription: String,
) {
    val transition = rememberInfiniteTransition(label = "spotlightGlow")
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )

    val outerGlowColor = if (image.warmGlow) Color(0xFFFFB547) else Color(0xFFC6FF3D)
    val innerBloomColor = if (image.warmGlow) Color(0xFFFFE6BE) else Color(0xFFF0FFCC)

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Ink)
            .border(1.dp, Hairline, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(image.resId),
            contentDescription = contentDescription,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(540f / 1200f)
                .drawWithContent {
                    drawContent()
                    if (image.spotlights.isEmpty()) return@drawWithContent

                    val sx = size.width / 1260f
                    val sy = size.height / 2800f
                    val corner = 30f * sx

                    val fullPath = Path().apply {
                        addRect(Rect(0f, 0f, size.width, size.height))
                    }
                    val cutoutPath = Path()
                    val rects = image.spotlights.map { s ->
                        val rect = Rect(
                            left = s.x1 * sx,
                            top = s.y1 * sy,
                            right = s.x2 * sx,
                            bottom = s.y2 * sy,
                        )
                        cutoutPath.addRoundRect(
                            RoundRect(
                                rect = rect,
                                cornerRadius = CornerRadius(corner, corner),
                            ),
                        )
                        rect
                    }

                    // 1. Làm tối dịu vùng ngoài (Spotlight Backdrop) để vùng cần bật nổi bật sáng rõ
                    val dimPath = Path.combine(PathOperation.Difference, fullPath, cutoutPath)
                    drawPath(dimPath, Color.Black.copy(alpha = 0.62f))

                    // 2. Vẽ quầng sáng lan tỏa đa lớp (Gaussian Light Bloom) bằng BlurMaskFilter
                    drawIntoCanvas { canvas ->
                        val native = canvas.nativeCanvas
                        val widePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                            style = AndroidPaint.Style.STROKE
                            strokeWidth = 18f * sx
                            color = outerGlowColor.copy(alpha = 0.42f * pulse).toArgb()
                            maskFilter = BlurMaskFilter((28f * sx).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                        }
                        val tightPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                            style = AndroidPaint.Style.STROKE
                            strokeWidth = 7f * sx
                            color = innerBloomColor.copy(alpha = 0.65f * pulse).toArgb()
                            maskFilter = BlurMaskFilter((10f * sx).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                        }
                        for (r in rects) {
                            native.drawRoundRect(r.left, r.top, r.right, r.bottom, corner, corner, widePaint)
                            native.drawRoundRect(r.left, r.top, r.right, r.bottom, corner, corner, tightPaint)
                        }
                    }

                    // 3. Ánh sáng viền thủy tinh siêu mảnh (1.2dp) ôm sát vùng chiếu sáng
                    val rimStroke = Stroke(width = 1.2.dp.toPx())
                    val rimColor = innerBloomColor.copy(alpha = 0.35f + 0.35f * pulse)
                    for (r in rects) {
                        drawRoundRect(
                            color = rimColor,
                            topLeft = r.topLeft,
                            size = r.size,
                            cornerRadius = CornerRadius(corner, corner),
                            style = rimStroke,
                        )
                    }
                },
        )
    }
}
