package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.BotSettings
import com.example.model.RiskLevel
import com.example.ui.components.ImperialCard
import com.example.ui.theme.EmeraldGain
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyAbyss
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun StrategyScreen(
    settings: BotSettings,
    onUpdateSettings: ((BotSettings) -> BotSettings) -> Unit,
    modifier: Modifier = Modifier
) {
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
                    text = "استراتيجية اللعب والتحكم",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldBright
                )
            }

            // Risk Profile Selector
            item {
                ImperialCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("مستوى المخاطرة العام", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RiskLevel.entries.forEach { level ->
                                FilterChip(
                                    selected = settings.riskLevel == level,
                                    onClick = { onUpdateSettings { it.copy(riskLevel = level) } },
                                    label = { Text(level.arabicLabel) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("risk_chip_${level.name.lowercase()}"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GoldContainer,
                                        selectedLabelColor = GoldBright
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Feature Switches
            item {
                ImperialCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("تفعيل وحدات اللعبة", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                        StrategySlider(
                            title = "🎯 الهدف (قوة 10)",
                            valueText = com.example.parser.ArabicNumberParser.formatCompactArabic(Math.pow(10.0, settings.targetExp.toDouble())),
                            value = settings.targetExp.toFloat(),
                            range = 7f..45f,
                            testTag = "slider_target"
                        ) { v -> onUpdateSettings { it.copy(targetExp = v.roundToInt()) } }
                        FeatureSwitchRow("وضع الهجوم (أسرع ربح)", "فحص الترقيات والأسواق بأقصى سرعة لتحقيق الهدف", settings.aggressiveMode, "sw_aggressive") { v ->
                            onUpdateSettings { it.copy(aggressiveMode = v) }
                        }
                        FeatureSwitchRow("الضغط التلقائي", "النقر السريع المتكيف مع حماس الضغط", settings.enableTapping, "sw_tapping") { v ->
                            onUpdateSettings { it.copy(enableTapping = v) }
                        }
                        FeatureSwitchRow("الترقيات والمشاريع", "شراء أفضل ترقية حسب زمن الاسترداد", settings.enableUpgrades, "sw_upgrades") { v ->
                            onUpdateSettings { it.copy(enableUpgrades = v) }
                        }
                        FeatureSwitchRow("المهارات الذكية", "النقر الذكي، ضربات الحظ، سمسار VIP", settings.enableSkills, "sw_skills") { v ->
                            onUpdateSettings { it.copy(enableSkills = v) }
                        }
                        FeatureSwitchRow("تداول الذهب والعملات", "شراء عند القاع وحماية الكاش من الضريبة", settings.enableGoldTrading, "sw_gold") { v ->
                            onUpdateSettings { it.copy(enableGoldTrading = v) }
                        }
                        FeatureSwitchRow("البورصة العالمية (الأسهم)", "مراقبة التوقعات وجني الأرباح ووقف الخسارة", settings.enableStockTrading, "sw_stocks") { v ->
                            onUpdateSettings { it.copy(enableStockTrading = v) }
                        }
                        FeatureSwitchRow("المهام اليومية الخمسة", "إكمال المهام وفتح صندوق 5/5 تلقائياً", settings.enableDailyTasks, "sw_daily_tasks") { v ->
                            onUpdateSettings { it.copy(enableDailyTasks = v) }
                        }
                        FeatureSwitchRow("الهدايا وعجلة الحظ", "جمع المكافآت المجانية فقط بدون إعلانات", settings.enableGiftsWheel, "sw_gifts") { v ->
                            onUpdateSettings { it.copy(enableGiftsWheel = v) }
                        }
                        FeatureSwitchRow("المزاد الإمبراطوري", "دخول المزاد فقط إذا أثبت AI جدوى موجبة", settings.enableAuction, "sw_auction") { v ->
                            onUpdateSettings { it.copy(enableAuction = v) }
                        }
                        FeatureSwitchRow("استكشاف البنك والقروض", "دراسة الفائدة قبل أي قرار", settings.enableBankExploration, "sw_bank") { v ->
                            onUpdateSettings { it.copy(enableBankExploration = v) }
                        }
                        FeatureSwitchRow("تبرع الكلانات", "تبرع محدود لإنجاز المهمة اليومية فقط", settings.enableClanDonation, "sw_clan") { v ->
                            onUpdateSettings { it.copy(enableClanDonation = v) }
                        }
                        FeatureSwitchRow("تجارب التعلم الذاتي (A/B)", "اختبار تحسينات صغيرة والاحتفاظ بالأكثر ربحاً", settings.enableSelfLearningExperiments, "sw_experiments") { v ->
                            onUpdateSettings { it.copy(enableSelfLearningExperiments = v) }
                        }
                    }
                }
            }

            // Sliders
            item {
                ImperialCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("المعايير الرقمية (منزلقات)", style = MaterialTheme.typography.titleMedium, color = GoldBright)

                        StrategySlider(
                            title = "سرعة الضغط (ضغطة / ثانية)",
                            valueText = "${String.format("%.1f", settings.tapRatePerSec)} / ث",
                            value = settings.tapRatePerSec,
                            range = 1f..10f,
                            testTag = "slider_tap_rate"
                        ) { v -> onUpdateSettings { it.copy(tapRatePerSec = v) } }

                        StrategySlider(
                            title = "سقف الإنفاق في الساعة",
                            valueText = "${settings.hourlySpendCapPct.roundToInt()}%",
                            value = settings.hourlySpendCapPct,
                            range = 10f..95f,
                            testTag = "slider_hourly_cap"
                        ) { v -> onUpdateSettings { it.copy(hourlySpendCapPct = v) } }

                        StrategySlider(
                            title = "سقف الإنفاق اليومي",
                            valueText = "${settings.dailySpendCapPct.roundToInt()}%",
                            value = settings.dailySpendCapPct,
                            range = 20f..100f,
                            testTag = "slider_daily_cap"
                        ) { v -> onUpdateSettings { it.copy(dailySpendCapPct = v) } }

                        StrategySlider(
                            title = "حد إنفاق المهارات من الكاش",
                            valueText = "${settings.skillMaxSpendPct.roundToInt()}%",
                            value = settings.skillMaxSpendPct,
                            range = 5f..60f,
                            testTag = "slider_skill_pct"
                        ) { v -> onUpdateSettings { it.copy(skillMaxSpendPct = v) } }

                        StrategySlider(
                            title = "جني الأرباح (Take Profit)",
                            valueText = "+${String.format("%.1f", settings.takeProfitPct)}%",
                            value = settings.takeProfitPct,
                            range = 3f..50f,
                            testTag = "slider_take_profit"
                        ) { v -> onUpdateSettings { it.copy(takeProfitPct = v) } }

                        StrategySlider(
                            title = "وقف الخسارة (Stop Loss)",
                            valueText = "-${String.format("%.1f", settings.stopLossPct)}%",
                            value = settings.stopLossPct,
                            range = 2f..30f,
                            testTag = "slider_stop_loss"
                        ) { v -> onUpdateSettings { it.copy(stopLossPct = v) } }

                        StrategySlider(
                            title = "نسبة الهبوط للشراء (Dip Buy)",
                            valueText = "${String.format("%.1f", settings.dipBuyThresholdPct)}%",
                            value = settings.dipBuyThresholdPct,
                            range = 1f..20f,
                            testTag = "slider_dip_buy"
                        ) { v -> onUpdateSettings { it.copy(dipBuyThresholdPct = v) } }

                        StrategySlider(
                            title = "فترة فحص الأسواق",
                            valueText = "${settings.marketCheckIntervalSec} ثانية",
                            value = settings.marketCheckIntervalSec.toFloat(),
                            range = 15f..240f,
                            testTag = "slider_market_interval"
                        ) { v -> onUpdateSettings { it.copy(marketCheckIntervalSec = v.roundToInt()) } }

                        StrategySlider(
                            title = "سقف دخول المزاد اليومي",
                            valueText = "${settings.auctionMaxSpendPct.roundToInt()}%",
                            value = settings.auctionMaxSpendPct,
                            range = 1f..30f,
                            testTag = "slider_auction_cap"
                        ) { v -> onUpdateSettings { it.copy(auctionMaxSpendPct = v) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = NavyAbyss,
                checkedTrackColor = GoldPrimary,
                uncheckedTrackColor = NavyElevated
            )
        )
    }
}

@Composable
private fun StrategySlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(text = valueText, style = MaterialTheme.typography.labelLarge, color = EmeraldGain)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = GoldBright,
                activeTrackColor = GoldPrimary,
                inactiveTrackColor = NavyElevated
            )
        )
    }
}
