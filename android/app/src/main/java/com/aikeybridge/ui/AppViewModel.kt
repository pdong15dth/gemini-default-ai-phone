package com.aikeybridge.ui

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aikeybridge.data.ActionMode
import com.aikeybridge.data.ActiveConfig
import com.aikeybridge.data.ConfigResolver
import com.aikeybridge.data.ConfigSource
import com.aikeybridge.data.CustomTrigger
import com.aikeybridge.data.HardwareMode
import com.aikeybridge.data.ThemeMode
import com.aikeybridge.data.UsageMode
import com.aikeybridge.data.PermissionSnapshot
import com.aikeybridge.data.PermissionsReader
import com.aikeybridge.data.SettingsRepository
import com.aikeybridge.data.ShellBackend
import com.aikeybridge.diagnostics.AttemptLog
import com.aikeybridge.diagnostics.AttemptStats
import com.aikeybridge.diagnostics.AttemptSummary
import com.aikeybridge.diagnostics.Diagnostics
import com.aikeybridge.model.AssistantTarget
import com.aikeybridge.model.OemProfile
import com.aikeybridge.service.LogSniffer
import com.aikeybridge.service.LogStatus
import com.aikeybridge.service.RedirectState
import com.aikeybridge.service.RuntimeStatus
import com.aikeybridge.service.Sniffer
import com.aikeybridge.shell.BuiltInWirelessAdb
import com.aikeybridge.shell.EngineBinderProvider
import com.aikeybridge.shell.EngineDaemonMain
import com.aikeybridge.shell.ProvisionReport
import com.aikeybridge.shell.Provisioner
import com.aikeybridge.shell.ShizukuShell
import com.aikeybridge.shell.StepPhase
import com.aikeybridge.shell.WatchScript
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

data class AppEntry(val packageName: String, val label: String)

