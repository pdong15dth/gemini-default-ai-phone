package com.aikeybridge.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aikeybridge.R
import com.aikeybridge.data.ActionMode
import com.aikeybridge.data.ActiveConfig
import com.aikeybridge.data.AppSettings
import com.aikeybridge.data.PermissionSnapshot
import com.aikeybridge.data.ShellBackend
import com.aikeybridge.data.UsageMode
import com.aikeybridge.diagnostics.AttemptSummary
import com.aikeybridge.service.RedirectState
import com.aikeybridge.shell.WatchScript
import com.aikeybridge.ui.Format
import com.aikeybridge.ui.Intents
import com.aikeybridge.ui.ScriptStatus
import com.aikeybridge.ui.SetupUiState
import com.aikeybridge.ui.StepStatus
import com.aikeybridge.ui.components.BodyText
import com.aikeybridge.ui.components.Chip
import com.aikeybridge.ui.components.Gap
import com.aikeybridge.ui.components.IconTile
import com.aikeybridge.ui.components.LucideIcon
import com.aikeybridge.ui.components.MonoText
import com.aikeybridge.ui.components.NavRow
import com.aikeybridge.ui.components.OutlineCta
import com.aikeybridge.ui.components.Panel
import com.aikeybridge.ui.components.PrimaryCta
import com.aikeybridge.ui.components.SectionLabel
import com.aikeybridge.ui.components.SegmentOption
import com.aikeybridge.ui.components.Segmented
import com.aikeybridge.ui.components.StatusDot
import com.aikeybridge.ui.components.TabHeader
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
import com.aikeybridge.ui.theme.Muted
import com.aikeybridge.ui.theme.Surface
import com.aikeybridge.ui.theme.Surface2
import com.aikeybridge.ui.theme.TextBody
import com.aikeybridge.ui.theme.TextDim
import com.aikeybridge.ui.theme.TextFaint
import com.aikeybridge.ui.theme.TextGhost
import com.aikeybridge.ui.theme.TextLabel
import com.aikeybridge.ui.theme.TextMain
import com.aikeybridge.ui.theme.Warn

