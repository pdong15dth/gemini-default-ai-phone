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
                section = "1. 必需权限（自动检查）",
                title = "Google 权限",
                subtitle = if (permissions.googleVivoGranted) {
                    "已全部开启：自启动 · 悬浮窗 · 锁屏"
                } else {
                    gDetail.missingGoogleSummary() ?: "需开启：自启动、悬浮窗、锁屏"
                },
                granted = permissions.googleVivoGranted && permissions.googleInstalled,
                required = true,
                pathSummary = "设置 → 应用 → Google → 权限 → 所有权限（自动滚动到需开启项）",
                steps = listOf(
                    "点击“打开 Google 权限”按钮 — 系统会自动滚动到页面底部，并高亮闪烁处于关闭状态的开关。",
                    "开启“自启动”、“悬浮窗”和“在锁屏上显示”。",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_vivo_perm_google,
                        label = "Google 权限",
                        spotlights = listOf(
                            SpotlightRect(65, 505, 1195, 735),
                            SpotlightRect(65, 785, 1195, 938),
                            SpotlightRect(65, 1160, 1195, 1315),
                        ),
                    ),
                ),
                openButtonLabel = "打开 Google 权限",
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
                section = "1. 必需权限（自动检查）",
                title = "Gemini 权限",
                subtitle = if (!permissions.targetInstalled) {
                    "未安装 Gemini 应用"
                } else if (permissions.geminiVivoGranted) {
                    "已全部开启 5 项设备管理权限"
                } else {
                    bDetail.missingGeminiSummary() ?: "需开启全部 5 项设备管理权限"
                },
                granted = permissions.geminiVivoGranted && permissions.targetInstalled,
                required = true,
                pathSummary = "设置 → 应用 → Gemini → 权限 → 所有权限（自动滚动到需开启项）",
                steps = listOf(
                    "点击“打开 Gemini 权限”按钮 — 系统会自动滚动到页面底部的 5 项设备管理权限。",
                    "开启全部 5 项权限：自启动、关联启动、悬浮窗、在锁屏上显示、后台弹出界面。",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_vivo_perm_gemini,
                        label = "Gemini 的 5 项权限",
                        spotlights = listOf(
                            SpotlightRect(65, 500, 1195, 1110),
                            SpotlightRect(65, 1315, 1195, 1645),
                        ),
                    ),
                ),
                openButtonLabel = if (permissions.targetInstalled) "打开 Gemini 权限" else "Gemini 设置",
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
                section = "1. 必需权限（自动检查）",
                title = "后台耗电（Google 和 Gemini）",
                subtitle = when {
                    permissions.bothBatteryUnrestricted -> "已为两者开启允许后台耗电"
                    !permissions.googleBatteryUnrestricted && !permissions.geminiBatteryUnrestricted ->
                        "已关闭：点击“开启 ↗”直接打开 Google 再打开 Gemini 的电池页面"
                    !permissions.googleBatteryUnrestricted ->
                        "已关闭：Google 尚未选择允许后台耗电"
                    else ->
                        "已关闭：Gemini 尚未选择允许后台耗电"
                },
                granted = permissions.bothBatteryUnrestricted,
                required = true,
                pathSummary = "应用耗电详情 → 后台耗电管理",
                steps = listOf(
                    "点击下方按钮直接打开缺少权限的应用（Google 或 Gemini）的电池页面 — 系统会自动滚动并高亮闪烁“后台耗电管理”项。",
                    "点击“后台耗电管理”项 → 选择第二行“允许后台耗电”（会自动高亮闪烁）。",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_battery_usage,
                        label = "1. 后台耗电管理",
                        spotlights = listOf(
                            SpotlightRect(65, 2015, 1195, 2245),
                        ),
                    ),
                    GuideImage(
                        resId = R.drawable.guide_battery_detail,
                        label = "2. 允许后台耗电",
                        spotlights = listOf(
                            SpotlightRect(65, 1170, 1195, 1420),
                        ),
                    ),
                ),
                openButtonLabel = when {
                    !permissions.googleBatteryUnrestricted -> "打开 Google 的后台耗电"
                    !permissions.geminiBatteryUnrestricted -> "打开 Gemini 的后台耗电"
                    else -> "打开后台耗电管理"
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
                section = "1. 必需权限（自动检查）",
                title = "默认数字助手",
                subtitle = when {
                    permissions.assistantDefault && permissions.screenContextEnabled ->
                        "已选择 Google 并开启使用屏幕数据"
                    !permissions.assistantDefault ->
                        "缺失：尚未选择 Google 作为默认助手"
                    else ->
                        "已关闭：“使用屏幕和应用数据”开关"
                },
                granted = permissions.assistantDefault && permissions.screenContextEnabled,
                required = true,
                pathSummary = "设置 → 应用 → 默认应用 → 数字助手",
                steps = listOf(
                    "点击下方“打开默认助手设置” — 系统会自动高亮闪烁需开启项。",
                    "选择“Google”作为默认助手，并开启紧邻其下的“使用屏幕和应用数据”开关。",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_default_assistant,
                        label = "默认数字助手",
                        spotlights = listOf(
                            SpotlightRect(70, 950, 1190, 1140),
                            SpotlightRect(65, 1400, 1195, 1795),
                        ),
                    ),
                ),
                openButtonLabel = "打开默认助手设置",
                onOpenSettings = {
                    Intents.openAssistantSettings(
                        context = context,
                        assistantAlreadySelected = permissions.assistantDefault && !permissions.screenContextEnabled,
                    )
                },
            ),
            PermissionGuideItem(
                id = "gemini_lockscreen",
                section = "2. Gemini 内设置与快捷按键",
                title = "锁屏上的 Gemini",
                subtitle = "Gemini 应用 → 头像 → 设置 → 设备控制",
                granted = true,
                required = false,
                pathSummary = "Gemini 应用 → 右上角头像 → 设置 → 设备控制 → 锁屏上的 Gemini",
                steps = listOf(
                    "打开 Gemini 应用 → 点击右上角头像（Avatar）→ 选择“设置”。",
                    "选择“设备控制” → “锁屏上的 Gemini” → 开启“无需解锁即可使用 Gemini？”。",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_gemini_device_control,
                        label = "第 1 步：设备控制",
                        spotlights = listOf(
                            SpotlightRect(65, 735, 1195, 1065),
                        ),
                    ),
                    GuideImage(
                        resId = R.drawable.guide_gemini_lockscreen,
                        label = "第 2 步：在锁屏上开启",
                        spotlights = listOf(
                            SpotlightRect(50, 730, 1210, 1035),
                        ),
                    ),
                ),
                openButtonLabel = "打开 Gemini 应用",
                onOpenSettings = { Intents.openGemini(context) },
            ),
            PermissionGuideItem(
                id = "voice_wakeup",
                section = "2. Gemini 内设置与快捷按键",
                title = "语音唤醒（“$wakePhrase”）",
                subtitle = "录制语音样本，免提唤起 Gemini",
                granted = true,
                required = false,
                pathSummary = "设置 → BlueAI → BlueLM 虚拟助手 → 语音唤醒",
                steps = listOf(
                    "点击下方“打开语音唤醒”。",
                    "开启开关，并朗读语音指令“$wakePhrase”4–5 次。",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_voice_wakeup,
                        label = "语音唤醒",
                        spotlights = listOf(
                            SpotlightRect(65, 1655, 1195, 2175),
                        ),
                    ),
                ),
                openButtonLabel = "打开语音唤醒",
                onOpenSettings = { Intents.openVoiceWakeSettings(context) },
            ),
            PermissionGuideItem(
                id = "smart_key",
                section = "2. Gemini 内设置与快捷按键",
                title = "智能键 / AI 侧键",
                subtitle = "分配：长按 → 语音助手",
                granted = true,
                required = false,
                pathSummary = "设置 → 快捷方式与无障碍 → 智能键",
                steps = listOf(
                    "点击下方“打开智能键设置”。",
                    "在“长按智能键时启用的功能”一项中，选择“语音助手”。",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_smart_key,
                        label = "智能键",
                        spotlights = listOf(
                            SpotlightRect(50, 2315, 1210, 2565),
                        ),
                    ),
                ),
                openButtonLabel = "打开智能键设置",
                onOpenSettings = { Intents.openSmartKey(context) },
            ),
            PermissionGuideItem(
                id = "shizuku",
                section = "3. 激活工具与银行安全",
                title = "内置引擎（6 位无线调试）",
                subtitle = when {
                    permissions.engineDaemonRunning && !permissions.devOptionsEnabled && !permissions.adbEnabled ->
                        "Engine 后台运行中 · 已关闭调试 ✓"
                    permissions.engineDaemonRunning ->
                        "内置引擎已在内存中连接（UID 2000）✓"
                    permissions.adbWifiEnabled && permissions.wirelessAdbPaired ->
                        "之前已配对 — 点击重新连接"
                    else -> "通过 6 位无线调试直连（无需外部应用）"
                },
                granted = permissions.engineDaemonRunning,
                required = false,
                pathSummary = "无线调试 → 直接在 AI Key Bridge 的通知中输入 6 位配对码",
                steps = listOf(
                    "点击下方按钮开启 6 位配对码输入通知，并直接打开开发者选项 → 无线调试页面。",
                    "开启无线调试 → 点击“使用配对码配对设备” → 在 AI Key Bridge 的通知栏中输入 6 位配对码。",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_shizuku,
                        label = "Engine 无线调试",
                        spotlights = listOf(
                            SpotlightRect(85, 2440, 585, 2790),
                        ),
                    ),
                ),
                openButtonLabel = when {
                    permissions.engineDaemonRunning -> "检查 Engine 连接"
                    permissions.adbWifiEnabled && permissions.wirelessAdbPaired -> "重新连接 Engine"
                    else -> "配对无线调试（6 位）"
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
                section = "3. 激活工具与银行安全",
                title = "Shizuku（外部应用 · 稳定备用）",
                subtitle = when {
                    permissions.shizukuPermissionGranted ->
                        "已授予 Shizuku 权限 ✓ · 内置引擎出错时自动备用"
                    permissions.shizukuBinderAlive ->
                        "Shizuku 运行中 — 点击立即授权"
                    permissions.shizukuAppInstalled ->
                        "已安装 Shizuku — 如需使用 Shizuku 备用，请打开应用并点击 Start"
                    else ->
                        "内置引擎出错时的稳定备用工具 — 点击下载 / 打开 Shizuku"
                },
                granted = permissions.shizukuPermissionGranted,
                required = false,
                pathSummary = "Shizuku 应用 → 配对无线调试 → 开始（Start）",
                steps = listOf(
                    "如果内置引擎在你的 ROM 版本上出错，请打开 Shizuku 应用 → 按配对说明操作，并点击“开始（Start）”。",
                    "返回 AI Key Bridge 并点击“授予 Shizuku 权限” — 应用会自动使用 Shizuku，或在两者之间自动切换备用。",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_shizuku,
                        label = "Shizuku 应用（备用）",
                        spotlights = listOf(
                            SpotlightRect(85, 2440, 585, 2790),
                        ),
                    ),
                ),
                openButtonLabel = when {
                    permissions.shizukuPermissionGranted -> "检查 Shizuku"
                    permissions.shizukuBinderAlive -> "立即授予 Shizuku 权限"
                    permissions.shizukuAppInstalled -> "打开 Shizuku 应用"
                    else -> "下载 / 打开 Shizuku 应用"
                },
                onOpenSettings = onConnectShizuku,
            ),
            PermissionGuideItem(
                id = "dev_options",
                section = "3. 激活工具与银行安全",
                title = "关闭开发者选项",
                subtitle = when {
                    !permissions.devOptionsEnabled && !permissions.adbEnabled ->
                        "已关闭 — 可正常使用银行应用和 VNeID ✓"
                    permissions.shizukuGranted ->
                        "已开启 — 点击让 Engine 立即关闭（脚本仍运行）"
                    else ->
                        "已开启 — 开启后台脚本后关闭即可使用银行"
                },
                granted = !permissions.devOptionsEnabled && !permissions.adbEnabled,
                required = false,
                pathSummary = "通过内置引擎自动关闭，或前往设置 → 开发者选项",
                steps = listOf(
                    "如果内置引擎正在运行，只需点击下方按钮 — 应用会立即自动关闭 USB 调试和开发者选项。",
                    "或者打开开发者选项，将页面顶部的总开关拨到“关闭”，即可使用所有银行应用和 VNeID。",
                ),
                images = listOf(
                    GuideImage(
                        resId = R.drawable.guide_dev_options,
                        label = "关闭开发者选项",
                        spotlights = listOf(
                            SpotlightRect(65, 375, 1195, 590),
                        ),
                        warmGlow = true,
                    ),
                ),
                openButtonLabel = if (permissions.shizukuGranted && (permissions.devOptionsEnabled || permissions.adbEnabled)) {
                    "立即关闭开发者选项"
                } else {
                    "打开开发者选项"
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
                "$requiredGranted / $requiredTotal 已开启",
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
            ScreenTitle("权限与设置", size = 25.sp)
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
                            "已全部开启 $requiredTotal/$requiredTotal 组必需权限！"
                        } else {
                            "还有 ${missingRequired.size} 项橙色条目需开启"
                        },
                        13.5.sp,
                        if (missingRequired.isEmpty()) CommunityTitle else TextMain,
                        weight = FontWeight.SemiBold,
                    )
                    BodyText(
                        if (missingRequired.isEmpty()) {
                            "点击“图片”查看指导截图，或点击“打开 ↗”直接进入设置。"
                        } else {
                            "点击橙色条目的“开启 ↗”按钮直接跳转到对应设置，或点击“图片”查看截图。"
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
                    nextMissing != null -> "立即开启：${nextMissing.title}"
                    onboarding -> "继续"
                    else -> "完成"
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
                    if (nextMissing != null) "跳过，进入下一步 →" else "稍后再说，直接进入应用",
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
            "图片",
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
            if (missing) "开启 ↗" else "打开 ↗",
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
                                "第 ${stepIndex + 1} / $totalSteps 项",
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
                                    if (item.granted) "已开启 ✓" else "缺失",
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
                            LucideIcon(R.drawable.lc_x, TextMain, 14.dp, contentDescription = "关闭")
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
                            text = "‹ 上一步",
                            onClick = { onPrev?.invoke() },
                            modifier = Modifier.weight(1f),
                            height = 40.dp,
                            radius = 11.dp,
                        )
                        OutlineCta(
                            text = if (onNext != null) "下一步 ›" else "关闭",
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
