package com.aikeybridge.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aikeybridge.R
import com.aikeybridge.restartApp
import com.aikeybridge.data.ActiveConfig
import com.aikeybridge.data.PermissionSnapshot
import com.aikeybridge.data.ShellBackend
import com.aikeybridge.ui.Format
import com.aikeybridge.ui.Intents
import com.aikeybridge.ui.SetupStepUi
import com.aikeybridge.ui.SetupUiState
import com.aikeybridge.ui.StepStatus
import com.aikeybridge.ui.components.BodyText
import com.aikeybridge.ui.components.Chip
import com.aikeybridge.ui.components.Gap
import com.aikeybridge.ui.components.IconTile
import com.aikeybridge.ui.components.LucideIcon
import com.aikeybridge.ui.components.MonoText
import com.aikeybridge.ui.components.PrimaryCta
import com.aikeybridge.ui.components.ScreenTitle
import com.aikeybridge.ui.components.SegmentOption
import com.aikeybridge.ui.components.Segmented
import com.aikeybridge.ui.components.StatusDot
import com.aikeybridge.ui.components.SubHeader
import com.aikeybridge.ui.components.hairlineBottom
import com.aikeybridge.ui.theme.Accent
import com.aikeybridge.ui.theme.CommunityBg
import com.aikeybridge.ui.theme.CommunityLine
import com.aikeybridge.ui.theme.CommunityTitle
import com.aikeybridge.ui.theme.Danger
import com.aikeybridge.ui.theme.DangerBg
import com.aikeybridge.ui.theme.DangerBody
import com.aikeybridge.ui.theme.DangerLine
import com.aikeybridge.ui.theme.DangerMuted
import com.aikeybridge.ui.theme.DangerText
import com.aikeybridge.ui.theme.DangerTitle
import com.aikeybridge.ui.theme.Hairline
import com.aikeybridge.ui.theme.Muted
import com.aikeybridge.ui.theme.Surface
import com.aikeybridge.ui.theme.Surface2
import com.aikeybridge.ui.theme.TextBody
import com.aikeybridge.ui.theme.TextDim
import com.aikeybridge.ui.theme.TextFaint
import com.aikeybridge.ui.theme.TextIcon
import com.aikeybridge.ui.theme.TextLabel
import com.aikeybridge.ui.theme.TextMain
import com.aikeybridge.ui.theme.Track
import com.aikeybridge.ui.theme.Warn

