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
            if (onboarding) MonoText("步骤 4 / 4", 10.sp, TextDim, letterSpacing = 1.2.sp)
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 16.dp),
        ) {
            ScreenTitle("后台脚本", size = 26.sp)
            Gap(10.dp)
            BodyText(
                "纯后台脚本版——APK 中完全没有无障碍服务，因此可用于所有银行应用。 " +
                    "点击开启一次：应用自动执行激活命令并在内存中后台运行脚本。之后关闭开发者选项和 USB 调试，脚本仍会运行。",
                13.5.sp,
                Muted,
                lineHeight = 20.sp,
            )

            if (scriptContent == null) {
                Gap(16.dp)
                BodyText(
                    "${config.profile.displayName} 暂无默认窗口样本。点击下方“探测助手窗口”，用 Shizuku 自动捕获窗口。",
                    12.sp,
                    Warn,
                    lineHeight = 17.sp,
                )
                Gap(12.dp)
                OutlineCta(
                    text = "探测助手窗口",
                    onClick = onOpenTriggers,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                SectionLabel("状态", Modifier.padding(top = 12.dp))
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
                                    status.busy -> "正在激活并启动脚本…"
                                    status.running == true -> "正在内存中后台运行"
                                    status.running == false -> "已停止"
                                    startedThisBoot -> "正在运行（已关闭 Shizuku / 调试）"
                                    else -> "本次开机后尚未开启"
                                },
                                14.sp,
                                com.aikeybridge.ui.theme.TextMain,
                            )
                            MonoText(
                                when {
                                    status.running == true && status.detachedFromAdbd == true ->
                                        "pid ${status.pid} · 已脱离 adbd · 关闭调试仍运行"
                                    status.running == true && status.detachedFromAdbd == false ->
                                        "pid ${status.pid} · 后台运行中 · 关闭调试仍运行"
                                    status.running == true -> "pid ${status.pid} · ${WatchScript.PATH}"
                                    startedThisBoot -> "本次开机后已开启 · 喊 $wake 试试"
                                    status.running == null -> "开启 Shizuku 以激活并启动"
                                    else -> "喊 $wake 仍会打开 ${config.profile.assistantName}"
                                },
                                9.sp,
                                if (status.running == true || startedThisBoot) Accent else TextFaint,
                            )
                        }
                        if (permissions.shizukuGranted) {
                            MonoText(
                                "检查",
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
                    SectionLabel("最后一步 · 使用银行应用和 VNeID", Modifier.padding(top = 12.dp))
                    Panel {
                        NavRow(
                            title = if (bankSafe) {
                                "已关闭开发者选项和调试 ✓"
                            } else {
                                "关闭开发者选项和调试"
                            },
                            subtitle = when {
                                bankSafe ->
                                    "可正常使用所有银行应用和 VNeID · 脚本仍后台运行"
                                permissions.shizukuGranted ->
                                    "点击让 Engine 立即关闭调试 · 脚本和 Engine 仍后台运行"
                                else ->
                                    "使用银行应用必须关闭 · 脚本仍运行，仅在重启手机后失效"
                            },
                            subColor = if (bankSafe) Accent else Warn,
                            trailing = when {
                                bankSafe -> "已关闭"
                                permissions.shizukuGranted -> "立即关闭"
                                else -> "打开"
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

                SectionLabel("命令执行工具（Engine 与 Shizuku 备用）", Modifier.padding(top = 12.dp))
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
                Gap(8.dp)
                Panel {
                    val canAutoConnectWireless = permissions.adbWifiEnabled && permissions.wirelessAdbPaired
                    NavRow(
                        title = "内置引擎（无线调试 6 位码）",
                        subtitle = when {
                            permissions.engineDaemonRunning && !permissions.devOptionsEnabled && !permissions.adbEnabled ->
                                "后台运行中 · 已关闭调试 ✓"
                            permissions.engineDaemonRunning ->
                                "已在内存中连接（UID 2000）✓"
                            canAutoConnectWireless ->
                                "之前已配对 · 点击重新连接"
                            else ->
                                "点击配对无线调试 6 位码（无需安装外部应用）"
                        },
                        subColor = if (permissions.engineDaemonRunning) Accent else Warn,
                        trailing = when {
                            permissions.engineDaemonRunning -> "就绪"
                            canAutoConnectWireless -> "连接"
                            else -> "配对 6 位码"
                        },
                        trailingColor = if (permissions.engineDaemonRunning) Accent else Warn,
                        onClick = when {
                            permissions.engineDaemonRunning -> onConnectBuiltInEngine
                            canAutoConnectWireless -> onConnectBuiltInEngine
                            else -> onStartWirelessPairing
                        },
                    )
                    NavRow(
                        title = "Shizuku（外部应用 · 稳定备用）",
                        subtitle = when {
                            permissions.shizukuPermissionGranted ->
                                "已授权并连接 Binder ✓（Engine 出错时自动备用）"
                            permissions.shizukuBinderAlive ->
                                "Shizuku 运行中 · 点击立即授权"
                            permissions.shizukuAppInstalled ->
                                "已安装 Shizuku · 点击打开 Shizuku 应用并点 Start"
                            else ->
                                "内置引擎出错时备用 · 点击安装或打开 Shizuku"
                        },
                        subColor = when {
                            permissions.shizukuPermissionGranted -> Accent
                            permissions.shizukuBinderAlive -> Warn
                            else -> TextFaint
                        },
                        trailing = when {
                            permissions.shizukuPermissionGranted -> "就绪"
                            permissions.shizukuBinderAlive -> "授权"
                            permissions.shizukuAppInstalled -> "打开应用"
                            else -> "安装"
                        },
                        trailingColor = if (permissions.shizukuPermissionGranted) Accent else Warn,
                        onClick = onConnectShizuku,
                        divider = false,
                    )
                }

                SectionLabel("配置与捕获窗口", Modifier.padding(top = 12.dp))
                Panel {
                    NavRow(
                        title = "必需权限与指引图片",
                        subtitle = if (permissions.ready) {
                            "已满足 ${permissions.coreGrantedCount}/${permissions.coreTotalCount} 项 · 查看图片或打开设置"
                        } else {
                            "已开启 ${permissions.coreGrantedCount}/${permissions.coreTotalCount} 项 · 直接打开 Google、Gemini、电池、锁屏权限"
                        },
                        subColor = if (permissions.ready) Accent else Warn,
                        trailing = "高清图片",
                        trailingColor = Accent,
                        onClick = onOpenPermissions,
                    )
                    NavRow(
                        title = "Google 为默认助手",
                        subtitle = if (permissions.assistantDefault) {
                            "已设置"
                        } else {
                            "点击“开启后台脚本”时自动设置"
                        },
                        subColor = if (permissions.assistantDefault) Accent else Warn,
                        trailing = if (permissions.assistantDefault) null else "详情",
                        onClick = onOpenSetup,
                    )
                    // Vivo giấu trang trợ lý số khỏi Cài đặt → Ứng dụng mặc định: chỉ mở được bằng intent hệ thống.
                    NavRow(
                        title = "允许 ${config.target.displayName} 查看屏幕",
                        subtitle = "开启\"使用屏幕和应用数据\"以圈选提问",
                        subColor = TextFaint,
                        trailing = "打开",
                        onClick = { Intents.openAssistantSettings(context, assistantAlreadySelected = true) },
                    )
                    NavRow(
                        title = "窗口样本（${config.profile.assistantName}）",
                        subtitle = config.shellWatch?.panel ?: "暂无",
                        subColor = TextFaint,
                        trailing = "再探测",
                        onClick = onOpenTriggers,
                        divider = false,
                    )
                }
                Gap(10.dp)
                BodyText(
                    "注意：脚本使用 shell 权限独立运行，不依赖应用：关闭开发者选项、USB 调试、停止 Shizuku， " +
                        "划掉应用或清理多任务都不会让脚本停止。重启手机后需重新开启（需要 Shizuku）。",
                    11.sp,
                    TextFaint,
                    Modifier.padding(horizontal = 2.dp),
                    lineHeight = 16.sp,
                )

                SectionLabel("没有 Shizuku · 从电脑运行", Modifier.padding(top = 12.dp))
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
                                ?.setPrimaryClip(ClipData.newPlainText("后台脚本", commands))
                            onMessage("已复制开启后台脚本的 ADB 命令。")
                        }
                        .padding(10.dp),
                )
                MonoText("点击复制", 9.sp, TextDim, Modifier.padding(start = 2.dp, top = 6.dp))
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
                    status.busy -> "正在激活并启动脚本…"
                    !permissions.shizukuGranted && preferShizuku && permissions.shizukuBinderAlive ->
                        "授予 Shizuku 权限"
                    !permissions.shizukuGranted && preferShizuku ->
                        if (permissions.shizukuAppInstalled) "打开 Shizuku 应用" else "安装 Shizuku"
                    !permissions.shizukuGranted && permissions.shizukuRunning -> "授予 Engine / Shizuku 权限"
                    !permissions.shizukuGranted && canAutoConnectWireless -> "连接 Engine（无线调试）"
                    !permissions.shizukuGranted -> "配对无线调试（6 位码）"
                    status.running == true && devStillOn -> "更新脚本并关闭调试"
                    status.running == true -> "激活并重新开启脚本"
                    devStillOn -> "激活、开启脚本并关闭调试"
                    else -> "激活并开启后台脚本"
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
                                "或连接内置引擎（无线调试）"
                            } else {
                                "或配对内置引擎（6 位码）"
                            },
                            onClick = if (canAutoConnectWireless) onConnectBuiltInEngine else onStartWirelessPairing,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        OutlineCta(
                            text = when {
                                permissions.shizukuBinderAlive -> "使用 Shizuku（运行中 · 点击授权）"
                                permissions.shizukuAppInstalled -> "使用 Shizuku 备用（打开 Shizuku 应用）"
                                else -> "使用 Shizuku 备用（下载应用）"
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
                                text = "立即关闭调试",
                                onClick = onLockDevMode,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlineCta(
                            text = "关闭脚本",
                            onClick = onStop,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (onboarding) {
                OutlineCta(text = "完成 · 进入应用", onClick = onFinish, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** Nhãn ngắn cho trạng thái script nền, dùng ở Cài đặt và Chế độ. */
internal data class ScriptStateUi(val label: String, val detail: String, val color: androidx.compose.ui.graphics.Color)

@Composable
internal fun scriptState(status: ScriptStatus, startedThisBoot: Boolean): ScriptStateUi = when {
    status.busy -> ScriptStateUi("…", "处理中", TextDim)
    status.running == true -> ScriptStateUi("运行中", "pid ${status.pid} · 无需无障碍", Accent)
    status.running == false -> ScriptStateUi("已停止", "点击重新开启", Danger)
    startedThisBoot -> ScriptStateUi("可能在运行", "需 Shizuku 才能检查", Warn)
    else -> ScriptStateUi("未开启", "后台运行 · 不使用无障碍", TextDim)
}
