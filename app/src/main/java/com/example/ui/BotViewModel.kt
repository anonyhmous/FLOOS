package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.EmperorApplication
import com.example.data.local.BotLogEntity
import com.example.data.local.ExperimentArmEntity
import com.example.data.local.LessonLearnedEntity
import com.example.model.AiProviderType
import com.example.model.BotRuntimeState
import com.example.model.BotSettings
import com.example.model.RiskLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BotViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as EmperorApplication
    private val settingsRepo = app.settingsRepository
    private val botRepo = app.botRepository
    private val keyStore = app.keyStore
    private val aiRouter = app.aiRouter
    private val selfLearning = app.selfLearningEngine
    private val botEngine = app.botEngine

    val runtimeState: StateFlow<BotRuntimeState> = botEngine.runtimeState

    val settings: StateFlow<BotSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BotSettings()
    )

    val recentFiveLogs: StateFlow<List<BotLogEntity>> = botRepo.recentFiveLogsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allLogs: StateFlow<List<BotLogEntity>> = botRepo.logsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val lessons: StateFlow<List<LessonLearnedEntity>> = botRepo.lessonsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val experimentArms: StateFlow<List<ExperimentArmEntity>> = botRepo.experimentArmsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _maskedGeminiKey = MutableStateFlow(keyStore.getMaskedGeminiKey())
    val maskedGeminiKey: StateFlow<String> = _maskedGeminiKey.asStateFlow()

    private val _maskedClaudeKey = MutableStateFlow(keyStore.getMaskedClaudeKey())
    val maskedClaudeKey: StateFlow<String> = _maskedClaudeKey.asStateFlow()

    private val _hasAnyAiKey = MutableStateFlow(keyStore.hasAnyKey())
    val hasAnyAiKey: StateFlow<Boolean> = _hasAnyAiKey.asStateFlow()

    private val _connectionTestStatus = MutableStateFlow<String?>(null)
    val connectionTestStatus: StateFlow<String?> = _connectionTestStatus.asStateFlow()

    private val _isTestingConnection = MutableStateFlow(false)
    val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    init {
        viewModelScope.launch {
            botRepo.ensureDefaultExperimentArms()
        }
    }

    fun refreshPermissions() {
        botEngine.refreshPermissionsState()
    }

    fun toggleStartStop() {
        botEngine.toggleStartPause()
    }

    fun emergencyStop() {
        botEngine.stop()
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun updateSettings(transform: (BotSettings) -> BotSettings) {
        viewModelScope.launch {
            settingsRepo.updateSettings(transform)
        }
    }

    fun setAiProvider(provider: AiProviderType) {
        updateSettings { it.copy(aiProvider = provider) }
    }

    fun setRiskLevel(level: RiskLevel) {
        updateSettings { it.copy(riskLevel = level) }
    }

    fun saveGeminiKey(rawKey: String) {
        keyStore.saveGeminiKey(rawKey)
        _maskedGeminiKey.value = keyStore.getMaskedGeminiKey()
        _hasAnyAiKey.value = keyStore.hasAnyKey()
        _uiMessage.value = if (rawKey.isBlank()) "تم مسح مفتاح Gemini" else "تم حفظ مفتاح Gemini مشفّراً"
    }

    fun saveClaudeKey(rawKey: String) {
        keyStore.saveClaudeKey(rawKey)
        _maskedClaudeKey.value = keyStore.getMaskedClaudeKey()
        _hasAnyAiKey.value = keyStore.hasAnyKey()
        _uiMessage.value = if (rawKey.isBlank()) "تم مسح مفتاح Claude" else "تم حفظ مفتاح Claude مشفّراً"
    }

    fun testAiConnection() {
        viewModelScope.launch {
            _isTestingConnection.value = true
            _connectionTestStatus.value = null
            val s = settings.value
            val model = when (s.aiProvider) {
                AiProviderType.GEMINI -> s.geminiModel
                AiProviderType.CLAUDE -> s.claudeModel
                AiProviderType.OFF -> ""
            }
            val res = aiRouter.testConnection(s.aiProvider, model)
            _connectionTestStatus.value = res.fold(
                onSuccess = { "✅ $it" },
                onFailure = { "❌ ${it.message ?: "فشل الاختبار"}" }
            )
            _isTestingConnection.value = false
        }
    }

    fun runManualAiReview() {
        viewModelScope.launch {
            _uiMessage.value = "جاري تحليل الأداء واستخلاص الدروس..."
            val lesson = selfLearning.runPeriodicReviewIfDue(settings.value, force = true)
            _uiMessage.value = if (!lesson.isNullOrBlank()) {
                "درس جديد: $lesson"
            } else {
                "تعذرت المراجعة حالياً (تحقق من المفتاح والحصة)"
            }
        }
    }

    fun clearMemory() {
        viewModelScope.launch {
            botRepo.clearAllMemory()
            _uiMessage.value = "تم مسح ذاكرة الشاشات والدروس"
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            botRepo.clearLogs()
            _uiMessage.value = "تم مسح السجل"
        }
    }

    fun copyLogsToClipboard(context: Context, logs: List<BotLogEntity>) {
        val text = logs.joinToString("\n") {
            "[${it.level}] (${it.category}) ${it.title}: ${it.detail}"
        }
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("emperor_bot_logs", text))
        _uiMessage.value = "تم نسخ السجل إلى الحافظة"
    }

    fun shareLogs(context: Context, logs: List<BotLogEntity>) {
        val text = logs.take(120).joinToString("\n") {
            "[${it.level}] (${it.category}) ${it.title}: ${it.detail}"
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "سجل بوت الإمبراطور")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "مشاركة السجل").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun exportSettingsToClipboard(context: Context) {
        viewModelScope.launch {
            val json = settingsRepo.exportSettingsJson()
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("emperor_bot_settings", json))
            _uiMessage.value = "تم نسخ إعدادات البوت (بدون مفاتيح API)"
        }
    }

    fun importSettingsFromJson(json: String) {
        viewModelScope.launch {
            val res = settingsRepo.importSettingsJson(json)
            _uiMessage.value = res.fold(
                onSuccess = { "تم استيراد الإعدادات بنجاح" },
                onFailure = { "صيغة JSON غير صالحة" }
            )
        }
    }

    fun addAllowedPackage(pkg: String) {
        val clean = pkg.trim()
        if (clean.isBlank()) return
        updateSettings { it.copy(allowedPackages = it.allowedPackages + clean) }
        _uiMessage.value = "تمت إضافة الحزمة: $clean"
    }

    fun removeAllowedPackage(pkg: String) {
        updateSettings { it.copy(allowedPackages = it.allowedPackages - pkg) }
    }

    fun clearMessage() {
        _uiMessage.value = null
    }
}