@Composable
fun SetupScreen(
    config: ActiveConfig,
    permissions: PermissionSnapshot,
    setup: SetupUiState,
    onboarding: Boolean,
    onBack: () -> Unit,
    onRun: () -> Unit,
    stepLabel: String? = null,
    shizukuStartCommand: String? = null,
    onRequestShizuku: () -> Unit,
    onConnectShizuku: () -> Unit = onRequestShizuku,
    shellBackend: ShellBackend = ShellBackend.AUTO,
    onSetShellBackend: (ShellBackend) -> Unit = {},
    onStartWirelessPairing: () -> Unit = {},
    onFinish: () -> Unit,
    onMessage: (String) -> Unit,
    onOpenPermissions: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showAdb by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val total = setup.steps.size
    val ran = setup.provisioningReport != null || setup.steps.any { it.status != StepStatus.PENDING }
    val copyAdb = {
        copyToClipboard(context, "AI Key Bridge ADB 命令", setup.adbScript)
        onMessage("已复制 ${setup.steps.size} 条 ADB 命令。")
    }

    fun liveStepStatus(stepId: String): Boolean? = when (stepId) {
        "assistant" -> permissions.assistantDefault
        "voice_interaction" -> permissions.voiceInteraction
        "screen_context" -> permissions.screenContextEnabled
        "overlay_google" -> permissions.googleVivoDetail.floating ?: permissions.googleVivoGranted
        "overlay_gemini" -> permissions.geminiVivoDetail.floating ?: permissions.geminiVivoGranted
        "battery_whitelist" -> permissions.bothBatteryUnrestricted
        "gemini_bg" -> permissions.geminiBatteryUnrestricted &&
            (permissions.geminiVivoDetail.bgPopup ?: permissions.geminiVivoGranted)
        else -> null
    }

    fun manualStepAction(stepId: String): Pair<String, () -> Unit>? = when (stepId) {
        "assistant", "voice_interaction" ->
            "打开默认助手" to {
                Intents.openAssistantSettings(
                    context,
                    assistantAlreadySelected = permissions.assistantDefault && !permissions.screenContextEnabled,
                )
            }
        "screen_context" ->
            "打开默认助手" to {
                Intents.openAssistantSettings(context, assistantAlreadySelected = true)
            }
        "overlay_google" ->
            "打开 Google 悬浮窗" to {
                Intents.openAppPermissions(context, Intents.GOOGLE_PACKAGE, perId = 10004)
            }
        "overlay_gemini" ->
            "打开 Gemini 悬浮窗" to {
                Intents.openAppPermissions(context, Intents.GEMINI_PACKAGE, perId = 10004)
            }
        "gemini_bg" ->
            "打开 Gemini 后台弹出界面" to {
                Intents.openAppPermissions(context, Intents.GEMINI_PACKAGE, perId = 10007)
            }
        "battery_whitelist" ->
            "打开后台耗电设置" to {
                val targetPkg = when {
                    !permissions.googleBatteryUnrestricted -> Intents.GOOGLE_PACKAGE
                    !permissions.geminiBatteryUnrestricted -> Intents.GEMINI_PACKAGE
                    else -> Intents.GOOGLE_PACKAGE
                }
                Intents.openBackgroundBatterySettings(context, targetPkg)
            }
        "vivo_agent_bg", "copilot_locale" ->
            "打开语音唤醒" to { Intents.openVoiceWakeSettings(context) }
        else -> null
    }

    val effectivePassed = setup.steps.count { step ->
        step.status == StepStatus.OK || (step.status == StepStatus.PENDING && liveStepStatus(step.id) == true)
    }

    Column(modifier.fillMaxSize()) {
        SubHeader(onBack = onBack) {
            val (label, color) = when {
                permissions.shizukuPermissionGranted && permissions.engineDaemonRunning ->
                    "shizuku + engine · 就绪" to Accent
                permissions.shizukuPermissionGranted ->
                    "shizuku · 连接" to Accent
                permissions.engineDaemonRunning && !permissions.devOptionsEnabled && !permissions.adbEnabled ->
                    "engine · 后台运行（已关闭调试）" to Accent
                permissions.engineDaemonRunning -> "engine · 连接" to Accent
                permissions.shizukuGranted -> "shizuku · 连接" to Accent
                permissions.shizukuRunning -> "等待授权" to Warn
                permissions.adbWifiEnabled -> "无线调试 · 就绪" to Warn
                else -> "未连接 engine / shizuku" to TextFaint
            }
            Chip(label, dot = color)
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (stepLabel != null) MonoText(stepLabel, 10.sp, TextDim, letterSpacing = 1.2.sp)
            ScreenTitle("激活并修复", size = 26.sp)
            MonoText(
                "${config.profile.id} · ${config.target.id} · $total 条命令 · 可选",
                9.5.sp,
                TextFaint,
            )
            if (total > 0) {
                BodyText(
                    if (config.target.shellKeyevent != null) {
                        "通过 Shizuku 自动执行，或点击每一行的“打开设置”手动开启。"
                    } else {
                        "非必需——仅为 ${config.profile.assistantName} 修复问题。"
                    },
                    12.sp,
                    TextDim,
                    lineHeight = 17.sp,
                )
            }

            if (onOpenPermissions != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(if (permissions.ready) CommunityBg else DangerBg)
                        .border(
                            1.dp,
                            if (permissions.ready) CommunityLine else DangerLine,
                            RoundedCornerShape(15.dp),
                        )
                        .clickable(role = Role.Button, onClick = onOpenPermissions)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconTile(R.drawable.lc_shield_check)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        BodyText(
                            if (permissions.ready) {
                                "逐步授权指引（附图片）"
                            } else {
                                "缺少权限——打开逐步指引"
                            },
                            13.sp,
                            if (permissions.ready) CommunityTitle else TextMain,
                            weight = FontWeight.SemiBold,
                        )
                        MonoText(
                            "已开启 ${permissions.coreGrantedCount}/${permissions.coreTotalCount} 项 · 附截图和打开设置按钮",
                            9.5.sp,
                            if (permissions.ready) Accent else Warn,
                        )
                    }
                    LucideIcon(R.drawable.lc_chevron_right, if (permissions.ready) Accent else Warn, 16.dp)
                }
            }

            if (total == 0) {
                NoStepsCard(config)
            } else {
                Row(
                    Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Track),
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(effectivePassed / total.toFloat())
                                .clip(CircleShape)
                                .background(Accent),
                        )
                    }
                    MonoText("$effectivePassed / $total", 10.5.sp, TextLabel)
                }

                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Surface)
                        .border(1.dp, Hairline, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    setup.steps.forEachIndexed { index, step ->
                        val manual = manualStepAction(step.id)
                        CommandRow(
                            step = step,
                            liveGranted = liveStepStatus(step.id),
                            manualLabel = manual?.first,
                            onOpenManual = manual?.second,
                            onOpenGuide = onOpenPermissions,
                            expanded = expanded == step.id,
                            divider = index != setup.steps.lastIndex,
                            onClick = { expanded = if (expanded == step.id) null else step.id },
                        )
                    }
                }

                val failed = setup.failed
                if (failed.isNotEmpty()) {
                    FailCard(
                        count = failed.size,
                        body = failed.first().hint.ifBlank { failed.first().message },
                        onShowAdb = { showAdb = true },
                    )
                }
                ShizukuCard(
                    permissions = permissions,
                    shellBackend = shellBackend,
                    onSetShellBackend = onSetShellBackend,
                    startCommand = shizukuStartCommand,
                    onShowAdb = { showAdb = true },
                    onCopyStart = { command ->
                        copyToClipboard(context, "启动内置引擎", command)
                        onMessage("已复制启动内置引擎的命令。")
                    },
                    onPairWireless = onStartWirelessPairing,
                    onConnectShizuku = onConnectShizuku,
                    onReconnect = onRequestShizuku,
                )

                Row(
                    Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LucideIcon(R.drawable.lc_shield_check, TextFaint, 13.dp)
                    BodyText("每条命令都重新读取数值，不轻信 exit code", 11.sp, TextFaint)
                }
            }
            Gap(12.dp)
        }

        Column(
            Modifier
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val canAutoConnectWireless = permissions.adbWifiEnabled && permissions.wirelessAdbPaired
                val preferShizuku = shellBackend == ShellBackend.SHIZUKU ||
                    (shellBackend == ShellBackend.AUTO && permissions.shizukuBinderAlive && !permissions.shizukuPermissionGranted)
                val action: Triple<String, Int?, () -> Unit> = when {
                    total == 0 -> Triple(if (onboarding) "进入应用" else "Xong", R.drawable.lc_check, onFinish)
                    setup.running -> Triple("运行中…", null, {})
                    !permissions.shizukuGranted && preferShizuku ->
                        Triple(
                            if (permissions.shizukuBinderAlive) "授予 Shizuku 权限" else "打开 / 安装 Shizuku",
                            R.drawable.lc_terminal,
                            onConnectShizuku,
                        )
                    !permissions.shizukuGranted && (permissions.shizukuRunning || canAutoConnectWireless) ->
                        Triple("连接 Engine / Shizuku", R.drawable.lc_terminal, onRequestShizuku)
                    !permissions.shizukuGranted ->
                        Triple("配对无线调试（6 位码）", R.drawable.lc_terminal, onStartWirelessPairing)
                    setup.provisioningReport?.ok == true && onboarding -> Triple("进入应用", R.drawable.lc_check, onFinish)
                    ran -> Triple("从头重新运行", R.drawable.lc_rotate_ccw, onRun)
                    else -> Triple("运行 $total 条命令", R.drawable.lc_terminal, onRun)
                }
                PrimaryCta(
                    text = action.first,
                    onClick = action.third,
                    modifier = Modifier.weight(1f),
                    leadingIcon = action.second,
                    loading = setup.running,
                    height = 52.dp,
                    radius = 15.dp,
                )
                if (total > 0) {
                    Box(
                        Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .border(1.dp, Hairline, RoundedCornerShape(15.dp))
                            .clickable(role = Role.Button, onClick = copyAdb),
                        contentAlignment = Alignment.Center,
                    ) {
                        LucideIcon(R.drawable.lc_copy, TextIcon, 16.dp, contentDescription = "复制 ADB 命令")
                    }
                }
            }
            if (onboarding && total > 0 && setup.provisioningReport?.ok != true) {
                BodyText(
                    if (stepLabel == "步骤 3 / 4") "跳过此步骤" else "稍后再做，进入应用",
                    13.sp,
                    TextDim,
                    Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onFinish)
                        .padding(vertical = 12.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (showAdb) {
        AlertDialog(
            onDismissRequest = { showAdb = false },
            containerColor = Surface,
            title = { BodyText("ADB 命令", 18.sp, TextMain, weight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BodyText(
                        "开启 USB 调试，连接电脑后粘贴到 PowerShell 或终端。无需 root，无需 Shizuku。",
                        12.5.sp,
                        Muted,
                        lineHeight = 18.sp,
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Surface2)
                            .border(1.dp, Hairline, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            setup.adbScript,
                            color = TextBody,
                            fontFamily = com.aikeybridge.ui.theme.MonoFont,
                            fontSize = 10.sp,
                            lineHeight = 15.sp,
                            softWrap = false,
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    copyAdb()
                    showAdb = false
                }) { BodyText("Copy", 14.sp, Accent, weight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showAdb = false }) { BodyText("关闭", 14.sp, Muted) }
            },
        )
    }
}

@Composable
private fun CommandRow(
    step: SetupStepUi,
    liveGranted: Boolean?,
    manualLabel: String?,
    onOpenManual: (() -> Unit)?,
    onOpenGuide: (() -> Unit)?,
    expanded: Boolean,
    divider: Boolean,
    onClick: () -> Unit,
) {
    val (name, value) = remember(step.command) { Format.shortCommand(step.command) }
    val failed = step.status == StepStatus.FAILED
    val missingLive = step.status == StepStatus.PENDING && liveGranted == false
    val okLive = step.status == StepStatus.OK || (step.status == StepStatus.PENDING && liveGranted == true)
    Column(
        Modifier
            .fillMaxWidth()
            .hairlineBottom(divider)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp), contentAlignment = Alignment.Center) {
                when {
                    okLive -> LucideIcon(R.drawable.lc_check, Accent, 12.dp)
                    failed -> LucideIcon(R.drawable.lc_x, Danger, 12.dp)
                    step.status == StepStatus.RUNNING -> CircularProgressIndicator(Modifier.size(11.dp), color = Accent, strokeWidth = 1.5.dp)
                    missingLive -> StatusDot(Warn, 6.dp)
                    else -> StatusDot(TextFaint, 5.dp)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BodyText(
                    step.title,
                    12.5.sp,
                    when {
                        failed -> DangerText
                        missingLive -> Warn
                        else -> TextMain
                    },
                    weight = FontWeight.Medium,
                    maxLines = 1,
                )
                MonoText(
                    when {
                        failed -> "$name · ${step.message.ifBlank { "错误" }}"
                        missingLive -> "$name · 已关闭——需要开启"
                        okLive -> "$name · 已开启"
                        else -> "$name · $value"
                    },
                    9.sp,
                    when {
                        failed -> DangerMuted
                        missingLive -> Warn
                        okLive -> Accent
                        else -> TextFaint
                    },
                )
            }
            if (onOpenManual != null) {
                MonoText(
                    if (missingLive) "开启 ↗" else "设置 ↗",
                    9.sp,
                    if (missingLive) Warn else Accent,
                    Modifier
                        .clip(CircleShape)
                        .background((if (missingLive) Warn else Accent).copy(alpha = 0.12f))
                        .border(1.dp, (if (missingLive) Warn else Accent).copy(alpha = 0.35f), CircleShape)
                        .clickable(role = Role.Button, onClick = onOpenManual)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }
        }
        if (expanded) {
            Column(
                Modifier.padding(start = 22.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BodyText(step.detail, 11.5.sp, TextDim, lineHeight = 16.sp)
                MonoText(step.command, 9.sp, TextFaint, maxLines = 4)
                if (step.message.isNotBlank()) {
                    MonoText(step.message, 9.sp, if (failed) DangerText else Accent, maxLines = 4)
                }
                if ((failed || missingLive) && step.hint.isNotBlank()) {
                    BodyText(step.hint, 11.sp, Warn, lineHeight = 15.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (onOpenManual != null && manualLabel != null) {
                        LinkAction(manualLabel, onOpenManual)
                    }
                    if (onOpenGuide != null) {
                        LinkAction("查看指引图片", onOpenGuide)
                    }
                }
            }
        }
    }
}

@Composable
private fun FailCard(count: Int, body: String, onShowAdb: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DangerBg)
            .border(1.dp, DangerLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        BodyText("有 $count 条命令未能执行", 13.sp, DangerTitle, weight = FontWeight.SemiBold)
        BodyText(body, 11.5.sp, DangerBody, lineHeight = 16.sp)
        LinkAction("查看 ADB 命令", onShowAdb)
    }
}

@Composable
private fun ShizukuCard(
    permissions: PermissionSnapshot,
    shellBackend: ShellBackend,
    onSetShellBackend: (ShellBackend) -> Unit,
    startCommand: String?,
    onShowAdb: () -> Unit,
    onCopyStart: (String) -> Unit,
    onPairWireless: () -> Unit,
    onConnectShizuku: () -> Unit,
    onReconnect: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Surface)
            .border(1.dp, Hairline, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        BodyText(
            when {
                permissions.shizukuPermissionGranted && permissions.engineDaemonRunning ->
                    "命令执行工具：Shizuku 与内置引擎均已就绪 ✓"
                permissions.shizukuPermissionGranted ->
                    "命令执行工具：Shizuku 已连接 ✓"
                permissions.engineDaemonRunning ->
                    "命令执行工具：内置引擎已连接 ✓"
                permissions.shizukuBinderAlive -> "Shizuku 运行中 · 点击授权"
                permissions.adbWifiEnabled -> "无线调试已开启 · 选择内置引擎或 Shizuku"
                else -> "选择命令执行工具：内置引擎或 Shizuku（备用）"
            },
            13.sp,
            TextMain,
            weight = FontWeight.SemiBold,
        )
        Segmented(
            options = listOf(
                SegmentOption("自动（两者）"),
                SegmentOption("Shizuku"),
                SegmentOption("内置引擎"),
            ),
            selected = when (shellBackend) {
                ShellBackend.AUTO -> 0
                ShellBackend.SHIZUKU -> 1
                ShellBackend.BUILTIN -> 2
            },
            onSelect = { idx ->
                val next = when (idx) {
                    1 -> ShellBackend.SHIZUKU
                    2 -> ShellBackend.BUILTIN
                    else -> ShellBackend.AUTO
                }
                onSetShellBackend(next)
            },
        )
        BodyText(
            when {
                permissions.shizukuBinderAlive ->
                    "本机已运行 Shizuku 应用——点击下方“使用 Shizuku”授权并立即执行命令。"
                else ->
                    "你可以使用内置引擎（配对无线调试 6 位码），或在内置引擎出错时改用 Shizuku 应用作为稳定备用。"
            },
            11.5.sp,
            TextDim,
            lineHeight = 16.sp,
        )
        if (startCommand != null) {
            Text(
                startCommand,
                color = TextBody,
                fontFamily = com.aikeybridge.ui.theme.MonoFont,
                fontSize = 9.sp,
                lineHeight = 13.sp,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Surface2)
                    .clickable(role = Role.Button) { onCopyStart(startCommand) }
                    .padding(8.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LinkAction("配对 6 位码", onPairWireless)
            LinkAction(
                if (permissions.shizukuBinderAlive) "授予 Shizuku 权限" else "使用 Shizuku",
                onConnectShizuku,
            )
            LinkAction("ADB 命令", onShowAdb)
        }
    }
}

@Composable
private fun NoStepsCard(config: ActiveConfig) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Surface)
            .border(1.dp, Hairline, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BodyText("无需 shell 命令", 13.sp, TextMain, weight = FontWeight.SemiBold)
        BodyText(
            "${config.target.displayName} 通过应用包直接打开，而且 ${config.profile.displayName}  " +
                "无需额外修复。只需无障碍和自启动。",
            11.5.sp,
            TextDim,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun LinkAction(text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(top = 4.dp, bottom = 2.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BodyText(text, 12.sp, Accent, weight = FontWeight.Medium)
        LucideIcon(R.drawable.lc_arrow_up_right, Accent, 12.dp)
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
