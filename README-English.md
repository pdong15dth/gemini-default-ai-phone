# AI Key Bridge

**Say “Hi Jovi” and open your chosen AI assistant.**

AI Key Bridge is an open-source Android app that redirects a phone’s built-in assistant to Gemini, Google Circle to Search, ChatGPT Voice, Claude, or another installed app. It supports voice commands, hardware buttons, and shortcuts, depending on the device and configuration. It can also activate the microphone for supported targets.

The built-in engine pairs through Android wireless debugging using a six-digit code. Shizuku is available as an alternative. The background script can continue running after debugging is disabled, but it must be restarted after a reboot. Android 11 or later is required. Device support varies. The original project reports testing on a Vivo X300 Pro with OriginOS. Other manufacturer profiles are beta.

This English build includes translated app screens, setup instructions, notifications, and errors. Vietnamese labels used to recognize system settings and assistant controls remain in the automation rules. Illustrated guides describe the settings in English. Third-party apps and system screens use their own languages.

# AI Key Bridge 1.0.14 — English Android build

Requires Android 11 or later. Open the signed APK on the phone and follow the installer. Android requires the same signing certificate for updates. Back up your settings before removing an incompatible installation. Uninstalling clears local app data.

## Setup

1. Confirm the detected phone profile. For unsupported models, grant permissions and use Detect assistant to capture the original assistant window.
2. Select a target app and choose shortcuts only or the background script. For shortcuts, assign Launch AI to a gesture or button in system settings.
3. For background operation, review the permission guide. The English illustrations show which options to select. Actual settings vary by device and language.
4. Connect the internal engine with wireless debugging or authorize Shizuku. Pair only on a trusted network. Enter the pairing code through the AI Key Bridge notification. Review the system commands before starting the script.
5. Test the original wake phrase and hardware button. Restart the script after a reboot. Use System to restore defaults or review logs. Diagnostic archives may contain sensitive system data. Share them privately.

## Build and test

Install JDK 17, Android SDK Platform 35, Build Tools 35.0.0 and Platform Tools. Set ANDROID_HOME to the SDK location. From the directory containing gradlew, run

    ./gradlew testDebugUnitTest assembleDebug

On Windows use gradlew.bat. Release builds use the environment variables ANDROID_KEYSTORE_PATH, ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS and ANDROID_KEY_PASSWORD. Set all four before running

    ./gradlew testReleaseUnitTest assembleRelease

Without those variables the original build configuration falls back to debug signing. Signing credentials are excluded from this archive.

The app presents English UI, notifications, errors and instructions. Vietnamese settings labels and voice-control patterns remain in the automation logic. System dialogs, third-party apps, device logs and command output follow their original languages. Developer comments may be in Vietnamese.