@Composable
fun OverviewScreen(
    config: ActiveConfig,
    permissions: PermissionSnapshot,
    settings: AppSettings,
    setup: SetupUiState,
    summary: AttemptSummary,
    redirectState: RedirectState,
    romChanged: Boolean,
    now: Long,
    onOpenLogs: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenModes: () -> Unit,
    onOpenTriggers: () -> Unit,
    onOpenProfiles: () -> Unit = {},
    onOpenScript: () -> Unit,
    scriptStatus: ScriptStatus,
    scriptStartedThisBoot: Boolean,
    onCheckScript: () -> Unit,
    onStartScript: () -> Unit,
    onStartAndLock: () -> Unit = onStartScript,
    onStopScript: () -> Unit,
    onLockDevMode: () -> Unit = {},
    onRequestShizuku: () -> Unit = {},
    onConnectShizuku: () -> Unit = onRequestShizuku,
    onConnectBuiltInEngine: () -> Unit = onRequestShizuku,
    onStartWirelessPairing: () -> Unit = {},
    onSetShellBackend: (ShellBackend) -> Unit = {},
    onSetVoiceAction: (ActionMode) -> Unit = {},
    onSetButtonAction: (ActionMode) -> Unit = {},
    onSetShortcutAction: (ActionMode) -> Unit = {},
    onToggleRedirect: (Boolean) -> Unit,
    onToggleAutoMic: (Boolean) -> Unit,
    onToggleLockScreen: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val oneTime = settings.usageMode == UsageMode.ONE_TIME
    val scriptOn = scriptStatus.running == true || (scriptStatus.running == null && scriptStartedThisBoot)
    val bankSafe = !permissions.devOptionsEnabled && !permissions.adbEnabled
    val wakePhrase = config.profile.wakePhrase?.let { "“$it”" } ?: config.profile.assistantName

    if (config.shellWatch != null) {
        LaunchedEffect(permissions.shizukuGranted) { onCheckScript() }
    }

    val guideItems = rememberPermissionGuideItems(
        config = config,
        permissions = permissions,
        settings = settings,
        onRequestShizuku = onRequestShizuku,
        onConnectShizuku = onConnectShizuku,
        onStartWirelessPairing = onStartWirelessPairing,
        onLockDevMode = onLockDevMode,
    )
    val requiredGuideItems = guideItems.filter { it.required }
    val missingRequired = requiredGuideItems.filter { !it.granted }

    var activeGuideIndex by rememberSaveable { mutableIntStateOf(-1) }

    // Trạng thái đóng/mở từng bước: tự động mở bước đang cần người dùng thực hiện
    var step1Expanded by rememberSaveable(permissions.ready) { mutableStateOf(!permissions.ready) }
    var step2Expanded by rememberSaveable(permissions.ready, scriptOn) {
        mutableStateOf(permissions.ready && !scriptOn)
    }
    var step2TechExpanded by rememberSaveable { mutableStateOf(false) }
    var step3Expanded by rememberSaveable(scriptOn, bankSafe) {
        mutableStateOf(scriptOn && !bankSafe)
    }

    Column(modifier.fillMaxSize()) {
        TabHeader("AI Key Bridge", "首页") {
            Chip(
                text = config.profile.displayName,
                dot = if (config.profile.verified) Accent else Warn,
                modifier = Modifier.clickable(role = Role.Button, onClick = onOpenProfiles),
            )
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. THẺ TRẠNG THÁI TỔNG THỂ (HERO STATUS CARD)
            HeroStatusCard(
                config = config,
                permissions = permissions,
                scriptOn = scriptOn,
                scriptBusy = scriptStatus.busy,
                bankSafe = bankSafe,
                oneTime = oneTime,
                romChanged = romChanged,
                summary = summary,
                now = now,
                onOpenSetup = if (romChanged) onOpenSetup else null,
            )

            // 2. LỘ TRÌNH 3 BƯỚC TRỰC QUAN
            SectionLabel(
                "设置（3 步）",
                Modifier.padding(top = 2.dp),
                action = if (permissions.ready && scriptOn && bankSafe) "完成 3/3 ✓" else null,
            )

            // --- BƯỚC 1: CẤP QUYỀN CƠ BẢN ---
            StepCard(
                stepNumber = 1,
                title = "授予基础权限",
                subtitle = if (missingRequired.isEmpty()) {
                    "已全部开启 ${requiredGuideItems.size}/${requiredGuideItems.size} 项必需权限"
                } else {
                    "缺少 ${missingRequired.size} 项必需权限 · 点击开启"
                },
                completed = missingRequired.isEmpty(),
                expanded = step1Expanded,
                onToggleExpand = { step1Expanded = !step1Expanded },
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Surface2)
                        .border(1.dp, Hairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                ) {
                    requiredGuideItems.forEachIndexed { idx, item ->
                        val globalIndex = guideItems.indexOf(item)
                        CleanPermRow(
                            item = item,
                            divider = idx != requiredGuideItems.lastIndex,
                            onOpenSettings = item.onOpenSettings,
                            onOpenGuide = { activeGuideIndex = globalIndex },
                        )
                    }
                }
                Gap(8.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClick = onOpenPermissions)
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BodyText(
                        "更多指导：锁屏、语音与 AI 按键",
                        12.sp,
                        Accent,
                        weight = FontWeight.Medium,
                    )
                    LucideIcon(R.drawable.lc_chevron_right, Accent, 14.dp)
                }
            }

            // --- BƯỚC 2: KẾT NỐI & BẬT SCRIPT NỀN ---
            val canAutoConnectWireless = permissions.adbWifiEnabled && permissions.wirelessAdbPaired
            val preferShizuku = settings.shellBackend == ShellBackend.SHIZUKU ||
                (settings.shellBackend == ShellBackend.AUTO && permissions.shizukuBinderAlive && !permissions.shizukuPermissionGranted)

            StepCard(
                stepNumber = 2,
                title = "开启后台脚本",
                subtitle = when {
                    scriptStatus.busy -> "正在激活并开启脚本…"
                    scriptOn -> "正在内存中后台运行"
                    permissions.shizukuGranted -> "已连接命令执行工具 · 可随时开启"
                    else -> "需连接无线调试（6 位）或 Shizuku"
                },
                completed = scriptOn,
                expanded = step2Expanded,
                onToggleExpand = { step2Expanded = !step2Expanded },
            ) {
                if (config.shellWatch == null) {
                    BodyText(
                        "${config.profile.displayName} 暂无默认窗口样本。请点击探测助手窗口以自动捕获窗口。",
                        12.5.sp,
                        Muted,
                        lineHeight = 18.sp,
                    )
                    Gap(10.dp)
                    OutlineCta(
                        text = "探测原厂助手窗口",
                        icon = R.drawable.lc_scan_search,
                        iconTint = Accent,
                        onClick = onOpenTriggers,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else if (permissions.shizukuGranted) {
                    val primaryText = when {
                        scriptStatus.busy -> "正在激活并开启脚本…"
                        !bankSafe && scriptOn -> "更新脚本并关闭调试"
                        !bankSafe -> "开启脚本并自动关闭调试"
                        scriptOn -> "重新更新后台脚本"
                        else -> "激活并开启后台脚本"
                    }
                    PrimaryCta(
                        text = primaryText,
                        onClick = if (!bankSafe) onStartAndLock else onStartScript,
                        leadingIcon = R.drawable.lc_terminal,
                        loading = scriptStatus.busy,
                        modifier = Modifier.fillMaxWidth(),
                        height = 48.dp,
                        radius = 14.dp,
                    )
                    if (scriptOn) {
                        Gap(8.dp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlineCta(
                                text = "重新检查",
                                onClick = onCheckScript,
                                modifier = Modifier.weight(1f),
                                height = 40.dp,
                                radius = 12.dp,
                            )
                            OutlineCta(
                                text = "关闭脚本",
                                onClick = onStopScript,
                                modifier = Modifier.weight(1f),
                                height = 40.dp,
                                radius = 12.dp,
                            )
                        }
                    }
                } else {
                    BodyText(
                        "配对 6 位无线调试（只需 1 次）或开启 Shizuku 以激活脚本。",
                        12.5.sp,
                        Muted,
                        lineHeight = 18.sp,
                    )
                    Gap(10.dp)
                    val connectText = when {
                        preferShizuku && permissions.shizukuBinderAlive -> "立即授予 Shizuku 权限"
                        preferShizuku && permissions.shizukuAppInstalled -> "打开 Shizuku 应用"
                        preferShizuku -> "设置 / 打开 Shizuku"
                        permissions.shizukuRunning -> "连接命令执行工具"
                        canAutoConnectWireless -> "连接 Engine（无线调试）"
                        else -> "配对无线调试（6 位）"
                    }
                    val connectAction: () -> Unit = when {
                        preferShizuku -> onConnectShizuku
                        permissions.shizukuRunning || canAutoConnectWireless -> onRequestShizuku
                        else -> onStartWirelessPairing
                    }
                    PrimaryCta(
                        text = connectText,
                        onClick = connectAction,
                        leadingIcon = R.drawable.lc_terminal,
                        modifier = Modifier.fillMaxWidth(),
                        height = 48.dp,
                        radius = 14.dp,
                    )
                    Gap(8.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlineCta(
                            text = if (preferShizuku) {
                                if (canAutoConnectWireless) "使用内置引擎" else "6 位配对"
                            } else {
                                if (permissions.shizukuBinderAlive) "授予 Shizuku 权限" else "使用 Shizuku"
                            },
                            onClick = if (preferShizuku) {
                                if (canAutoConnectWireless) onConnectBuiltInEngine else onStartWirelessPairing
                            } else {
                                onConnectShizuku
                            },
                            modifier = Modifier.weight(1f),
                            height = 40.dp,
                            radius = 12.dp,
                        )
                        val shizukuGuideIdx = guideItems.indexOfFirst { it.id == "shizuku" }
                        if (shizukuGuideIdx >= 0) {
                            OutlineCta(
                                text = "指导图片",
                                onClick = { activeGuideIndex = shizukuGuideIdx },
                                modifier = Modifier.weight(1f),
                                height = 40.dp,
                                radius = 12.dp,
                            )
                        }
                    }
                }

                // Ngăn thu gọn Chi tiết kỹ thuật (PID, cgroup, Shell Backend, 9 lệnh hệ thống)
                Gap(10.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Surface2)
                        .clickable(role = Role.Button) { step2TechExpanded = !step2TechExpanded }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MonoText(
                        "技术详情与 ${setup.steps.size} 条系统命令",
                        9.5.sp,
                        TextLabel,
                    )
                    LucideIcon(
                        if (step2TechExpanded) R.drawable.lc_chevron_down else R.drawable.lc_chevron_right,
                        TextDim,
                        14.dp,
                    )
                }

                AnimatedVisibility(visible = step2TechExpanded) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MonoText(
                            when {
                                scriptStatus.running == true && scriptStatus.detachedFromAdbd == true ->
                                    "进程：pid ${scriptStatus.pid} · 已脱离 adbd · ${WatchScript.PATH}"
                                scriptStatus.running == true ->
                                    "进程：pid ${scriptStatus.pid} · 运行中 · ${WatchScript.PATH}"
                                scriptStartedThisBoot ->
                                    "进程：本次开机以来已启动"
                                else ->
                                    "进程：未运行（${WatchScript.PATH}）"
                            },
                            9.sp,
                            if (scriptOn) Accent else TextFaint,
                            maxLines = 2,
                        )
                        Segmented(
                            options = listOf(
                                SegmentOption("自动（两者）"),
                                SegmentOption("Shizuku"),
                                SegmentOption("内置引擎"),
                            ),
                            selected = when (settings.shellBackend) {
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
                        val passedCount = setup.steps.count { it.status == StepStatus.OK }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Surface2)
                                .border(1.dp, Hairline, RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button, onClick = onOpenSetup)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                BodyText("${setup.steps.size} 条激活命令与电脑 ADB 列表", 12.5.sp, TextMain)
                                MonoText(
                                    if (passedCount > 0) "已验证 $passedCount/${setup.steps.size} 条命令" else "查看每条命令或复制 ADB 码",
                                    9.sp,
                                    TextFaint,
                                )
                            }
                            LucideIcon(R.drawable.lc_chevron_right, TextDim, 14.dp)
                        }
                    }
                }
            }

            // --- BƯỚC 3: TẮT GỠ LỖI ---
            StepCard(
                stepNumber = 3,
                title = "关闭调试",
                subtitle = if (bankSafe) {
                    "已关闭 · 可使用银行和 VNeID"
                } else {
                    "需关闭后才能使用银行和 VNeID"
                },
                completed = bankSafe,
                expanded = step3Expanded,
                onToggleExpand = { step3Expanded = !step3Expanded },
            ) {
                if (!bankSafe) {
                    if (permissions.shizukuGranted) {
                        PrimaryCta(
                            text = "立即关闭调试",
                            onClick = onLockDevMode,
                            leadingIcon = R.drawable.lc_shield_check,
                            modifier = Modifier.fillMaxWidth(),
                            height = 46.dp,
                            radius = 13.dp,
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryCta(
                                text = "打开开发者选项",
                                onClick = { Intents.openDeveloperSettings(context) },
                                trailingIcon = R.drawable.lc_arrow_up_right,
                                modifier = Modifier.weight(1f),
                                height = 44.dp,
                                radius = 13.dp,
                            )
                            val devGuideIdx = guideItems.indexOfFirst { it.id == "dev_options" }
                            if (devGuideIdx >= 0) {
                                OutlineCta(
                                    text = "图片",
                                    onClick = { activeGuideIndex = devGuideIdx },
                                    height = 44.dp,
                                    radius = 13.dp,
                                )
                            }
                        }
                    }
                } else {
                    OutlineCta(
                        text = "打开开发者选项",
                        onClick = { Intents.openDeveloperSettings(context) },
                        modifier = Modifier.fillMaxWidth(),
                        height = 40.dp,
                        radius = 12.dp,
                    )
                }
            }
        }
    }

    if (activeGuideIndex in guideItems.indices) {
        val currentItem = guideItems[activeGuideIndex]
        PermissionGuideDialog(
            item = currentItem,
            stepIndex = activeGuideIndex,
            totalSteps = guideItems.size,
            onDismiss = { activeGuideIndex = -1 },
            onPrev = if (activeGuideIndex > 0) {
                { activeGuideIndex-- }
            } else {
                null
            },
            onNext = if (activeGuideIndex < guideItems.lastIndex) {
                { activeGuideIndex++ }
            } else {
                null
            },
        )
    }
}

