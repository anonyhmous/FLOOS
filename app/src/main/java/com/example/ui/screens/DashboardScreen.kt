package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BotLogEntity
import com.example.model.BotRuntimeState
import com.example.model.BotSettings
import com.example.model.BotStatus
import com.example.model.LogLevel
import com.example.parser.ArabicNumberParser
import com.example.ui.components.CircularPowerButton
import com.example.ui.components.ImperialCard
import com.example.ui.components.MetricTile
import com.example.ui.components.OnboardingStepRow
import com.example.ui.components.ProfitSparklineChart
import com.example.ui.theme.AiSapphire
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldGain
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DashboardScreen(
    runtime: BotRuntimeState,
    settings: BotSettings,
    hasAnyAiKey: Boolean,
    recentLogs: List<BotLogEntity>,
    onToggleStartStop: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onNavigateToAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    LocalContext.current

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Hero Status & Power Control Card
            item {
                ImperialCard(
                    borderColor = if (runtime.isRunning) GoldPrimary else com.example.ui.theme.NavyBorder
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(NavyCard, NavyElevated, NavyCard)
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when (runtime.status) {
                                        BotStatus.RUNNING -> EmeraldGain.copy(alpha = 0.16f)
                                        BotStatus.DRY_RUN -> AiSapphire.copy(alpha = 0.18f)
                                        BotStatus.PAUSED -> AmberWarn.copy(alpha = 0.18f)
                                        BotStatus.WAITING_FOR_GAME -> GoldContainer
                                        BotStatus.STOPPED -> NavyElevated
                                    }
                                ) {
                                    Text(
                                        text = runtime.status.arabicLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = when (runtime.status) {
                                            BotStatus.RUNNING -> EmeraldGain
                                            BotStatus.DRY_RUN -> AiSapphire
                                            BotStatus.PAUSED -> AmberWarn
                                            else -> GoldBright
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Text(
                                    text = ArabicNumberParser.formatCompactArabic(runtime.currentCash),
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = GoldBright,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = "${runtime.detectedScreen.arabicLabel} • مرحلة ${runtime.stageNumber}/${runtime.stageTotal}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = runtime.lastActionSummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            CircularPowerButton(
                                isRunning = runtime.isRunning,
                                isDryRun = settings.dryRun,
                                onClick = onToggleStartStop
                            )
                        }
                    }
                }
            }

            // 2. Onboarding 3-Step Setup Card (visible until all 3 steps are green, or compact reminder)
            if (!runtime.isAccessibilityConnected || !runtime.hasOverlayPermission || !hasAnyAiKey) {
                item {
                    ImperialCard(borderColor = GoldPrimary.copy(alpha = 0.6f)) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "إعداد التشغيل السريع (3 خطوات)",
                                style = MaterialTheme.typography.titleMedium,
                                color = GoldBright
                            )
                            OnboardingStepRow(
                                stepNumber = 1,
                                title = "تفعيل خدمة إمكانية الوصول",
                                subtitle = "مطلوبة لقراءة شاشات اللعبة وتنفيذ النقرات",
                                completed = runtime.isAccessibilityConnected,
                                buttonText = if (runtime.isAccessibilityConnected) "مفعّلة" else "تفعيل",
                                testTag = "onboarding_accessibility_button",
                                onAction = onOpenAccessibility
                            )
                            OnboardingStepRow(
                                stepNumber = 2,
                                title = "السماح بالظهور فوق التطبيقات",
                                subtitle = "لعرض لوحة التحكم العائمة وزر الإيقاف الفوري",
                                completed = runtime.hasOverlayPermission,
                                buttonText = if (runtime.hasOverlayPermission) "مسموح" else "سماح",
                                testTag = "onboarding_overlay_button",
                                onAction = onOpenOverlay
                            )
                            OnboardingStepRow(
                                stepNumber = 3,
                                title = "إدخال مفتاح الذكاء الاصطناعي",
                                subtitle = "Gemini (مجاني عبر AI Studio) أو Claude",
                                completed = hasAnyAiKey,
                                buttonText = if (hasAnyAiKey) "تعديل" else "إدخال",
                                testTag = "onboarding_ai_key_button",
                                onAction = onNavigateToAi
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        title = "🎯 الهدف",
                        value = runtime.targetProgressPct.toString() + "%",
                        accent = GoldBright,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = "الوقت المتبقي للهدف",
                        value = runtime.targetEtaText.ifBlank { "—" },
                        accent = EmeraldGain,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3. Key Metrics Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            title = "الربح / دقيقة",
                            value = ArabicNumberParser.formatCompactArabic(runtime.profitPerMinute),
                            accent = EmeraldGain,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            title = "ربح الجلسة",
                            value = ArabicNumberParser.formatCompactArabic(runtime.sessionProfit),
                            accent = GoldBright,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            title = "الدخل السلبي",
                            value = ArabicNumberParser.formatRateArabic(runtime.incomePerSec),
                            accent = AiSapphire,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            title = "الاستراتيجية النشطة",
                            value = runtime.activeExperimentArm,
                            accent = if (runtime.cashTaxWarning) CrimsonAlert else TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Profit Sparkline Chart
            item {
                ProfitSparklineChart(points = runtime.profitHistory)
            }

            // 5. Daily Report Card
            item {
                ImperialCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = "التقرير اليومي",
                                tint = GoldPrimary
                            )
                            Text(
                                text = "التقرير اليومي والتعلم",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("إجمالي ربح 24 ساعة:", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Text(
                                ArabicNumberParser.formatCompactArabic(runtime.dailyReport.totalProfit),
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldGain
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("معدل الربح / ساعة:", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Text(
                                ArabicNumberParser.formatCompactArabic(runtime.dailyReport.profitPerHour),
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldBright
                            )
                        }
                        Text(
                            text = "أفضل قرار: ${runtime.dailyReport.bestDecision}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldGain,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "أقل قرار كفاءة: ${runtime.dailyReport.worstDecision}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmberWarn,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 6. Last 5 Events
            item {
                Text(
                    text = "آخر 5 أحداث",
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldBright
                )
            }

            if (recentLogs.isEmpty()) {
                item {
                    ImperialCard {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "لا توجد أحداث مسجلة بعد — اضغط تشغيل لبدء المراقبة",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(recentLogs, key = { it.id }) { log ->
                    CompactLogRow(log)
                }
            }
        }
    }
}

@Composable
fun CompactLogRow(log: BotLogEntity) {
    val level = runCatching { LogLevel.valueOf(log.level) }.getOrDefault(LogLevel.INFO)
    val (icon, tint) = when (level) {
        LogLevel.SUCCESS, LogLevel.TRADE -> Icons.Default.CheckCircle to EmeraldGain
        LogLevel.AI -> Icons.Default.AutoAwesome to AiSapphire
        LogLevel.DRY_RUN -> Icons.Default.Science to GoldBright
        LogLevel.WARN -> Icons.Default.Warning to AmberWarn
        LogLevel.ERROR -> Icons.Default.Error to CrimsonAlert
        LogLevel.INFO -> Icons.Default.Info to TextSecondary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NavyCard)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = level.arabicLabel,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${log.category} • ${log.title}",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = log.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (log.cashDelta != 0.0) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = ArabicNumberParser.formatCompactArabic(log.cashDelta),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (log.cashDelta > 0) EmeraldGain else CrimsonAlert
            )
        }
    }
}