/** Trạng thái script nền. [running] = null nghĩa là chưa kiểm tra được (thiếu Shizuku). */
data class ScriptStatus(
    val running: Boolean? = null,
    val busy: Boolean = false,
    val pid: String = "",
    val detachedFromAdbd: Boolean? = null,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    private val settingsRepository = SettingsRepository(app)
    private val source = ConfigSource(app, settingsRepository)
    private val shell = ShizukuShell(app)

    val catalog = source.catalog
    val device = source.device
    val settings = settingsRepository.state

    val config: StateFlow<ActiveConfig> = settings
        .map(source::resolve)
        .stateIn(viewModelScope, SharingStarted.Eagerly, source.current())

    private val _permissions = MutableStateFlow(PermissionSnapshot())
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _setup = MutableStateFlow(config.value.let { SetupUiState.from(it.provisioning, it.restore) })
    val setup: StateFlow<SetupUiState> = _setup.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _exportFile = MutableStateFlow<File?>(null)
    val exportFile: StateFlow<File?> = _exportFile.asStateFlow()

    private val _apps = MutableStateFlow<List<AppEntry>?>(null)
    val apps: StateFlow<List<AppEntry>?> = _apps.asStateFlow()

    val logEntries = Diagnostics.entries
    val attempts = AttemptLog.attempts
    val redirectState: StateFlow<RedirectState> = RuntimeStatus.state
    val serviceConnected: StateFlow<Boolean> = RuntimeStatus.connected
    val sniffer = Sniffer.state
    val logSniffer = LogSniffer.state
    val logAccess = LogStatus.access
    val wirelessAdb = BuiltInWirelessAdb.state
    val readLogsCommand: String = "adb shell pm grant ${application.packageName} android.permission.READ_LOGS"

    private val minuteTicker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000)
        }
    }

    val now: StateFlow<Long> = minuteTicker
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), System.currentTimeMillis())

    val summary: StateFlow<AttemptSummary> = combine(attempts, minuteTicker) { list, now ->
        AttemptStats.summarize(list, now)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AttemptStats.summarize(emptyList(), System.currentTimeMillis()),
    )

    val romChanged: StateFlow<Boolean> = settings
        .map { it.provisionedFingerprint != null && it.provisionedFingerprint != device.fingerprint }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private var snifferJob: Job? = null

    private val _script = MutableStateFlow(ScriptStatus())
    val script: StateFlow<ScriptStatus> = _script.asStateFlow()

    /**
     * Nhịp sống script ghi mỗi [WatchScript.ALIVE_INTERVAL_S] giây vào thư mục của app, đọc được cả khi Shizuku đã dừng.
     * true = còn chạy, false = đã dừng trong lần khởi động này, null = chưa chạy từ khi bật máy.
     */
    private fun scriptAlive(): Boolean? {
        val alive = scriptEventLog?.parentFile?.let { File(it, WatchScript.ALIVE_FILE) } ?: return null
        if (!alive.exists() || alive.length() == 0L) return if (scriptStartedThisBoot) false else null
        val now = System.currentTimeMillis()
        val bootAt = now - android.os.SystemClock.elapsedRealtime()
        val modified = alive.lastModified()
        if (modified < bootAt) return null
        return now - modified < (WatchScript.ALIVE_INTERVAL_S * 2 + ALIVE_GRACE_S) * 1000L
    }

    /** Script đã bật sau lần khởi động máy gần nhất thì nhiều khả năng còn chạy. */
    val scriptStartedThisBoot: Boolean
        get() {
            val bootAt = System.currentTimeMillis() - android.os.SystemClock.elapsedRealtime()
            return settingsRepository.state.value.scriptStartedAt > bootAt
        }

    /** File script nền ghi mỗi lần chuyển hướng; nằm trong thư mục riêng của app để app đọc được. */
    private val scriptEventLog: File?
        get() = app.getExternalFilesDir(null)?.let { File(it, "script-events.log") }

    fun scriptContent(): String? {
        val active = config.value
        val watch = active.shellWatch ?: return null
        val log = scriptEventLog?.absolutePath ?: "/dev/null"
        val mic = active.target.overlayMic ?: catalog.target(AssistantTarget.GEMINI)?.overlayMic
        return WatchScript.content(
            watch = watch,
            keyevent = active.target.shellKeyevent ?: GEMINI_ASSIST_KEY,
            eventLog = log,
            dismissDelayMs = active.dismissDelayMs,
            mic = mic,
            voiceAction = active.voiceAction,
            buttonAction = active.buttonAction,
        )
    }

    private val scriptImportLock = Any()

    /** Đưa các lượt script nền đã ghi vào Nhật ký, rồi xoá file. */
    fun importScriptEvents() {
        val file = scriptEventLog ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val lines = synchronized(scriptImportLock) {
                val read = runCatching { if (file.exists()) file.readLines() else emptyList() }.getOrDefault(emptyList())
                if (read.isNotEmpty()) {
                    runCatching { file.writeText("") }
                }
                read
            }
            if (lines.isEmpty()) return@launch
            val active = config.value
            lines.mapNotNull(WatchScript::parseEvent).forEach { (at, kind) ->
                val mode = if (kind == "voice") active.voiceAction else active.buttonAction
                val dst = when (mode) {
                    ActionMode.GOOGLE_CTS -> "Google · Circle to Search"
                    ActionMode.GOOGLE_APP -> "Google"
                    ActionMode.GEMINI_SCREEN -> "Gemini · 询问屏幕"
                    ActionMode.GEMINI_VOICE -> "Gemini"
                    ActionMode.DEFAULT -> active.target.displayName
                }
                AttemptLog.record(
                    com.aikeybridge.diagnostics.Attempt(
                        at = at,
                        flow = if (kind == "voice") "${active.profile.assistantName} → $dst" else "按键 → $dst",
                        ok = true,
                        durationMs = SCRIPT_FLOW_MS,
                        detail = "后台脚本 · ${if (kind == "voice") "语音指令" else "按键"}",
                    ),
                )
            }
            Diagnostics.info("script", "从后台脚本导入 ${lines.size} 条。")
        }
    }

    fun checkScript() {
        refreshPermissions()
        if (!_permissions.value.shizukuGranted) {
            // Không có Shizuku thì không xem được tiến trình: dựa vào nhịp sống script tự ghi.
            _script.update { it.copy(running = scriptAlive(), pid = "", detachedFromAdbd = null) }
            return
        }
        viewModelScope.launch {
            val result = shell.exec(WatchScript.statusCommand())
            val pid = result.stdout.trim().lineSequence().firstOrNull()?.trim()?.substringBefore(' ').orEmpty()
            val running = result.stdout.isNotBlank()
            val detached = if (running && pid.isNotEmpty()) {
                val cg = shell.exec(WatchScript.cgroupCommand(pid))
                if (cg.ok && cg.stdout.isNotBlank()) WatchScript.processGroups(cg.stdout).isEmpty() else null
            } else {
                null
            }
            _script.update { it.copy(running = running, pid = pid, detachedFromAdbd = detached) }
        }
    }

    fun startScript(autoLockDevMode: Boolean = false) {
        val content = scriptContent() ?: run {
            _message.value = "${config.value.profile.displayName} 还没有后台脚本的窗口样本。请点击探测助手。"
            return
        }
        if (_script.value.busy) return
        scriptManuallyStopped = false
        vivoQueryJob?.cancel()
        scriptEventLog?.parentFile?.mkdirs()
        viewModelScope.launch {
            _script.update { it.copy(busy = true) }
            refreshPermissions()
            if (!_permissions.value.shizukuGranted) {
                val backend = settingsRepository.state.value.shellBackend
                if (backend == ShellBackend.SHIZUKU) {
                    _script.update { it.copy(busy = false) }
                    connectOrOpenShizuku()
                    return@launch
                }
                val connected = BuiltInWirelessAdb.connectAndBootstrapDaemon(app)
                refreshPermissions()
                if (!connected && !_permissions.value.shizukuGranted) {
                    _script.update { it.copy(busy = false) }
                    _message.value = "无法连接 Engine 或 Shizuku。请使用无线调试的 6 位配对码进行配对，或启动 Shizuku 应用。"
                    return@launch
                }
            }
            // Đảm bảo EngineDaemonMain (UID 2000) đã chạy trong RAM và cập nhật lên bản mới nhất
            shell.exec(EngineDaemonMain.bootstrapCommand(app))
            val active = config.value
            ensureAppPrivileges(active.target.id)
            if (active.provisioning.isNotEmpty()) {
                _setup.value = SetupUiState.from(active.provisioning, active.restore).copy(running = true)
                Diagnostics.info("setup", "开启脚本前自动运行 ${active.provisioning.size} 条激活命令 · ${active.flowLabel}。")
                val report = Provisioner(shell, active.provisioning, active.restore).runProvisioning { step, phase, detail ->
                    _setup.update { state ->
                        state.copy(
                            steps = state.steps.map { item ->
                                if (item.id == step.id) item.copy(status = phase.toStatus(), message = detail) else item
                            },
                        )
                    }
                }
                _setup.update { it.copy(running = false, provisioningReport = report) }
                if (report.passed > 0) settingsRepository.setProvisionedFingerprint(device.fingerprint)
            }
            val install = shell.exec(WatchScript.installCommand(content))
            if (!install.ok) {
                Diagnostics.error("script", "写入脚本失败：${install.output}")
                _message.value = "无法写入脚本：${install.output.ifBlank { "命令返回 ${install.exitCode}" }}"
                _script.update { it.copy(busy = false) }
                return@launch
            }
            shell.exec(WatchScript.stopCommand())
            shell.exec(WatchScript.startCommand())
            delay(700)
            val status = shell.exec(WatchScript.statusCommand())
            val running = status.stdout.isNotBlank()
            if (running) {
                scriptUpdatedThisProcess = true
                settingsRepository.setScriptStartedAt(System.currentTimeMillis())
            }
            val pid = status.stdout.trim().lineSequence().firstOrNull()?.trim()?.substringBefore(' ').orEmpty()
            val detached = if (running && pid.isNotEmpty()) logScriptCgroup(pid) else null

            if (running && autoLockDevMode) {
                PermissionsReader.lockDeveloperModeFromApp(app)
                shell.exec(EngineDaemonMain.LOCK_DEV_MODE_CMD)
                Diagnostics.success("script", "已自动关闭开发者选项和调试，以便使用银行应用 / VNeID。")
            }

            _script.value = ScriptStatus(
                running = running,
                busy = false,
                pid = pid,
                detachedFromAdbd = detached,
            )
            refreshPermissions()
            Diagnostics.log(
                if (running) Diagnostics.Level.SUCCESS else Diagnostics.Level.ERROR,
                "script",
                if (running) "后台脚本正在运行（${WatchScript.PATH}）。" else "后台脚本无法运行。",
            )
            _message.value = when {
                running && autoLockDevMode ->
                    "已开启后台脚本并关闭调试 / 开发者选项！可正常使用银行应用和 VNeID。"
                running ->
                    "后台脚本正在运行。请在第 3 步点击“立即关闭调试”以使用银行应用——脚本仍会继续运行。"
                else ->
                    "脚本无法运行——请查看日志。"
            }
        }
    }

    private suspend fun ensureAppPrivileges(targetId: String = config.value.target.id) {
        if (!PermissionsReader.hasWriteSecureSettings(app)) {
            shell.exec("pm grant ${app.packageName} android.permission.WRITE_SECURE_SETTINGS")
        }
        if (!_permissions.value.readLogs) {
            shell.exec("pm grant ${app.packageName} android.permission.READ_LOGS")
        }
        PermissionsReader.applyAssistantSecureSettingsFromApp(app, targetId)
    }

    /**
     * Đảm bảo `akb-gemini.sh` đã được cài và chạy ngầm khi đang ở chế độ [UsageMode.SCRIPT].
     * Giúp người dùng dù bấm "Tắt Tùy chọn nhà phát triển" ngay ở bước 3 hay vừa chạy xong 9 lệnh ở bước 4
     * thì script nền vẫn luôn được cài đặt và kích hoạt đầy đủ.
     */
    private suspend fun ensureWatchScriptStartedQuietly() {
        if (settingsRepository.state.value.usageMode != UsageMode.SCRIPT) return
        val content = scriptContent() ?: return
        scriptEventLog?.parentFile?.mkdirs()
        ensureAppPrivileges()
        val install = shell.exec(WatchScript.installCommand(content))
        if (!install.ok) return
        shell.exec(WatchScript.stopCommand())
        shell.exec(WatchScript.startCommand())
        delay(350)
        val status = shell.exec(WatchScript.statusCommand())
        val running = status.stdout.isNotBlank()
        if (running) {
            scriptUpdatedThisProcess = true
            settingsRepository.setScriptStartedAt(System.currentTimeMillis())
            val pid = status.stdout.trim().lineSequence().firstOrNull()?.trim()?.substringBefore(' ').orEmpty()
            val detached = if (pid.isNotEmpty()) logScriptCgroup(pid) else null
            _script.value = ScriptStatus(running = true, busy = false, pid = pid, detachedFromAdbd = detached)
            Diagnostics.success("script", "已自动安装并启动后台脚本（${WatchScript.PATH}）。")
        }
    }

    /**
     * Tắt sạch Gỡ lỗi USB và Tùy chọn nhà phát triển bằng 1 chạm qua Engine nội bộ.
     */
    fun lockDeveloperMode() {
        scriptManuallyStopped = false
        vivoQueryJob?.cancel()
        viewModelScope.launch {
            shell.exec(EngineDaemonMain.bootstrapCommand(app))
            ensureAppPrivileges()
            if (_script.value.running != true) {
                ensureWatchScriptStartedQuietly()
            }
            val lockedFromApp = PermissionsReader.lockDeveloperModeFromApp(app)
            val res = shell.exec(EngineDaemonMain.LOCK_DEV_MODE_CMD)
            delay(200)
            refreshPermissions()
            if (lockedFromApp || res.ok || (!_permissions.value.devOptionsEnabled && !_permissions.value.adbEnabled)) {
                Diagnostics.success("security", "已关闭开发者选项和调试——可正常使用银行应用和 VNeID。")
                _message.value = "已开启后台脚本并关闭开发者选项 / 调试！可正常使用银行应用和 VNeID。"
            } else {
                Intents.openDeveloperSettings(app)
                _message.value = "请关闭页面顶部的开发者选项开关。"
            }
        }
    }

    /** Kết nối Engine nội bộ qua Gỡ lỗi không dây (hoặc đánh thức daemon sẵn có trong RAM). */
    fun connectBuiltInEngine() {
        if (settingsRepository.state.value.shellBackend == ShellBackend.SHIZUKU) {
            settingsRepository.setShellBackend(ShellBackend.AUTO)
        }
        viewModelScope.launch {
            EngineBinderProvider.requestDaemonReconnect(app)
            delay(180)
            if (EngineBinderProvider.isAlive(app)) {
                shell.exec(EngineDaemonMain.bootstrapCommand(app))
                if (_script.value.running != true) ensureWatchScriptStartedQuietly()
                refreshPermissions()
                _message.value = "已在内存中连接内置引擎（UID 2000）！"
                return@launch
            }
            val ok = BuiltInWirelessAdb.connectAndBootstrapDaemon(app)
            if (ok && _script.value.running != true) {
                ensureWatchScriptStartedQuietly()
            }
            refreshPermissions()
            if (ok) {
                _message.value = "已通过无线调试连接内置引擎！"
            } else {
                startWirelessPairing()
            }
        }
    }

    /** Mở ứng dụng Shizuku hoặc xin quyền Shizuku (dự phòng ổn định cho Engine nội bộ). */
    fun connectOrOpenShizuku() {
        val shizukuRawRunning = runCatching { !Shizuku.isPreV11() && Shizuku.pingBinder() }.getOrDefault(false)
        val shizukuRawGranted = shizukuRawRunning && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (shizukuRawGranted) {
            if (settingsRepository.state.value.shellBackend == ShellBackend.BUILTIN) {
                settingsRepository.setShellBackend(ShellBackend.AUTO)
            }
            refreshPermissions()
            _message.value = "Shizuku 已授权，可以执行命令！"
            return
        }
        if (shizukuRawRunning) {
            if (settingsRepository.state.value.shellBackend == ShellBackend.BUILTIN) {
                settingsRepository.setShellBackend(ShellBackend.AUTO)
            }
            runCatching { Shizuku.requestPermission(SHIZUKU_REQUEST_CODE) }
                .onFailure { _message.value = "无法发送 Shizuku 权限请求：${it.message}" }
            return
        }
        Intents.openShizuku(app)
        _message.value = if (_permissions.value.shizukuAppInstalled) {
            "请打开 Shizuku → 点击 Start（无线调试），然后返回 AI Key Bridge。"
        } else {
            "请安装 Shizuku 应用，点击 Start 后返回 AI Key Bridge。"
        }
    }

    fun startWirelessPairing() {
        BuiltInWirelessAdb.startPairingFlow(app)
        Intents.openWirelessDebuggingSettings(app)
        _message.value = "打开无线调试 → 使用配对码配对设备，然后在通知栏输入 6 位数字。"
    }

    fun stopWirelessPairing() {
        BuiltInWirelessAdb.stopPairingFlow(app)
    }

    fun submitWirelessPairingCode(code: String) {
        BuiltInWirelessAdb.submitPairingCode(app, code) { ok, msg ->
            viewModelScope.launch {
                if (ok && _script.value.running != true) {
                    ensureWatchScriptStartedQuietly()
                }
                refreshPermissions()
                _message.value = msg
            }
        }
    }

    /** Script còn trong nhóm tiến trình của adbd (như Android 16) thì neo giữ adbd qua adb_wifi_enabled=1. */
    private suspend fun logScriptCgroup(pid: String): Boolean? {
        val result = shell.exec(WatchScript.cgroupCommand(pid))
        if (!result.ok || result.stdout.isBlank()) {
            Diagnostics.warn("script", "无法读取脚本的 cgroup（pid $pid）：${result.output}")
            return null
        }
        val groups = WatchScript.processGroups(result.stdout)
        return if (groups.isEmpty()) {
            Diagnostics.success("script", "脚本已进入根组 · 关闭调试不会让脚本停止。")
            true
        } else {
            Diagnostics.info(
                "script",
                "脚本正在组 ${groups.joinToString()} 中运行。",
            )
            false
        }
    }

    fun stopScript() {
        scriptManuallyStopped = true
        refreshPermissions()
        if (!_permissions.value.shizukuGranted) {
            _message.value = "需要 Shizuku 才能关闭脚本。或者重启手机。"
            return
        }
        viewModelScope.launch {
            _script.update { it.copy(busy = true) }
            runCatching {
                scriptEventLog?.parentFile?.let {
                    File(it, WatchScript.ENABLED_FILE).writeText("")
                    File(it, WatchScript.ALIVE_FILE).writeText("")
                }
            }
            shell.exec(WatchScript.stopCommand())
            settingsRepository.setScriptStartedAt(0)
            delay(300)
            val status = shell.exec(WatchScript.statusCommand())
            _script.value = ScriptStatus(running = status.stdout.isNotBlank(), busy = false)
            Diagnostics.info("script", "已关闭后台脚本。")
            _message.value = "已关闭后台脚本。"
        }
    }
    private var logSnifferJob: Job? = null
    private var vivoQueryJob: Job? = null
    private val vivoQueryRunning = java.util.concurrent.atomic.AtomicBoolean(false)
    private val autoStartingScript = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile
    private var scriptUpdatedThisProcess = false
    @Volatile
    private var scriptManuallyStopped = false
    private var exporting = false

    private val binderReceived = Shizuku.OnBinderReceivedListener { refreshPermissions() }
    private val binderDead = Shizuku.OnBinderDeadListener { refreshPermissions() }
    private val engineListener: () -> Unit = {
        viewModelScope.launch { refreshPermissions() }
    }

    init {
        Diagnostics.init(app)
        AttemptLog.init(app)
        BuiltInWirelessAdb.init(app)
        refreshPermissions()
        EngineBinderProvider.addListener(engineListener)
        runCatching { Shizuku.addBinderReceivedListenerSticky(binderReceived) }
        runCatching { Shizuku.addBinderDeadListener(binderDead) }

        viewModelScope.launch {
            while (true) {
                delay(30_000)
                importScriptEvents()
            }
        }

        viewModelScope.launch {
            config.collect { active ->
                refreshPermissions()
                val current = _setup.value
                val ids = active.provisioning.map { it.id }
                if (!current.running && !current.restoring && current.steps.map { it.id } != ids) {
                    _setup.value = SetupUiState.from(active.provisioning, active.restore)
                }
            }
        }
    }

    fun refreshPermissions() {
        importScriptEvents()
        val active = config.value
        val currentSettings = settingsRepository.state.value
        val snap = PermissionsReader.read(
            context = app,
            settings = currentSettings,
            targetPackages = active.target.packages,
            assistantRequired = false,
            nativeAssistantPackages = active.profile.assistantPackages,
        )
        _permissions.value = snap
        if (snap.shizukuGranted &&
            !scriptManuallyStopped &&
            currentSettings.usageMode == UsageMode.SCRIPT &&
            currentSettings.redirectEnabled &&
            !_setup.value.running &&
            !_script.value.busy &&
            !exporting &&
            (!scriptUpdatedThisProcess || _script.value.running != true) &&
            autoStartingScript.compareAndSet(false, true)
        ) {
            viewModelScope.launch {
                try {
                    if (!scriptUpdatedThisProcess || !EngineBinderProvider.isAlive(app)) {
                        shell.exec(EngineDaemonMain.bootstrapCommand(app))
                    }
                    if (!scriptUpdatedThisProcess) {
                        ensureWatchScriptStartedQuietly()
                    } else {
                        val status = shell.exec(WatchScript.statusCommand())
                        val running = status.stdout.isNotBlank()
                        if (running) {
                            val pid = status.stdout.trim().lineSequence().firstOrNull()?.trim()?.substringBefore(' ').orEmpty()
                            _script.update { it.copy(running = true, pid = pid) }
                        } else {
                            ensureWatchScriptStartedQuietly()
                        }
                    }
                } finally {
                    autoStartingScript.set(false)
                }
            }
        }
        if (snap.shizukuGranted && !_setup.value.running && !_script.value.busy && !exporting &&
            PermissionsReader.shouldQueryVivoShell() &&
            vivoQueryRunning.compareAndSet(false, true)
        ) {
            vivoQueryJob = viewModelScope.launch {
                try {
                    delay(650)
                    if (_setup.value.running || _script.value.busy || exporting || !_permissions.value.shizukuGranted) {
                        return@launch
                    }
                    val res = shell.exec(PermissionsReader.VIVO_QUERY_CMD)
                    if (res.ok && PermissionsReader.updateFromVivoShell(app, res.stdout)) {
                        val latestActive = config.value
                        _permissions.value = PermissionsReader.read(
                            context = app,
                            settings = settingsRepository.state.value,
                            targetPackages = latestActive.target.packages,
                            assistantRequired = false,
                            nativeAssistantPackages = latestActive.profile.assistantPackages,
                        )
                    }
                } finally {
                    vivoQueryRunning.set(false)
                }
            }
        }
    }

    fun markOnboardingDone() {
        settingsRepository.setOnboardingDone(true)
        settingsRepository.setOnboardingStep(0)
    }

    fun setOnboardingStep(step: Int) {
        if (settingsRepository.state.value.onboardingStep != step) settingsRepository.setOnboardingStep(step)
    }

    /**
     * Lệnh khởi động Engine nội bộ (UID 2000) qua ADB cho máy này — hoàn toàn không cần cài Shizuku.
     */
    val shizukuStartCommand: String
        get() = "adb shell \"${EngineDaemonMain.bootstrapCommand(app)}\""

    fun setAutoMic(value: Boolean) {
        settingsRepository.setAutoMic(value)
        syncRunningScriptIfNeeded()
    }

    fun setLockScreen(value: Boolean) = settingsRepository.setLockScreen(value)

    fun setRedirectEnabled(value: Boolean) {
        if (value) scriptManuallyStopped = false
        settingsRepository.setRedirectEnabled(value)
        if (value) refreshPermissions()
    }

    fun setDedupe(value: Boolean) = settingsRepository.setDedupe(value)

    fun setThemeMode(mode: ThemeMode) = settingsRepository.setThemeMode(mode)

    fun setShellBackend(backend: ShellBackend) {
        settingsRepository.setShellBackend(backend)
        refreshPermissions()
        _message.value = "命令执行工具：${backend.label}。"
    }

    fun setVoiceAction(mode: ActionMode) {
        settingsRepository.setVoiceAction(mode)
        syncRunningScriptIfNeeded(announce = "语音指令：${mode.title}")
    }

    fun setButtonAction(mode: ActionMode) {
        settingsRepository.setButtonAction(mode)
        syncRunningScriptIfNeeded(announce = "实体键：${mode.title}")
    }

    fun setShortcutAction(mode: ActionMode) {
        settingsRepository.setShortcutAction(mode)
        _message.value = "“唤起 AI”快捷方式：${mode.title}。"
    }

    fun setManualAutostart(value: Boolean) {
        settingsRepository.setManualAutostart(value)
        refreshPermissions()
    }

    fun selectProfile(id: String?, announce: Boolean = true) {
        settingsRepository.setProfileOverride(id)
        if (!announce) return
        val name = when (id) {
            null -> "自动识别"
            OemProfile.GENERIC_ID -> "其他厂商"
            else -> catalog.profile(id)?.displayName ?: id
        }
        _message.value = "已切换配置：$name。若更换厂商，请重新运行激活。"
    }

    fun selectTarget(id: String) {
        settingsRepository.setTarget(id)
        syncRunningScriptIfNeeded()
    }

    private fun syncRunningScriptIfNeeded(announce: String? = null) {
        viewModelScope.launch {
            delay(80)
            val content = scriptContent()
            val runningOrAlive = _script.value.running == true || scriptAlive() == true
            if (content != null && runningOrAlive && ShizukuShell.isEngineOrShizukuReady(app)) {
                val install = shell.exec(WatchScript.installCommand(content))
                if (install.ok) {
                    shell.exec(WatchScript.stopCommand())
                    shell.exec(WatchScript.startCommand())
                    Diagnostics.info("script", "已根据新选项自动更新后台脚本。")
                    if (announce != null) {
                        _message.value = "$announce · 已更新后台脚本。"
                    }
                    return@launch
                }
            }
            if (announce != null) {
                _message.value = announce
            }
        }
    }

    fun selectCustomTarget(entry: AppEntry) {
        settingsRepository.setTarget(AssistantTarget.CUSTOM, entry.packageName, entry.label)
        _message.value = "新目标：${entry.label}。此应用不会自动开启麦克风。"
    }

    fun nudgeDismissDelay(deltaMs: Long) {
        val next = (config.value.dismissDelayMs + deltaMs)
            .coerceIn(ConfigResolver.MIN_DISMISS_DELAY, ConfigResolver.MAX_DISMISS_DELAY)
        settingsRepository.setDismissDelay(next)
    }

    fun nudgeMicTimeout(deltaMs: Long) {
        val next = (config.value.micTimeoutMs + deltaMs)
            .coerceIn(ConfigResolver.MIN_MIC_TIMEOUT, ConfigResolver.MAX_MIC_TIMEOUT)
        settingsRepository.setMicTimeout(next)
    }

    fun resetTuning() {
        settingsRepository.setDismissDelay(null)
        settingsRepository.setMicTimeout(null)
        _message.value = "已将延迟和超时恢复为配置默认值。"
    }

    fun loadApps() {
        if (_apps.value != null) return
        viewModelScope.launch {
            _apps.value = withContext(Dispatchers.IO) {
                val pm = app.packageManager
                val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                pm.queryIntentActivities(launcher, PackageManager.MATCH_ALL)
                    .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                    .filter { (pkg, _) -> pkg != app.packageName }
                    .distinctBy { it.first }
                    .map { (pkg, label) -> AppEntry(pkg, label) }
                    .sortedBy { it.label.lowercase() }
            }
        }
    }

    fun startSniffer() {
        refreshPermissions()
        if (!_permissions.value.shizukuGranted && (!_permissions.value.accessibility || !serviceConnected.value)) {
            _message.value = "探测窗口前需要先授予 Shizuku 权限。"
            return
        }
        snifferJob?.cancel()
        Sniffer.start(SNIFF_WINDOW_MS)
        Diagnostics.info("sniff", "开始探测窗口，持续 ${SNIFF_WINDOW_MS / 1000} 秒。")
        snifferJob = viewModelScope.launch {
            if (_permissions.value.shizukuGranted) {
                shell.exec("logcat -b events -c")
                while (isActive && Sniffer.isActive) {
                    delay(800)
                    val res = shell.exec("logcat -b events -d")
                    parseShizukuEventWindows(res.stdout)
                }
            } else {
                delay(SNIFF_WINDOW_MS)
            }
            if (isActive) Sniffer.stop()
            Diagnostics.info("sniff", "探测完成 · ${Sniffer.state.value.candidates.size} 个窗口。")
        }
    }

    private fun parseShizukuEventWindows(stdout: String) {
        val slashRegex = Regex("([a-zA-Z0-9_.]+)/([a-zA-Z0-9_.\$]+)")
        val focusRegex = Regex("Focus entering [^ ]+ ([^ )\\]]+)")
        for (line in stdout.lineSequence()) {
            slashRegex.findAll(line).forEach { m ->
                val pkg = m.groupValues[1]
                val cls = m.groupValues[2].let { if (it.startsWith(".")) pkg + it else it }
                Sniffer.observe(pkg, cls, app.packageName)
            }
            focusRegex.find(line)?.let { m ->
                val token = m.groupValues[1].trim()
                if ('/' !in token && token.isNotBlank() && !token.startsWith("0x")) {
                    val pkg = config.value.profile.assistantPackages.firstOrNull() ?: "event.window"
                    Sniffer.observe(pkg, token, app.packageName)
                }
            }
        }
    }

    fun stopSniffer() {
        snifferJob?.cancel()
        Sniffer.stop()
    }

    fun saveTrigger(candidate: Sniffer.Candidate) {
        settingsRepository.addCustomTrigger(CustomTrigger(candidate.packageName, candidate.className))
        Diagnostics.success("sniff", "保存触发器 ${candidate.packageName}/${candidate.className}")
        _message.value = "已将窗口保存到后台脚本。点击“重新开启脚本”以应用。"
    }

    fun removeTrigger(trigger: CustomTrigger) {
        settingsRepository.removeCustomTrigger(trigger)
    }

    fun setUsageMode(mode: UsageMode, announce: Boolean = true) {
        if (mode == UsageMode.SCRIPT) scriptManuallyStopped = false
        settingsRepository.setUsageMode(mode)
        refreshPermissions()
        if (announce) {
            _message.value = when (mode) {
                UsageMode.ONE_TIME -> "已切换到一次配置——无需无障碍。"
                UsageMode.SCRIPT -> "已切换到后台脚本——请在后台脚本页面开启脚本。"
                UsageMode.FULL -> "已切换到完整模式——需要开启无障碍。"
            }
        }
    }

    fun setHardwareMode(mode: HardwareMode) {
        if (settingsRepository.state.value.hardwareMode != mode) {
            _message.value = if (mode == HardwareMode.LOGCAT) "实体键：模式 B（读取事件日志）。" else "实体键：模式 A（捕获窗口）。"
        }
        settingsRepository.setHardwareMode(mode)
        refreshPermissions()
        LogStatus.permissionChanged()
    }

    /** Cấp READ_LOGS cho chính app bằng shell của Shizuku (pm grant). */
    fun grantReadLogs() {
        refreshPermissions()
        if (_permissions.value.readLogs) {
            LogStatus.permissionChanged()
            _message.value = "已获得 READ_LOGS 权限。"
            return
        }
        if (!_permissions.value.shizukuGranted) {
            _message.value = "需要 Shizuku 才能自动授予。或在电脑上运行：$readLogsCommand"
            return
        }
        viewModelScope.launch {
            val result = shell.exec("pm grant ${app.packageName} android.permission.READ_LOGS")
            refreshPermissions()
            LogStatus.permissionChanged()
            val ok = _permissions.value.readLogs
            Diagnostics.log(
                if (ok) Diagnostics.Level.SUCCESS else Diagnostics.Level.ERROR,
                "logcat",
                if (ok) "已通过 Shizuku 授予 READ_LOGS。" else "pm grant READ_LOGS 出错：${result.output}",
            )
            _message.value = if (ok) {
                "已授予 READ_LOGS。如果 Android 询问日志访问权限，请选择“允许”。"
            } else {
                "无法授予 READ_LOGS：${result.output.ifBlank { "命令返回 ${result.exitCode}" }}"
            }
        }
    }

    fun startLogSniffer() {
        refreshPermissions()
        when {
            !_permissions.value.shizukuGranted && !_permissions.value.readLogs ->
                _message.value = "探测日志前需要授予 Shizuku 权限或 READ_LOGS。"
            else -> {
                logSnifferJob?.cancel()
                LogSniffer.start(SNIFF_WINDOW_MS)
                Diagnostics.info("sniff", "开始探测事件日志，持续 ${SNIFF_WINDOW_MS / 1000} 秒。")
                logSnifferJob = viewModelScope.launch {
                    if (_permissions.value.shizukuGranted) {
                        LogStatus.set(com.aikeybridge.service.LogAccess.SYSTEM)
                        shell.exec("logcat -b main -b system -b events -c")
                        while (isActive && LogSniffer.isActive) {
                            delay(900)
                            val res = shell.exec("logcat -v brief -b main -b system -b events -d -t 300")
                            res.stdout.lineSequence().forEach(LogSniffer::observe)
                        }
                    } else {
                        delay(SNIFF_WINDOW_MS)
                    }
                    if (isActive) LogSniffer.stop()
                }
            }
        }
    }

    fun stopLogSniffer() {
        logSnifferJob?.cancel()
        LogSniffer.stop()
    }

    fun saveLogPattern(line: LogSniffer.Line) {
        settingsRepository.addLogPattern(line.key)
        Diagnostics.success("sniff", "保存日志样本：${line.key}")
        _message.value = "已将日志样本保存到后台脚本。点击“重新开启脚本”以应用。"
    }

    fun removeLogPattern(pattern: String) {
        settingsRepository.removeLogPattern(pattern)
    }

    fun requestShizukuPermission() {
        val backend = settingsRepository.state.value.shellBackend
        val snapshot = _permissions.value
        if (backend == ShellBackend.SHIZUKU) {
            connectOrOpenShizuku()
            return
        }
        if (backend == ShellBackend.BUILTIN) {
            if (snapshot.engineDaemonRunning) {
                _message.value = "内置引擎（UID 2000）已连接并准备就绪！"
            } else {
                connectBuiltInEngine()
            }
            return
        }
        if (snapshot.shizukuBinderAlive && !snapshot.shizukuPermissionGranted) {
            connectOrOpenShizuku()
            return
        }
        if (snapshot.shizukuPermissionGranted || snapshot.engineDaemonRunning) {
            _message.value = when {
                snapshot.shizukuPermissionGranted && snapshot.engineDaemonRunning ->
                    "Shizuku 和内置引擎均已就绪！"
                snapshot.shizukuPermissionGranted ->
                    "Shizuku 已授权并就绪！"
                else ->
                    "内置引擎（UID 2000）已连接并准备就绪！"
            }
            return
        }
        connectBuiltInEngine()
    }

    fun onShizukuPermissionResult(granted: Boolean) {
        refreshPermissions()
        if (granted) {
            viewModelScope.launch {
                if (!EngineBinderProvider.isAlive(app)) {
                    shell.exec(EngineDaemonMain.bootstrapCommand(app))
                }
                if (_script.value.running != true) {
                    ensureWatchScriptStartedQuietly()
                }
                refreshPermissions()
            }
            _message.value = "已授予 Shizuku 权限，准备执行 ${_setup.value.steps.size} 条命令。"
        } else {
            _message.value = "你拒绝了 Shizuku 权限。"
        }
    }

    fun runProvisioning() {
        if (_setup.value.running) return
        scriptManuallyStopped = false
        vivoQueryJob?.cancel()
        val active = config.value
        if (active.provisioning.isEmpty()) {
            settingsRepository.setProvisionedFingerprint(device.fingerprint)
            _message.value = "${active.target.displayName} 不需要任何 shell 命令。"
            return
        }

        viewModelScope.launch {
            _setup.value = SetupUiState.from(active.provisioning, active.restore).copy(running = true)
            if (!_permissions.value.shizukuGranted) {
                val backend = settingsRepository.state.value.shellBackend
                if (backend == ShellBackend.SHIZUKU) {
                    _setup.update { it.copy(running = false) }
                    connectOrOpenShizuku()
                    return@launch
                }
                BuiltInWirelessAdb.connectAndBootstrapDaemon(app)
                refreshPermissions()
                if (!_permissions.value.shizukuGranted) {
                    _setup.update { it.copy(running = false) }
                    _message.value = "无法连接 Engine 或 Shizuku。请使用无线调试的 6 位配对码进行配对，或启动 Shizuku 应用。"
                    return@launch
                }
            }
            shell.exec(EngineDaemonMain.bootstrapCommand(app))
            ensureAppPrivileges(active.target.id)
            Diagnostics.info("setup", "开始执行 ${active.provisioning.size} 条命令 · ${active.flowLabel}。")

            val report = Provisioner(shell, active.provisioning, active.restore).runProvisioning { step, phase, detail ->
                _setup.update { state ->
                    state.copy(
                        steps = state.steps.map { item ->
                            if (item.id == step.id) item.copy(status = phase.toStatus(), message = detail) else item
                        },
                    )
                }
            }

            _setup.update { it.copy(running = false, provisioningReport = report) }
            Diagnostics.log(
                if (report.ok) Diagnostics.Level.SUCCESS else Diagnostics.Level.WARN,
                "setup",
                "结果：${report.passed}/${report.total} 步。",
            )
            if (report.passed > 0) settingsRepository.setProvisionedFingerprint(device.fingerprint)
            if (_script.value.running != true) {
                ensureWatchScriptStartedQuietly()
            }
            refreshPermissions()
            _message.value = if (report.ok) {
                "已验证全部 ${report.total} 步。试着唤起 ${active.profile.assistantName}。"
            } else {
                "还有 ${report.total - report.passed} 步未完成——查看详情。"
            }
        }
    }

    fun restoreDefaults() {
        if (_setup.value.restoring) return
        scriptManuallyStopped = true
        vivoQueryJob?.cancel()
        if (!_permissions.value.shizukuGranted) {
            _message.value = "恢复前需要先授予 Shizuku 权限。"
            return
        }
        val active = config.value

        viewModelScope.launch {
            _setup.update { state ->
                state.copy(
                    restoring = true,
                    restoreReport = null,
                    restoreSteps = state.restoreSteps.map { it.copy(status = StepStatus.PENDING, message = "") },
                )
            }
            Diagnostics.info("restore", "开始恢复默认设置。")

            val report: ProvisionReport =
                Provisioner(shell, active.provisioning, active.restore).runRestore { step, phase, detail ->
                    _setup.update { state ->
                        state.copy(
                            restoreSteps = state.restoreSteps.map { item ->
                                if (item.id == step.id) item.copy(status = phase.toStatus(), message = detail) else item
                            },
                        )
                    }
                }

            _setup.update { it.copy(restoring = false, restoreReport = report) }
            settingsRepository.setRedirectEnabled(false)
            settingsRepository.setProvisionedFingerprint(null)
            refreshPermissions()
            _message.value = if (report.ok) {
                "已恢复。请在助手设置中重新选择 ${active.profile.assistantName}。"
            } else {
                "恢复部分完成——请查看日志中失败的步骤。"
            }
        }
    }

    /** Đọc lại quyền + so fingerprint ROM với lần kích hoạt gần nhất. */
    fun checkRom() {
        runDiagnostics(announce = false)
        settingsRepository.setLastRomCheck(System.currentTimeMillis())
        val saved = settingsRepository.state.value.provisionedFingerprint
        val snapshot = _permissions.value
        _message.value = when {
            saved == null -> "此设备尚未激活过。"
            saved != device.fingerprint -> "ROM 自上次激活后已更新——建议重新运行激活和修复。"
            !snapshot.assistantOk -> "ROM 未变，但默认助手已被重置。请重新运行激活。"
            else -> "ROM 未变，配置仍然保留。"
        }
    }

    fun runDiagnostics(announce: Boolean = true) {
        refreshPermissions()
        val snapshot = _permissions.value
        val active = config.value
        Diagnostics.info(
            "diag",
            "设备：${device.manufacturer} ${device.model} · Android ${device.androidRelease}（API ${device.sdk}）",
        )
        Diagnostics.info(
            "diag",
            "配置：${active.profile.id}${if (active.manualProfile) "（手动选择）" else ""} · 目标 ${active.target.id}",
        )
        Diagnostics.log(
            if (snapshot.accessibility) Diagnostics.Level.SUCCESS else Diagnostics.Level.ERROR,
            "diag",
            "无障碍：${if (snapshot.accessibility) "已开启" else "未开启"}",
        )
        if (active.target.shellKeyevent != null) {
            Diagnostics.info(
                "diag",
                "悬浮层：${when {
                    !snapshot.assistantDefault -> "关闭（Google 尚未设为默认助手）· 使用应用"
                    !snapshot.shizukuGranted -> "关闭（没有 Shizuku）· 使用应用"
                    else -> "开启"
                }}",
            )
        }
        Diagnostics.info(
            "diag",
            "实体键：模式 ${if (settings.value.hardwareMode == HardwareMode.LOGCAT) "B（事件日志）" else "A（窗口）"}" +
                " · READ_LOGS ${if (snapshot.readLogs) "已授予" else "未授予"}",
        )
        Diagnostics.log(
            if (snapshot.nativeAssistantInstalled || active.profile.isGeneric) Diagnostics.Level.INFO else Diagnostics.Level.WARN,
            "diag",
            "原厂助手（${active.profile.assistantName}）：${if (snapshot.nativeAssistantInstalled) "已有" else "未找到安装包"}",
        )
        Diagnostics.log(
            if (snapshot.batteryUnrestricted) Diagnostics.Level.SUCCESS else Diagnostics.Level.WARN,
            "diag",
            "电池：${if (snapshot.batteryUnrestricted) "不受优化限制" else "正在受优化限制"}",
        )
        Diagnostics.log(
            if (snapshot.shizukuGranted) Diagnostics.Level.SUCCESS else Diagnostics.Level.INFO,
            "diag",
            "Shizuku：${when {
                snapshot.shizukuGranted -> "已授权"
                snapshot.shizukuRunning -> "运行中，未授权"
                snapshot.shizukuInstalled -> "已安装，未运行"
                else -> "未安装"
            }}",
        )
        Diagnostics.log(
            if (snapshot.targetInstalled) Diagnostics.Level.SUCCESS else Diagnostics.Level.ERROR,
            "diag",
            "${active.target.displayName}：${if (snapshot.targetInstalled) "已安装" else "未安装"}",
        )
        if (announce) _message.value = "已运行诊断并写入日志。"
    }

    fun exportLogs() {
        if (exporting) return
        exporting = true
        refreshPermissions()
        val snapshot = _permissions.value
        _message.value = if (snapshot.shizukuGranted) {
            "正在通过 Shizuku 收集系统日志…"
        } else {
            "正在打包诊断日志…"
        }
        viewModelScope.launch {
            try {
                val report = if (snapshot.shizukuGranted) {
                    runCatching { collectShellReport() }.getOrNull()
                } else {
                    null
                }
                val file = withContext(Dispatchers.IO) {
                    Diagnostics.export(
                        context = app,
                        device = device,
                        config = config.value,
                        settings = settings.value,
                        permissions = snapshot,
                        shellReport = report,
                    )
                }
                _exportFile.value = file
            } catch (throwable: Throwable) {
                Diagnostics.error("export", "导出错误日志：${throwable.message ?: throwable}")
                _message.value = "无法创建日志文件：${throwable.message ?: throwable.javaClass.simpleName}"
            } finally {
                exporting = false
            }
        }
    }

    /** Trạng thái hệ thống và logcat toàn máy, đọc bằng quyền shell của Shizuku. */
    private suspend fun collectShellReport(): Diagnostics.ShellReport {
        val probe = shell.exec("id")
        if (probe.exitCode == -1) {
            Diagnostics.warn("export", "因 Shizuku 出错，跳过系统日志：${probe.output}")
            return Diagnostics.ShellReport(
                sections = listOf("Shizuku shell" to "无法通过 Shizuku 执行命令：${probe.output}"),
                logcatGz = null,
                logcatText = null,
            )
        }
        val pkg = app.packageName
        val active = config.value
        val commands = buildList {
            add("无障碍" to "settings get secure accessibility_enabled; settings get secure enabled_accessibility_services")
            add("默认助手" to "settings get secure assistant; settings get secure voice_interaction_service; cmd role get-role-holders android.app.role.ASSISTANT")
            add("应用包 $pkg" to "dumpsys package $pkg | grep -E 'versionName|lastUpdateTime|stopped=|enabled=|READ_LOGS|WRITE_SECURE'")
            add("Appops $pkg" to "cmd appops get $pkg")
            add("Whitelist pin" to "dumpsys deviceidle whitelist | grep -iE '$pkg|vivo.agent|copilot|googlequicksearchbox|bard'")
            add("相关进程" to "ps -A -o PID,USER,NAME | grep -iE 'aikeybridge|shizuku|vivo.agent|copilot|bard|googlequicksearch'")
            add(
                "调试" to "echo dev=\$(settings get global development_settings_enabled) " +
                    "adb=\$(settings get global adb_enabled) adb_wifi=\$(settings get global adb_wifi_enabled) " +
                    "adbd=\$(getprop init.svc.adbd)",
            )
            // Tiến trình còn trong nhóm uid_X/pid_Y của adbd sẽ chết khi tắt Gỡ lỗi.
            add(
                "后台脚本 / Shizuku 的 Cgroup" to "ps -A -o PID,ARGS | grep -E '[a]kb-gemini.sh|[s]hizuku_server' | " +
                    "while read pid rest; do echo \"== \$pid \$rest\"; cat /proc/\$pid/cgroup; done; " +
                    "ls -l ${WatchScript.ESCAPE_CGROUPS.split(' ').joinToString(" ") { "$it/cgroup.procs" }}",
            )
            add("Shell & adbd" to "ps -A -o PID,PPID,USER,LABEL,ARGS | grep -E '^ *[0-9]+ +[0-9]+ +shell |[a]dbd'; " +
                "for p in \$(pidof adbd); do echo \"== adbd \$p\"; cat /proc/\$p/cgroup 2>&1; done")
            add("shell 系统" to "id; getenforce; uname -a; toybox --version; echo '-- cgroup của shell service'; cat /proc/self/cgroup")
            add("cgroup 树" to "mount | grep cgroup; ls -ld /sys/fs/cgroup/uid_0 /sys/fs/cgroup/uid_2000 2>&1")
            add("File script" to "ls -l /data/local/tmp; echo '-- ${WatchScript.PATH}'; cat ${WatchScript.PATH}")
            add("dumpsys adb" to "dumpsys adb")
            add("来源 / 屏幕" to "dumpsys power | grep -E 'mWakefulness=|mIsPowered=|mBatteryLevel=|mDeviceIdleMode='")
            add("当前打开的助手窗口" to "dumpsys window windows | grep -iE 'Window\\{.*(copilot|vivo.agent|bard|googlequicksearchbox)'")
            add("Exit-info Shizuku" to "dumpsys activity exit-info moe.shizuku.privileged.api | head -80")
            active.profile.assistantPackages.forEach { native ->
                add("Exit-info $native" to "dumpsys activity exit-info $native | head -60")
            }
            add("Deviceidle whitelist" to "dumpsys deviceidle whitelist")
            active.provisioning.forEach { add("检查：${it.title}" to it.verify) }
            add("dumpsys accessibility" to "dumpsys accessibility")
            add("getprop" to "getprop")
            // Bỏ các khoá định danh (android_id, tên máy, địa chỉ Bluetooth, token, tài khoản).
            listOf("global", "secure", "system").forEach { ns ->
                add("settings $ns" to "settings list $ns | grep -viE '$SETTINGS_PRIVATE'")
            }
        }
        val sections = mutableListOf<Pair<String, String>>()
        for ((title, command) in commands) {
            val result = shell.exec(command)
            sections += title to "$ $command\n${result.output.ifBlank { "（空，退出码 ${result.exitCode}）" }}"
            if (result.exitCode == -1) break
        }
        // Log toàn máy ~2MB vượt giới hạn binder, nên nén gzip + base64 bên shell rồi giải nén ở đây.
        val buffers = "-b main -b system -b crash -b events"
        val gz = shell.exec("logcat -d -v threadtime $buffers | gzip -c | base64 -w 0")
        val logcatGz = if (gz.ok) runCatching { android.util.Base64.decode(gz.stdout.trim(), android.util.Base64.DEFAULT) }.getOrNull()?.takeIf { it.isNotEmpty() } else null
        val logcatText = if (logcatGz == null && gz.exitCode != -1) {
            shell.exec("logcat -d -v threadtime $buffers -t 3000").takeIf { it.ok }?.stdout
        } else {
            null
        }
        return Diagnostics.ShellReport(sections, logcatGz, logcatText)
    }

    fun consumeExport() {
        _exportFile.value = null
    }

    fun clearLogs() {
        Diagnostics.clear()
        _message.value = "已清除本机日志和运行历史。"
    }

    fun showMessage(text: String) {
        _message.value = text
    }

    fun consumeMessage() {
        _message.value = null
    }

    override fun onCleared() {
        EngineBinderProvider.removeListener(engineListener)
        runCatching { Shizuku.removeBinderReceivedListener(binderReceived) }
        runCatching { Shizuku.removeBinderDeadListener(binderDead) }
        Sniffer.stop()
        LogSniffer.stop()
        shell.close()
        super.onCleared()
    }

    private fun StepPhase.toStatus(): StepStatus = when (this) {
        StepPhase.RUNNING -> StepStatus.RUNNING
        StepPhase.OK -> StepStatus.OK
        StepPhase.FAILED -> StepStatus.FAILED
    }

    companion object {
        const val SHIZUKU_REQUEST_CODE = 2311
        const val ALIVE_GRACE_S = 15
        const val SNIFF_WINDOW_MS = 8_000L
        /**
         * KEYCODE_ASSIST, như giữ nút nguồn: lớp phủ Gemini kèm ảnh chụp màn hình nên khoanh tròn để hỏi được.
         * 231 (VOICE_ASSIST) bật Micro ngay nhưng không khoanh được, chạm màn hình là lớp phủ tắt.
         */
        const val GEMINI_ASSIST_KEY = 219

        /** Ước lượng thời gian script gọi trợ lý (không đo được từ trong script). */
        const val SCRIPT_FLOW_MS = 600L

        /** Khoá settings mang định danh người dùng/máy — không đưa vào log xuất. */
        const val SETTINGS_PRIVATE = "android_id|bluetooth_address|bluetooth_name|device_name|token|account|ssid|password|email|phone|imei|serial"
    }
}
