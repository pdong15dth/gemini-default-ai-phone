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

/** Gán phím / chạm mặt lưng / màn hình chính vào lối tắt "Launch AI". */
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
            if (onboarding) MonoText("STEP 4 / 4", 10.sp, TextDim, letterSpacing = 1.2.sp)
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 16.dp),
        ) {
            ScreenTitle("Assign keys & shortcuts", size = 26.sp)
            Gap(10.dp)
            BodyText(
                "Launch AI opens $target directly. " +
                    if (accessibilityOn) {
                        "Accessibility is enabled, so the app will tap the mic automatically."
                    } else {
                        "Without Accessibility, tap the mic yourself when $target opens."
                    },
                13.5.sp,
                Muted,
                lineHeight = 20.sp,
            )

            if (vivo) {
                Gap(10.dp)
                BodyText(
                    "The first time OriginOS asks if AI Key Bridge can open ${config.target.displayName}, choose Always open to prevent future redirects from being blocked.",
                    11.5.sp,
                    com.aikeybridge.ui.theme.Warn,
                    lineHeight = 16.sp,
                )
            }
            SectionLabel("Launch AI shortcut", Modifier.padding(top = 12.dp))
            Panel {
                ToggleRow(
                    title = "Show Launch AI in the app list",
                    subtitle = "make selectable for the “Open app” action",
                    checked = aliasOn,
                    onCheckedChange = {
                        Intents.setLaunchAlias(context, it)
                        aliasOn = Intents.isLaunchAliasEnabled(context)
                    },
                )
                NavRow(
                    title = "Test Launch AI now",
                    subtitle = "open $target as if pressing the key",
                    trailing = "test",
                    trailingColor = Accent,
                    onClick = {
                        context.startActivity(
                            Intent(context, LaunchActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                )
                NavRow(
                    title = "Test Circle to Search (Google)",
                    subtitle = "circle to search and translate on screen",
                    trailing = "test",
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

            SectionLabel(if (vivo) "Assign on Vivo / iQOO" else "Assign on your device", Modifier.padding(top = 12.dp))
            Panel {
                if (vivo) {
                    NavRow(
                        title = "Back tap",
                        subtitle = "Settings → search “Back tap” → Open app → Launch AI",
                        trailing = "open",
                        onClick = { Intents.openBackTap(context) },
                    )
                    NavRow(
                        title = "Quick launch",
                        subtitle = "hold Volume Down with screen off → Launch AI",
                        trailing = "open",
                        onClick = { Intents.openQuickLaunch(context) },
                    )
                    NavRow(
                        title = "Smart button",
                        subtitle = "press and hold → Voice assistant (uses default assistant)",
                        trailing = "open",
                        onClick = { Intents.openSmartKey(context) },
                        divider = false,
                    )
                } else {
                    NavRow(
                        title = "System shortcut settings",
                        subtitle = "search for “shortcuts”, “gestures” or “back tap” → Launch AI",
                        trailing = "open",
                        onClick = { Intents.openSmartKey(context) },
                        divider = false,
                    )
                }
            }
            Gap(12.dp)
            BodyText(
                "Home screen: Hold the AI Key Bridge icon and drag out “Launch AI” or “Circle to Search”.",
                11.sp,
                TextFaint,
                Modifier.padding(horizontal = 2.dp),
                lineHeight = 16.sp,
            )
            if (usageMode == UsageMode.ONE_TIME) {
                Gap(8.dp)
                BodyText(
                    "One-time setup cannot replace ${config.profile.wakePhrase?.let { "“$it”" } ?: config.profile.assistantName}. " +
                        "To redirect voice commands, switch to Full under Modes.",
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
                    text = "Done · enter app",
                    onClick = onFinish,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = R.drawable.lc_check,
                )
            } else {
                OutlineCta(
                    text = "Done",
                    onClick = onFinish,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
