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
        TabHeader("AI Key Bridge", "Home") {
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
                "Setup (3 steps)",
                Modifier.padding(top = 2.dp),
                action = if (permissions.ready && scriptOn && bankSafe) "Completed 3/3 ✓" else null,
            )

            // --- BƯỚC 1: CẤP QUYỀN CƠ BẢN ---
            StepCard(
                stepNumber = 1,
                title = "Grant basic permissions",
                subtitle = if (missingRequired.isEmpty()) {
                    "All ${requiredGuideItems.size}/${requiredGuideItems.size} required permissions enabled"
                } else {
                    "${missingRequired.size} required permissions missing · Tap to enable"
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
                        "More help: Lock screen, voice & AI button",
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
                title = "Start background script",
                subtitle = when {
                    scriptStatus.busy -> "Setting up and starting script…"
                    scriptOn -> "Running in memory"
                    permissions.shizukuGranted -> "Command runner connected · Ready to start"
                    else -> "Connect wireless debugging (6 digits) or Shizuku"
                },
                completed = scriptOn,
                expanded = step2Expanded,
                onToggleExpand = { step2Expanded = !step2Expanded },
            ) {
                if (config.shellWatch == null) {
                    BodyText(
                        "No default window pattern for ${config.profile.displayName}. Tap Detect assistant window to capture one.",
                        12.5.sp,
                        Muted,
                        lineHeight = 18.sp,
                    )
                    Gap(10.dp)
                    OutlineCta(
                        text = "Detect original assistant window",
                        icon = R.drawable.lc_scan_search,
                        iconTint = Accent,
                        onClick = onOpenTriggers,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else if (permissions.shizukuGranted) {
                    val primaryText = when {
                        scriptStatus.busy -> "Setting up and starting script…"
                        !bankSafe && scriptOn -> "Update script & disable debugging"
                        !bankSafe -> "Start script & auto-disable debugging"
                        scriptOn -> "Update background script"
                        else -> "Set up & start background script"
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
                                text = "Check again",
                                onClick = onCheckScript,
                                modifier = Modifier.weight(1f),
                                height = 40.dp,
                                radius = 12.dp,
                            )
                            OutlineCta(
                                text = "Stop script",
                                onClick = onStopScript,
                                modifier = Modifier.weight(1f),
                                height = 40.dp,
                                radius = 12.dp,
                            )
                        }
                    }
                } else {
                    BodyText(
                        "Pair wireless debugging once with a 6-digit code or start Shizuku to enable the script.",
                        12.5.sp,
                        Muted,
                        lineHeight = 18.sp,
                    )
                    Gap(10.dp)
                    val connectText = when {
                        preferShizuku && permissions.shizukuBinderAlive -> "Authorize Shizuku now"
                        preferShizuku && permissions.shizukuAppInstalled -> "Open Shizuku"
                        preferShizuku -> "Install / open Shizuku"
                        permissions.shizukuRunning -> "Connect command runner"
                        canAutoConnectWireless -> "Connect engine (wireless debugging)"
                        else -> "Pair wireless debugging (6 digits)"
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
                                if (canAutoConnectWireless) "Use internal engine" else "Pair with 6 digits"
                            } else {
                                if (permissions.shizukuBinderAlive) "Authorize Shizuku" else "Use Shizuku"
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
                                text = "Illustrated guide",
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
                        "Technical details & ${setup.steps.size} system commands",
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
                                    "Process: pid ${scriptStatus.pid} · detached from adbd · ${WatchScript.PATH}"
                                scriptStatus.running == true ->
                                    "Process: pid ${scriptStatus.pid} · running · ${WatchScript.PATH}"
                                scriptStartedThisBoot ->
                                    "Process: started since last boot"
                                else ->
                                    "Process: stopped (${WatchScript.PATH})"
                            },
                            9.sp,
                            if (scriptOn) Accent else TextFaint,
                            maxLines = 2,
                        )
                        Segmented(
                            options = listOf(
                                SegmentOption("Automatic (both)"),
                                SegmentOption("Shizuku"),
                                SegmentOption("Internal engine"),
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
                                BodyText("${setup.steps.size} activation commands & PC ADB", 12.5.sp, TextMain)
                                MonoText(
                                    if (passedCount > 0) "Verified $passedCount/${setup.steps.size} commands" else "View commands or copy ADB code",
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
                title = "Disable debugging",
                subtitle = if (bankSafe) {
                    "Off · Banking apps & VNeID"
                } else {
                    "Disable for banking apps & VNeID"
                },
                completed = bankSafe,
                expanded = step3Expanded,
                onToggleExpand = { step3Expanded = !step3Expanded },
            ) {
                if (!bankSafe) {
                    if (permissions.shizukuGranted) {
                        PrimaryCta(
                            text = "Disable debugging now",
                            onClick = onLockDevMode,
                            leadingIcon = R.drawable.lc_shield_check,
                            modifier = Modifier.fillMaxWidth(),
                            height = 46.dp,
                            radius = 13.dp,
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryCta(
                                text = "Open Developer options",
                                onClick = { Intents.openDeveloperSettings(context) },
                                trailingIcon = R.drawable.lc_arrow_up_right,
                                modifier = Modifier.weight(1f),
                                height = 44.dp,
                                radius = 13.dp,
                            )
                            val devGuideIdx = guideItems.indexOfFirst { it.id == "dev_options" }
                            if (devGuideIdx >= 0) {
                                OutlineCta(
                                    text = "Image",
                                    onClick = { activeGuideIndex = devGuideIdx },
                                    height = 44.dp,
                                    radius = 13.dp,
                                )
                            }
                        }
                    }
                } else {
                    OutlineCta(
                        text = "Open Developer options",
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
        scriptBusy -> "ACTIVATING…"
        allGood -> "ACTIVE ✓"
        scriptOn -> "RUNNING IN BACKGROUND"
        else -> "INACTIVE"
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
                text = "Run setup again",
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
            MiniStat("Today", "${summary.today} runs")
            StatDivider()
            MiniStat("Success", summary.rate?.let { "$it%" } ?: "—")
            StatDivider()
            MiniStat(
                "Latest",
                summary.last?.let { Format.relative(it.at, now) } ?: "none yet",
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
