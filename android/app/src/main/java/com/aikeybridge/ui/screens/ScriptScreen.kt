package com.aikeybridge.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aikeybridge.R
import com.aikeybridge.data.ActiveConfig
import com.aikeybridge.data.PermissionSnapshot
import com.aikeybridge.data.ShellBackend
import com.aikeybridge.shell.WatchScript
import com.aikeybridge.ui.Intents
import com.aikeybridge.ui.ScriptStatus
import com.aikeybridge.ui.components.BodyText
import com.aikeybridge.ui.components.Gap
import com.aikeybridge.ui.components.MonoText
import com.aikeybridge.ui.components.NavRow
import com.aikeybridge.ui.components.OutlineCta
import com.aikeybridge.ui.components.Panel
import com.aikeybridge.ui.components.PrimaryCta
import com.aikeybridge.ui.components.ScreenTitle
import com.aikeybridge.ui.components.SectionLabel
import com.aikeybridge.ui.components.SegmentOption
import com.aikeybridge.ui.components.Segmented
import com.aikeybridge.ui.components.StatusDot
import com.aikeybridge.ui.components.SubHeader
import com.aikeybridge.ui.theme.Accent
import com.aikeybridge.ui.theme.Danger
import com.aikeybridge.ui.theme.Hairline
import com.aikeybridge.ui.theme.MonoFont
import com.aikeybridge.ui.theme.Muted
import com.aikeybridge.ui.theme.Surface2
import com.aikeybridge.ui.theme.TextBody
import com.aikeybridge.ui.theme.TextDim
import com.aikeybridge.ui.theme.TextFaint
import com.aikeybridge.ui.theme.TextLabel
import com.aikeybridge.ui.theme.Warn

