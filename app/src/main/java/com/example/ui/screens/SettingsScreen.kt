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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.unit.dp
import com.example.model.BotSettings
import com.example.ui.components.ImperialCard
import com.example.ui.theme.AiSapphire
import com.example.ui.theme.EmeraldGain
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyAbyss
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: BotSettings,
    onUpdateSettings: ((BotSettings) -> BotSettings) -> Unit,
    onAddPackage: (String) -> Unit,
    onRemovePackage: (String) -> Unit,
    onExportSettings: () -> Unit,
    onImportSettings: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var newPackageInput by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonInput by remember { mutableStateOf("") }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("استيراد الإعدادات (JSON)") },
            text = {
                OutlinedTextField(
                    value = importJsonInput,
                    onValueChange = { importJsonInput = it },
                    label = { Text("الصق نص JSON هنا") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onImportSettings(importJsonInput)
                    importJsonInput = ""
                    showImportDialog = false
                }) { Text("استيراد", color = GoldBright) }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("إلغاء") }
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
                    text = "الإعدادات والأمان",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldBright
                )
            }

            // Dry-Run Mode Card (Default ON)
            item {
                ImperialCard(borderColor = if (settings.dryRun) AiSapphire else GoldPrimary) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "وضع المحاكاة (Dry-Run)",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (settings.dryRun) AiSapphire else GoldBright
                            )
                            Text(
                                text = "مفعّل افتراضياً: يقرأ الشاشة ويحسب القرارات ويسجّل ما سيفعله في السجل دون لمس الشاشة فعلياً.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = settings.dryRun,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(dryRun = v) } },
                            modifier = Modifier.testTag("dry_run_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = NavyAbyss,
                                checkedTrackColor = AiSapphire,
                                uncheckedTrackColor = NavyElevated
                            )
                        )
                    }
                }
            }

            // Allowed Packages Editor
            item {
                ImperialCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("حزم المتصفح / WebAPK المسموح بها", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                        Text(
                            text = "لن يتفاعل البوت إلا مع هذه التطبيقات لحماية جهازك.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            settings.allowedPackages.forEach { pkg ->
                                InputChip(
                                    selected = true,
                                    onClick = {},
                                    label = { Text(pkg) },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { onRemovePackage(pkg) },
                                            modifier = Modifier.size(18.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "حذف $pkg", modifier = Modifier.size(14.dp))
                                        }
                                    }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newPackageInput,
                                onValueChange = { newPackageInput = it },
                                label = { Text("إضافة حزمة (مثال: org.chromium.webapk)") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_package_input")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    onAddPackage(newPackageInput)
                                    newPackageInput = ""
                                },
                                modifier = Modifier.testTag("add_package_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "إضافة حزمة", tint = GoldBright)
                            }
                        }
                    }
                }
            }

            // Import / Export Settings
            item {
                ImperialCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("النسخ الاحتياطي للإعدادات", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onExportSettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_settings_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = NavyAbyss)
                            ) {
                                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تصدير (نسخ)")
                            }
                            OutlinedButton(
                                onClick = { showImportDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_settings_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, tint = GoldBright, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("استيراد JSON", color = GoldBright)
                            }
                        }
                    }
                }
            }

            // Hard Safety Rules Summary
            item {
                ImperialCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = EmeraldGain)
                            Text("حواجز الأمان الصلبة (غير قابلة للتجاوز)", style = MaterialTheme.typography.titleMedium, color = EmeraldGain)
                        }
                        Text("• ممنوع شراء الألماس أو الجواهر أو أي مدفوعات حقيقية.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Text("• ممنوع مشاهدة الإعلانات أو فتح الروابط الخارجية أو المتجر.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Text("• ممنوع دعوة الأصدقاء أو مشاركة كارت الثروة أو تسجيل الخروج.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Text("• عزل النصوص داخل اللعبة عن أوامر الذكاء لمنع حقن الأوامر (Prompt Injection).", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }
        }
    }
}
