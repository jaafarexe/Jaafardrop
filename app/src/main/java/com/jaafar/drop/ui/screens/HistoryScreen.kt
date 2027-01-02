package com.jaafar.drop.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaafar.drop.data.AppStrings
import com.jaafar.drop.data.DeviceFileOpener
import com.jaafar.drop.data.FileCatalogRepository
import com.jaafar.drop.data.OpenFileOutcome
import com.jaafar.drop.model.AppLanguage
import com.jaafar.drop.model.TransferDirection
import com.jaafar.drop.model.TransferHistoryEntry
import com.jaafar.drop.ui.theme.LiquidGlassBadge
import com.jaafar.drop.ui.theme.LiquidGlassButton
import com.jaafar.drop.ui.theme.LiquidGlassCard
import com.jaafar.drop.ui.theme.LocalGlassSettings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    strings: AppStrings,
    language: AppLanguage,
    history: List<TransferHistoryEntry>,
    onBack: () -> Unit,
    onClearHistory: () -> Unit
) {
    val context = LocalContext.current
    val isArabic = language == AppLanguage.AR
    val settings = LocalGlassSettings.current
    val accent = Color(settings.activeAccent)
    val textPrimary = Color(settings.preset.textPrimary)
    val textSecondary = Color(settings.preset.textSecondary)

    val totalTransferred = history.sumOf { it.totalBytes }
    val maxPeakSpeed = history.maxOfOrNull { it.peakSpeedMBps } ?: 0.0
    val dateFmt = SimpleDateFormat("dd MMM • HH:mm", Locale.getDefault())

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassCard(
                        modifier = Modifier.size(40.dp),
                        cornerRadius = 999.dp,
                        isFloatingGlass = true,
                        contentPadding = PaddingValues(0.dp),
                        onClick = onBack
                    ) {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(strings.historyTitle, color = textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(strings.savedToDownloads, color = textSecondary, fontSize = 11.sp)
                    }
                }
                if (history.isNotEmpty()) {
                    LiquidGlassButton(
                        text = strings.clearHistory,
                        icon = Icons.Rounded.DeleteSweep,
                        isPrimary = false,
                        accentColor = Color(0xFFFB7185),
                        onClick = onClearHistory
                    )
                }
            }
        }

        // Analytics KPIs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
                    Column {
                        Text(if (isArabic) "إجمالي النقل" else "Total Data", color = textSecondary, fontSize = 11.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            FileCatalogRepository.formatSize(totalTransferred),
                            color = accent,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                    }
                }
                LiquidGlassCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
                    Column {
                        Text(if (isArabic) "أعلى سرعة" else "Peak Speed", color = textSecondary, fontSize = 11.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            String.format(Locale.US, "%.1f MB/s", maxPeakSpeed),
                            color = Color(0xFF34D399),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }

        if (history.isEmpty()) {
            item {
                LiquidGlassCard {
                    Text(
                        text = strings.historyEmpty,
                        color = textSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            items(history, key = { it.id }) { entry ->
                val isSend = entry.direction == TransferDirection.SENDING
                val savedFile = entry.savedPath?.let { File(it) }?.takeIf { it.exists() }
                val isApk = savedFile != null && DeviceFileOpener.isApkFile(savedFile.name)

                LiquidGlassCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isSend) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                            contentDescription = null,
                            tint = if (isSend) accent else Color(0xFF34D399)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (entry.fileCount > 1) "${entry.fileName} (+${entry.fileCount - 1})" else entry.fileName,
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "${entry.peerName} • ${FileCatalogRepository.formatSize(entry.totalBytes)} • ${dateFmt.format(Date(entry.timestampMillis))}",
                                color = textSecondary,
                                fontSize = 11.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                LiquidGlassBadge(text = entry.mode.name, color = accent)
                                if (entry.bandUsed.isNotBlank()) {
                                    LiquidGlassBadge(text = entry.bandUsed, color = Color(0xFF34D399))
                                }
                                if (entry.averageSpeedMBps > 0.0) {
                                    LiquidGlassBadge(
                                        text = String.format(Locale.US, "%.1f MB/s", entry.averageSpeedMBps),
                                        color = Color(0xFFFBBF24)
                                    )
                                }
                            }
                        }
                        if (savedFile != null) {
                            LiquidGlassButton(
                                text = if (isApk) (if (isArabic) "تثبيت" else "Install") else (if (isArabic) "فتح" else "Open"),
                                icon = if (isApk) Icons.Rounded.Android else Icons.AutoMirrored.Rounded.OpenInNew,
                                isPrimary = isApk,
                                accentColor = if (isApk) Color(0xFF34D399) else accent,
                                onClick = {
                                    val res = DeviceFileOpener.openOrInstall(context, savedFile.absolutePath)
                                    res.onSuccess { out ->
                                        if (out == OpenFileOutcome.NEEDS_UNKNOWN_SOURCES_PERMISSION) {
                                            Toast.makeText(
                                                context,
                                                if (isArabic) "فعّل خيار التثبيت من هذا المصدر ثم اضغط تثبيت" else "Allow app installs, then tap Install",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Cannot open file", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
