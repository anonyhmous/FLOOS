package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.ExperimentArmEntity
import com.example.data.local.LessonLearnedEntity
import com.example.model.AiProviderType
import com.example.model.BotRuntimeState
import com.example.model.BotSettings
import com.example.parser.ArabicNumberParser
import com.example.ui.components.ImperialCard
import com.example.ui.components.MetricTile
import com.example.ui.theme.AiSapphire
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldGain
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyAbyss
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiScreen(
    settings: BotSettings,
    runtime: BotRuntimeState,
    maskedGeminiKey: String,
    maskedClaudeKey: String,
    isTesting: Boolean,
    connectionTestStatus: String?,
    lessons: List<LessonLearnedEntity>,
    experimentArms: List<ExperimentArmEntity>,
    onSelectProvider: (AiProviderType) -> Unit,
    onUpdateSettings: ((BotSettings) -> BotSettings) -> Unit,
    onSaveGeminiKey: (String) -> Unit,
    onSaveClaudeKey: (String) -> Unit,
    onTestConnection: () -> Unit,
    onRunReviewNow: () -> Unit,
    onClearMemory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var geminiInput by remember { mutableStateOf("") }
    var claudeInput by remember { mutableStateOf("") }
    var showGemini by remember { mutableStateOf(false) }
    var showClaude by remember { mutableStateOf(false) }
    var confirmClearDialog by remember { mutableStateOf(false) }

    val geminiPresets = listOf("gemini-3.5-flash-lite", "gemini-3.5-flash", "gemini-2.5-flash")
    val claudePresets = listOf("claude-3-5-haiku-latest", "claude-3-7-sonnet-latest")

    if (confirmClearDialog) {
        AlertDialog(
            onDismissRequest = { confirmClearDialog = false },
            title = { Text("مسح الذاكرة المتعلّمة؟") },
            text = { Text("سيتم حذف جميع الشاشات المحفوظة والدروس المستفادة وسجل النتائج.") },
            confirmButton = {
                TextButton(onClick = {
                    onClearMemory()
                    confirmClearDialog = false
                }) { Text("مسح", color = CrimsonAlert) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearDialog = false }) { Text("إلغاء") }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "عقل الذكاء الاصطناعي والتعلم الذاتي",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldBright
                )
            }

            // Provider & Model Selection
            item {
                ImperialCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("مزود الذكاء الاصطناعي", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        AiProviderType.entries.forEach { provider ->
                            FilterChip(
                                selected = settings.aiProvider == provider,
                                onClick = { onSelectProvider(provider) },
                                label = { Text(provider.displayName) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_provider_${provider.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldContainer,
                                    selectedLabelColor = GoldBright
                                )
                            )
                        }

                        if (settings.aiProvider != AiProviderType.OFF) {
                            val currentModel = if (settings.aiProvider == AiProviderType.GEMINI) settings.geminiModel else settings.claudeModel
                            val presets = if (settings.aiProvider == AiProviderType.GEMINI) geminiPresets else claudePresets
                            Text("النموذج المختار", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                presets.forEach { preset ->
                                    FilterChip(
                                        selected = currentModel == preset,
                                        onClick = {
                                            onUpdateSettings {
                                                if (settings.aiProvider == AiProviderType.GEMINI) it.copy(geminiModel = preset)
                                                else it.copy(claudeModel = preset)
                                            }
                                        },
                                        label = { Text(preset) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = currentModel,
                                onValueChange = { txt ->
                                    onUpdateSettings {
                                        if (settings.aiProvider == AiProviderType.GEMINI) it.copy(geminiModel = txt)
                                        else it.copy(claudeModel = txt)
                                    }
                                },
                                label = { Text("اسم النموذج المخصص") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_model_input")
                            )
                        }
                    }
                }
            }

            // Encrypted API Keys
            item {
                ImperialCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("مفاتيح API (مشفّرة عبر Keystore)", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                        Text(
                            text = if (maskedGeminiKey.isNotBlank()) "مفتاح Gemini الحالي: $maskedGeminiKey" else "لم يتم حفظ مفتاح Gemini بعد",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (maskedGeminiKey.isNotBlank()) EmeraldGain else TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = geminiInput,
                                onValueChange = { geminiInput = it },
                                label = { Text("مفتاح Google AI Studio (Gemini)") },
                                singleLine = true,
                                visualTransformation = if (showGemini) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showGemini = !showGemini }) {
                                        Icon(
                                            imageVector = if (showGemini) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = "إظهار أو إخفاء المفتاح"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gemini_key_input")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onSaveGeminiKey(geminiInput)
                                    geminiInput = ""
                                },
                                modifier = Modifier.testTag("save_gemini_key_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = NavyAbyss)
                            ) {
                                Text("حفظ")
                            }
                        }

                        Text(
                            text = if (maskedClaudeKey.isNotBlank()) "مفتاح Claude الحالي: $maskedClaudeKey" else "مفتاح Claude اختياري (احتياطي)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (maskedClaudeKey.isNotBlank()) EmeraldGain else TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = claudeInput,
                                onValueChange = { claudeInput = it },
                                label = { Text("مفتاح Anthropic Claude (اختياري)") },
                                singleLine = true,
                                visualTransformation = if (showClaude) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showClaude = !showClaude }) {
                                        Icon(
                                            imageVector = if (showClaude) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = "إظهار أو إخفاء المفتاح"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("claude_key_input")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onSaveClaudeKey(claudeInput)
                                    claudeInput = ""
                                },
                                modifier = Modifier.testTag("save_claude_key_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = AiSapphire, contentColor = NavyAbyss)
                            ) {
                                Text("حفظ")
                            }
                        }

                        Button(
                            onClick = onTestConnection,
                            enabled = !isTesting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_ai_connection_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldContainer, contentColor = GoldBright)
                        ) {
                            if (isTesting) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = GoldBright)
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(if (isTesting) "جاري الاختبار..." else "اختبار الاتصال")
                        }

                        if (!connectionTestStatus.isNullOrBlank()) {
                            Text(
                                text = connectionTestStatus,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (connectionTestStatus.startsWith("✅")) EmeraldGain else CrimsonAlert
                            )
                        }
                    }
                }
            }

            // Quota & Memory Stats
            item {
                ImperialCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("الحصة والذاكرة الذاتية", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricTile(
                                title = "شاشات متعلّمة",
                                value = "${runtime.learnedScreensCount}",
                                accent = GoldBright,
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                title = "توفير الذاكرة",
                                value = "${runtime.memoryHitRatePct}%",
                                accent = EmeraldGain,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val dayProg = (runtime.aiCallsToday.toFloat() / settings.aiDailyBudget.coerceAtLeast(1)).coerceIn(0f, 1f)
                        Text(
                            text = "استهلاك اليوم: ${runtime.aiCallsToday} / ${settings.aiDailyBudget} استدعاء",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        LinearProgressIndicator(
                            progress = { dayProg },
                            modifier = Modifier.fillMaxWidth(),
                            color = AiSapphire,
                            trackColor = NavyElevated
                        )

                        Text(
                            text = "مراجعة AI الدورية كل ${settings.aiReviewIntervalMinutes} دقيقة",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        Slider(
                            value = settings.aiReviewIntervalMinutes.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(aiReviewIntervalMinutes = v.roundToInt()) } },
                            valueRange = 5f..120f,
                            colors = SliderDefaults.colors(thumbColor = GoldBright, activeTrackColor = GoldPrimary)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onRunReviewNow,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("run_ai_review_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = AiSapphire, contentColor = NavyAbyss)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("مراجعة الآن")
                            }
                            OutlinedButton(
                                onClick = { confirmClearDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("clear_memory_button")
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("مسح الذاكرة", color = CrimsonAlert)
                            }
                        }
                    }
                }
            }

            // Bandit Experiment Arms
            if (experimentArms.isNotEmpty()) {
                item {
                    ImperialCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("نتائج تجارب التعلم (Multi-Armed Bandit)", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                            experimentArms.forEach { arm ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${arm.armName} (${arm.cycles} دورة)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${ArabicNumberParser.formatCompactArabic(arm.avgProfitPerMin)}/د",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = EmeraldGain
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Lessons Learned
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Psychology, contentDescription = null, tint = GoldBright)
                    Text("الدروس المستفادة", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                }
            }

            if (lessons.isEmpty()) {
                item {
                    ImperialCard {
                        Text(
                            text = "ستظهر هنا الدروس الاقتصادية التي يستنتجها البوت تلقائياً أثناء اللعب.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(lessons, key = { it.id }) { lesson ->
                    ImperialCard {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = lesson.category,
                                style = MaterialTheme.typography.labelMedium,
                                color = AiSapphire
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = lesson.lessonText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