/** Script nền như README: chạy bằng quyền shell qua Shizuku, không cần Trợ năng. */
@Composable
fun ScriptScreen(
    config: ActiveConfig,
    permissions: PermissionSnapshot,
    status: ScriptStatus,
    startedThisBoot: Boolean,
    scriptContent: String?,
    onboarding: Boolean,
    onBack: () -> Unit,
    onCheck: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onFinish: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenPermissions: () -> Unit = {},
    onOpenTriggers: () -> Unit = {},
    onRequestShizuku: () -> Unit = {},
    onConnectShizuku: () -> Unit = onRequestShizuku,
    onConnectBuiltInEngine: () -> Unit = onRequestShizuku,
    shellBackend: ShellBackend = ShellBackend.AUTO,
    onSetShellBackend: (ShellBackend) -> Unit = {},
    onStartAndLock: () -> Unit = onStart,
    onLockDevMode: () -> Unit = {},
    onStartWirelessPairing: () -> Unit = {},
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    LaunchedEffect(permissions.shizukuGranted) { onCheck() }
    val wake = config.profile.wakePhrase?.let { "“$it”" } ?: config.profile.assistantName
    val running = status.running ?: startedThisBoot

    Column(modifier.fillMaxSize()) {
        SubHeader(onBack = onBack) {
            if (onboarding) MonoText("STEP 4 / 4", 10.sp, TextDim, letterSpacing = 1.2.sp)
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 16.dp),
        ) {
            ScreenTitle("Background script", size = 26.sp)
            Gap(10.dp)
            BodyText(
                "This background script version omits the Accessibility service for banking app compatibility. " +
                    "Tap once to run setup commands and start the script in memory. You can then disable Developer options and USB debugging while the script runs.",
                13.5.sp,
                Muted,
                lineHeight = 20.sp,
            )

            if (scriptContent == null) {
                Gap(16.dp)
                BodyText(
                    "No default window pattern for ${config.profile.displayName}. Tap “Detect assistant window” below to capture one via Shizuku.",
                    12.sp,
                    Warn,
                    lineHeight = 17.sp,
                )
                Gap(12.dp)
                OutlineCta(
                    text = "Detect assistant window",
                    onClick = onOpenTriggers,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                SectionLabel("Status", Modifier.padding(top = 12.dp))
                Panel {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusDot(
                            when {
                                status.running == true -> Accent
                                status.running == false -> Danger
                                running -> Warn
                                else -> TextDim
                            },
                            7.dp,
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            BodyText(
                                when {
                                    status.busy -> "Setting up and starting script…"
                                    status.running == true -> "Running in memory"
                                    status.running == false -> "Stopped"
                                    startedThisBoot -> "Running (Shizuku / debugging off)"
                                    else -> "Inactive since last boot"
                                },
                                14.sp,
                                com.aikeybridge.ui.theme.TextMain,
                            )
                            MonoText(
                                when {
                                    status.running == true && status.detachedFromAdbd == true ->
                                        "pid ${status.pid} · detached from adbd · runs with debugging off"
                                    status.running == true && status.detachedFromAdbd == false ->
                                        "pid ${status.pid} · running in background even with debugging off"
                                    status.running == true -> "pid ${status.pid} · ${WatchScript.PATH}"
                                    startedThisBoot -> "enabled since boot · say $wake to test"
                                    status.running == null -> "start Shizuku to set up and launch"
                                    else -> "saying $wake still opens ${config.profile.assistantName}"
                                },
                                9.sp,
                                if (status.running == true || startedThisBoot) Accent else TextFaint,
                            )
                        }
                        if (permissions.shizukuGranted) {
                            MonoText(
                                "check",
                                9.5.sp,
                                TextLabel,
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(role = Role.Button, onClick = onCheck)
                                    .padding(6.dp),
                            )
                        }
                    }
                }

                if (status.running == true || startedThisBoot) {
                    val bankSafe = !permissions.devOptionsEnabled && !permissions.adbEnabled
                    SectionLabel("Final step · banking apps & VNeID", Modifier.padding(top = 12.dp))
                    Panel {
                        NavRow(
                            title = if (bankSafe) {
                                "Developer options & debugging disabled ✓"
                            } else {
                                "Disable Developer options & debugging"
                            },
                            subtitle = when {
                                bankSafe ->
                                    "ready for banking apps & VNeID · script still running"
                                permissions.shizukuGranted ->
                                    "tap to disable via engine · script and engine keep running"
                                else ->
                                    "required for banking apps · script runs until reboot"
                            },
                            subColor = if (bankSafe) Accent else Warn,
                            trailing = when {
                                bankSafe -> "disabled"
                                permissions.shizukuGranted -> "disable now"
                                else -> "open"
                            },
                            trailingColor = if (bankSafe) Accent else Warn,
                            onClick = if (bankSafe) {
                                null
                            } else if (permissions.shizukuGranted) {
                                onLockDevMode
                            } else {
                                { Intents.openDeveloperSettings(context) }
                            },
                            divider = false,
                        )
                    }
                }

                SectionLabel("Command runner (engine & Shizuku backup)", Modifier.padding(top = 12.dp))
                Segmented(
                    options = listOf(
                        SegmentOption("Automatic (both)"),
                        SegmentOption("Shizuku"),
                        SegmentOption("Internal engine"),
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
                Gap(8.dp)
                Panel {
                    val canAutoConnectWireless = permissions.adbWifiEnabled && permissions.wirelessAdbPaired
                    NavRow(
                        title = "Internal engine (6-digit wireless debugging)",
                        subtitle = when {
                            permissions.engineDaemonRunning && !permissions.devOptionsEnabled && !permissions.adbEnabled ->
                                "running in background · debugging off ✓"
                            permissions.engineDaemonRunning ->
                                "connected in memory (UID 2000) ✓"
                            canAutoConnectWireless ->
                                "paired previously · tap to reconnect"
                            else ->
                                "tap to pair wireless debugging with 6 digits (no external app)"
                        },
                        subColor = if (permissions.engineDaemonRunning) Accent else Warn,
                        trailing = when {
                            permissions.engineDaemonRunning -> "ready"
                            canAutoConnectWireless -> "connect"
                            else -> "pair with 6 digits"
                        },
                        trailingColor = if (permissions.engineDaemonRunning) Accent else Warn,
                        onClick = when {
                            permissions.engineDaemonRunning -> onConnectBuiltInEngine
                            canAutoConnectWireless -> onConnectBuiltInEngine
                            else -> onStartWirelessPairing
                        },
                    )
                    NavRow(
                        title = "Shizuku (external backup)",
                        subtitle = when {
                            permissions.shizukuPermissionGranted ->
                                "authorized & Binder connected ✓ (automatic backup)"
                            permissions.shizukuBinderAlive ->
                                "Shizuku running · tap to authorize"
                            permissions.shizukuAppInstalled ->
                                "Shizuku installed · tap to open and press Start"
                            else ->
                                "backup for internal engine · tap to install or open Shizuku"
                        },
                        subColor = when {
                            permissions.shizukuPermissionGranted -> Accent
                            permissions.shizukuBinderAlive -> Warn
                            else -> TextFaint
                        },
                        trailing = when {
                            permissions.shizukuPermissionGranted -> "ready"
                            permissions.shizukuBinderAlive -> "authorize"
                            permissions.shizukuAppInstalled -> "open app"
                            else -> "install"
                        },
                        trailingColor = if (permissions.shizukuPermissionGranted) Accent else Warn,
                        onClick = onConnectShizuku,
                        divider = false,
                    )
                }

                SectionLabel("Configuration & window detection", Modifier.padding(top = 12.dp))
                Panel {
                    NavRow(
                        title = "Required permissions & illustrated guide",
                        subtitle = if (permissions.ready) {
                            "${permissions.coreGrantedCount}/${permissions.coreTotalCount} enabled · view images or open settings"
                        } else {
                            "${permissions.coreGrantedCount}/${permissions.coreTotalCount} enabled · open Google, Gemini, battery or lock screen settings"
                        },
                        subColor = if (permissions.ready) Accent else Warn,
                        trailing = "HD images",
                        trailingColor = Accent,
                        onClick = onOpenPermissions,
                    )
                    NavRow(
                        title = "Google as default assistant",
                        subtitle = if (permissions.assistantDefault) {
                            "set"
                        } else {
                            "set automatically when starting background script"
                        },
                        subColor = if (permissions.assistantDefault) Accent else Warn,
                        trailing = if (permissions.assistantDefault) null else "details",
                        onClick = onOpenSetup,
                    )
                    // Vivo giấu trang trợ lý số khỏi Cài đặt → Ứng dụng mặc định: chỉ mở được bằng intent hệ thống.
                    NavRow(
                        title = "Allow ${config.target.displayName} to see the screen",
                        subtitle = "enable “Use screen and app data” to circle and ask",
                        subColor = TextFaint,
                        trailing = "open",
                        onClick = { Intents.openAssistantSettings(context, assistantAlreadySelected = true) },
                    )
                    NavRow(
                        title = "Window patterns (${config.profile.assistantName})",
                        subtitle = config.shellWatch?.panel ?: "none yet",
                        subColor = TextFaint,
                        trailing = "scan more",
                        onClick = onOpenTriggers,
                        divider = false,
                    )
                }
                Gap(10.dp)
                BodyText(
                    "The script runs independently with shell privileges. Disabling Developer options or USB debugging, stopping Shizuku, " +
                        "closing the app or clearing recent apps will leave it running. Restart it after rebooting (requires Shizuku).",
                    11.sp,
                    TextFaint,
                    Modifier.padding(horizontal = 2.dp),
                    lineHeight = 16.sp,
                )

                SectionLabel("Without Shizuku · run from computer", Modifier.padding(top = 12.dp))
                val commands = WatchScript.adbCommands(scriptContent).joinToString("\n")
                Text(
                    commands,
                    color = TextBody,
                    fontFamily = MonoFont,
                    fontSize = 9.sp,
                    lineHeight = 13.sp,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Surface2)
                        .border(1.dp, Hairline, RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button) {
                            context.getSystemService(ClipboardManager::class.java)
                                ?.setPrimaryClip(ClipData.newPlainText("Background script", commands))
                            onMessage("ADB command to start background script copied.")
                        }
                        .padding(10.dp),
                )
                MonoText("tap to copy", 9.sp, TextDim, Modifier.padding(start = 2.dp, top = 6.dp))
            }
        }

        Column(
            Modifier
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (scriptContent != null) {
                val devStillOn = permissions.devOptionsEnabled || permissions.adbEnabled
                val canAutoConnectWireless = permissions.adbWifiEnabled && permissions.wirelessAdbPaired
                val preferShizuku = shellBackend == ShellBackend.SHIZUKU ||
                    (shellBackend == ShellBackend.AUTO && permissions.shizukuBinderAlive && !permissions.shizukuPermissionGranted)
                val ctaText = when {
                    status.busy -> "Setting up and starting script…"
                    !permissions.shizukuGranted && preferShizuku && permissions.shizukuBinderAlive ->
                        "Authorize Shizuku"
                    !permissions.shizukuGranted && preferShizuku ->
                        if (permissions.shizukuAppInstalled) "Open Shizuku" else "Install Shizuku"
                    !permissions.shizukuGranted && permissions.shizukuRunning -> "Authorize engine / Shizuku"
                    !permissions.shizukuGranted && canAutoConnectWireless -> "Connect engine (wireless debugging)"
                    !permissions.shizukuGranted -> "Pair wireless debugging (6 digits)"
                    status.running == true && devStillOn -> "Update script & disable debugging"
                    status.running == true -> "Set up & restart script"
                    devStillOn -> "Set up, start script & disable debugging"
                    else -> "Set up & start background script"
                }
                val ctaAction: () -> Unit = when {
                    !permissions.shizukuGranted && preferShizuku -> onConnectShizuku
                    !permissions.shizukuGranted && (permissions.shizukuRunning || canAutoConnectWireless) -> onRequestShizuku
                    !permissions.shizukuGranted -> onStartWirelessPairing
                    devStillOn -> onStartAndLock
                    else -> onStart
                }
                PrimaryCta(
                    text = ctaText,
                    onClick = ctaAction,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = R.drawable.lc_terminal,
                    loading = status.busy,
                )
                if (!permissions.shizukuGranted) {
                    if (preferShizuku) {
                        OutlineCta(
                            text = if (canAutoConnectWireless) {
                                "Or connect internal engine (wireless debugging)"
                            } else {
                                "Or pair internal engine (6 digits)"
                            },
                            onClick = if (canAutoConnectWireless) onConnectBuiltInEngine else onStartWirelessPairing,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        OutlineCta(
                            text = when {
                                permissions.shizukuBinderAlive -> "Use Shizuku (running · tap to authorize)"
                                permissions.shizukuAppInstalled -> "Use Shizuku backup (open app)"
                                else -> "Use Shizuku backup (download app)"
                            },
                            onClick = onConnectShizuku,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (status.running == true && permissions.shizukuGranted) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (devStillOn) {
                            OutlineCta(
                                text = "Disable debugging now",
                                onClick = onLockDevMode,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlineCta(
                            text = "Stop script",
                            onClick = onStop,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (onboarding) {
                OutlineCta(text = "Done · enter app", onClick = onFinish, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** Nhãn ngắn cho trạng thái script nền, dùng ở Cài đặt và Chế độ. */
internal data class ScriptStateUi(val label: String, val detail: String, val color: androidx.compose.ui.graphics.Color)

@Composable
internal fun scriptState(status: ScriptStatus, startedThisBoot: Boolean): ScriptStateUi = when {
    status.busy -> ScriptStateUi("…", "processing", TextDim)
    status.running == true -> ScriptStateUi("running", "pid ${status.pid} · no Accessibility required", Accent)
    status.running == false -> ScriptStateUi("stopped", "tap to restart", Danger)
    startedThisBoot -> ScriptStateUi("likely running", "requires Shizuku to check", Warn)
    else -> ScriptStateUi("inactive", "background operation · no Accessibility", TextDim)
}
