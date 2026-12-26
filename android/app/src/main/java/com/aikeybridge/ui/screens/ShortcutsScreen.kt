package com.aikeybridge.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aikeybridge.LaunchActivity
import com.aikeybridge.R
import com.aikeybridge.data.ActiveConfig
import com.aikeybridge.data.UsageMode
import com.aikeybridge.ui.Intents
import com.aikeybridge.ui.components.BodyText
import com.aikeybridge.ui.components.Gap
import com.aikeybridge.ui.components.MonoText
import com.aikeybridge.ui.components.NavRow
import com.aikeybridge.ui.components.OutlineCta
import com.aikeybridge.ui.components.Panel
import com.aikeybridge.ui.components.PrimaryCta
import com.aikeybridge.ui.components.ScreenTitle
import com.aikeybridge.ui.components.SectionLabel
import com.aikeybridge.ui.components.SubHeader
import com.aikeybridge.ui.components.ToggleRow
import com.aikeybridge.ui.theme.Accent
import com.aikeybridge.ui.theme.Muted
import com.aikeybridge.ui.theme.TextDim
import com.aikeybridge.ui.theme.TextFaint

/** Gán phím / chạm mặt lưng / màn hình chính vào lối tắt "Gọi AI". */
@Composable
fun ShortcutsScreen(
    config: ActiveConfig,
    usageMode: UsageMode,
    accessibilityOn: Boolean,
    onboarding: Boolean,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var aliasOn by remember { mutableStateOf(Intents.isLaunchAliasEnabled(context)) }
    val vivo = config.profile.oem == "vivo"
    val target = config.target.displayName

    Column(modifier.fillMaxSize()) {
        SubHeader(onBack = onBack) {
            if (onboarding) MonoText("第 4 / 4 步", 10.sp, TextDim, letterSpacing = 1.2.sp)
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 16.dp),
        ) {
            ScreenTitle("绑定按键与快捷方式", size = 26.sp)
            Gap(10.dp)
            BodyText(
                "“唤起 AI”快捷方式会直接打开 $target。" +
                    if (accessibilityOn) {
                        "无障碍已开启，应用会自动点击麦克风。"
                    } else {
                        "没有无障碍时，$target 打开后由你手动点击麦克风。"
                    },
                13.5.sp,
                Muted,
                lineHeight = 20.sp,
            )

            if (vivo) {
                Gap(10.dp)
                BodyText(
                    "OriginOS 首次会询问“AI Key Bridge 想要打开 ${config.target.displayName}”——请选择“始终打开”，否则每次切换都会被拦截。",
                    11.5.sp,
                    com.aikeybridge.ui.theme.Warn,
                    lineHeight = 16.sp,
                )
            }
            SectionLabel("“唤起 AI”快捷方式", Modifier.padding(top = 12.dp))
            Panel {
                ToggleRow(
                    title = "在应用列表显示“唤起 AI”",
                    subtitle = "便于 ROM 在绑定“打开应用”时选中",
                    checked = aliasOn,
                    onCheckedChange = {
                        Intents.setLaunchAlias(context, it)
                        aliasOn = Intents.isLaunchAliasEnabled(context)
                    },
                )
                NavRow(
                    title = "立即测试“唤起 AI”",
                    subtitle = "像按键一样打开 $target",
                    trailing = "测试",
                    trailingColor = Accent,
                    onClick = {
                        context.startActivity(
                            Intent(context, LaunchActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                )
                NavRow(
                    title = "测试 Circle to Search (Google)",
                    subtitle = "圈选即可搜索并翻译屏幕",
                    trailing = "测试",
                    trailingColor = Accent,
                    onClick = {
                        context.startActivity(
                            Intent(context, LaunchActivity::class.java)
                                .setAction(LaunchActivity.ACTION_CTS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                    divider = false,
                )
            }

            SectionLabel(if (vivo) "在 Vivo / iQOO 上绑定" else "在你的设备上绑定", Modifier.padding(top = 12.dp))
            Panel {
                if (vivo) {
                    NavRow(
                        title = "背部轻敲",
                        subtitle = "设置 → 搜索“背部轻敲” → 打开应用 → 唤起 AI",
                        trailing = "打开",
                        onClick = { Intents.openBackTap(context) },
                    )
                    NavRow(
                        title = "快捷启动",
                        subtitle = "熄屏时按住音量减 → 唤起 AI",
                        trailing = "打开",
                        onClick = { Intents.openQuickLaunch(context) },
                    )
                    NavRow(
                        title = "智能键",
                        subtitle = "长按 → 语音助手（使用默认助手）",
                        trailing = "打开",
                        onClick = { Intents.openSmartKey(context) },
                        divider = false,
                    )
                } else {
                    NavRow(
                        title = "系统快捷键设置",
                        subtitle = "搜索“快捷键”“手势”或“背部轻敲” → 唤起 AI",
                        trailing = "打开",
                        onClick = { Intents.openSmartKey(context) },
                        divider = false,
                    )
                }
            }
            Gap(12.dp)
            BodyText(
                "桌面：长按 AI Key Bridge 图标 → 将“唤起 AI”或“Circle to Search”快捷方式拖到桌面。",
                11.sp,
                TextFaint,
                Modifier.padding(horizontal = 2.dp),
                lineHeight = 16.sp,
            )
            if (usageMode == UsageMode.ONE_TIME) {
                Gap(8.dp)
                BodyText(
                    "一次性模式无法替换 ${config.profile.wakePhrase?.let { "“$it”" } ?: config.profile.assistantName}。" +
                        "如需更换语音，请在“模式”中切换到“完整”。",
                    11.sp,
                    TextFaint,
                    Modifier.padding(horizontal = 2.dp),
                    lineHeight = 16.sp,
                )
            }
        }
        Column(
            Modifier
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
        ) {
            if (onboarding) {
                PrimaryCta(
                    text = "完成 · 进入应用",
                    onClick = onFinish,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = R.drawable.lc_check,
                )
            } else {
                OutlineCta(
                    text = "Xong",
                    onClick = onFinish,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