@Composable
private fun HeroStatusCard(
    config: ActiveConfig,
    permissions: PermissionSnapshot,
    scriptOn: Boolean,
    scriptBusy: Boolean,
    bankSafe: Boolean,
    oneTime: Boolean,
    romChanged: Boolean,
    summary: AttemptSummary,
    now: Long,
    onOpenSetup: (() -> Unit)?,
) {
    val allGood = permissions.ready && (scriptOn || oneTime) && bankSafe && !romChanged
    val stateColor = if (allGood) Accent else Warn
    val statusText = when {
        scriptBusy -> "正在激活…"
        allGood -> "运行中 ✓"
        scriptOn -> "后台运行中"
        else -> "未激活"
    }

    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (allGood) CommunityBg else Surface)
            .border(
                1.dp,
                if (allGood) CommunityLine else stateColor.copy(alpha = 0.45f),
                shape,
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(stateColor, 8.dp)
            MonoText(
                statusText,
                9.5.sp,
                stateColor,
                letterSpacing = 0.6.sp,
                weight = FontWeight.Medium,
            )
        }

        BodyText(
            "${config.profile.assistantName} → ${config.target.displayName}",
            20.sp,
            if (allGood) CommunityTitle else TextMain,
            weight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            lineHeight = 25.sp,
        )

        if (romChanged && onOpenSetup != null) {
            PrimaryCta(
                text = "重新运行激活",
                onClick = onOpenSetup,
                trailingIcon = R.drawable.lc_arrow_right,
                modifier = Modifier.fillMaxWidth(),
                height = 42.dp,
                radius = 12.dp,
            )
        }

        // Thanh thống kê gọn
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Surface2)
                .border(1.dp, Hairline, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniStat("今天", "${summary.today} 次")
            StatDivider()
            MiniStat("成功", summary.rate?.let { "$it%" } ?: "—")
            StatDivider()
            MiniStat(
                "最近",
                summary.last?.let { Format.relative(it.at, now) } ?: "暂无",
            )
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        MonoText(value, 10.5.sp, TextMain, weight = FontWeight.Medium)
        MonoText(label, 8.5.sp, TextFaint)
    }
}

@Composable
private fun StatDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(22.dp)
            .background(Hairline),
    )
}

@Composable
private fun StepCard(
    stepNumber: Int,
    title: String,
    subtitle: String,
    completed: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val statusColor = if (completed) Accent else Warn
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Surface)
            .border(
                1.dp,
                if (!completed && expanded) Warn.copy(alpha = 0.45f) else Hairline,
                shape,
            ),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggleExpand)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.15f))
                    .border(1.dp, statusColor.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (completed) {
                    LucideIcon(R.drawable.lc_check, Accent, 14.dp)
                } else {
                    MonoText(stepNumber.toString(), 11.sp, Warn, weight = FontWeight.Medium)
                }
            }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BodyText(title, 14.5.sp, TextMain, weight = FontWeight.SemiBold, maxLines = 1)
                BodyText(
                    subtitle,
                    12.sp,
                    if (completed) TextDim else Warn,
                    maxLines = 1,
                    lineHeight = 16.sp,
                )
            }

            LucideIcon(
                if (expanded) R.drawable.lc_chevron_down else R.drawable.lc_chevron_right,
                TextGhost,
                15.dp,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .height(1.dp)
                        .background(Hairline),
                )
                content()
            }
        }
    }
}
