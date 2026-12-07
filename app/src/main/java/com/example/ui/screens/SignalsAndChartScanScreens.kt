package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.PairSymbol
import com.example.ui.ApexUiState
import com.example.ui.components.BeforeAfterImageSlider
import com.example.ui.components.GlassCard
import com.example.ui.theme.ApexGold
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

@Composable
fun SignalsScreen(
    state: ApexUiState,
    onEvaluatePair: (PairSymbol) -> Unit
) {
    var selectedFilter by remember { mutableStateOf("All") }
    var selectedPair by remember { mutableStateOf(PairSymbol.EUR_USD) }
    val filters = listOf("All", "Approved", "Rejected", "Blocked", "Photo")

    val filteredSignals = remember(state.signals, selectedFilter) {
        when (selectedFilter) {
            "Approved" -> state.signals.filter { it.status == "APPROVED" }
            "Rejected" -> state.signals.filter { it.status == "REJECTED" }
            "Blocked" -> state.signals.filter { it.status == "BLOCKED" || (it.rejectionReason?.contains("Killzone") == true || it.rejectionReason?.contains("News") == true) }
            "Photo" -> state.signals.filter { it.isPhotoSignal }
            else -> state.signals
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                Text("M15 Signal Scanner (Master Flow)", style = MaterialTheme.typography.titleLarge, color = ApexGold)
                Spacer(Modifier.height(6.dp))
                Text("Select pair to evaluate all 9 Agents & 13 strategies against live market rules.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PairSymbol.entries.forEach { pair ->
                        FilterChip(
                            selected = selectedPair == pair,
                            onClick = { selectedPair = pair },
                            label = { Text(pair.display) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ApexGold,
                                selectedLabelColor = ObsidianBg
                            )
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onEvaluatePair(selectedPair) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = ObsidianBg),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("evaluate_signal_button")
                ) {
                    Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Evaluate ${selectedPair.display} Now", fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { f ->
                    FilterChip(
                        selected = selectedFilter == f,
                        onClick = { selectedFilter = f },
                        label = { Text(f) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ApexGold,
                            selectedLabelColor = ObsidianBg
                        )
                    )
                }
            }
        }

        if (filteredSignals.isEmpty()) {
            item {
                GlassCard {
                    Text("No signals in '$selectedFilter'. Tap Evaluate above or run Chart Photo Scan.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
        } else {
            items(filteredSignals, key = { it.id }) { sig ->
                val isApproved = sig.status == "APPROVED"
                val accent = if (isApproved) NeonGreen else CrimsonRed
                GlassCard(borderColor = accent.copy(alpha = 0.5f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${sig.pair} • ${sig.direction} (${sig.source})", style = MaterialTheme.typography.titleMedium, color = accent)
                        Text("${sig.confidence}% | ${sig.score}/13", style = MaterialTheme.typography.labelSmall, color = ApexGold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Entry ${sig.entry} | SL ${sig.sl} | TP1 ${sig.tp1} | TP2 ${sig.tp2} | Net R:R 1:${sig.netRr}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(sig.rejectionReason ?: sig.reason, style = MaterialTheme.typography.bodyMedium, color = accent)
                    Text("${sig.timestampGmt} • Session: ${sig.session} • News: ${sig.newsStatus}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
fun ChartScanScreen(
    state: ApexUiState,
    onSelectPair: (PairSymbol) -> Unit,
    onImageSelected: (Uri) -> Unit,
    onTradePhotoSignal: () -> Unit,
    onSaveToJournal: () -> Unit
) {
    val context = LocalContext.current
    var cameraDenied by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onImageSelected(uri) }
    )

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            if (success) {
                pendingCameraUri?.let(onImageSelected)
            }
        }
    )

    fun launchCameraCapture() {
        val dir = File(context.cacheDir, "scans").apply { mkdirs() }
        val file = File(dir, "chart_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                cameraDenied = false
                launchCameraCapture()
            } else {
                cameraDenied = true
            }
        }
    )

    val scan = state.chartScan
    val photoJournalItems = remember(state.journal) { state.journal.filter { !it.enhancedPhotoPath.isNullOrBlank() } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(borderColor = ApexGold.copy(alpha = 0.5f)) {
                Text("Screen 8 • Chart Photo Analysis (Agent 9)", style = MaterialTheme.typography.titleLarge, color = ApexGold)
                Spacer(Modifier.height(6.dp))
                Text("Photograph any MT5, TradingView, or Exness chart. Auto-crops, de-noises, sharpens & 2x upscales before analysis.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(10.dp))

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PairSymbol.entries.forEach { pair ->
                        FilterChip(
                            selected = scan.selectedPair == pair,
                            onClick = { onSelectPair(pair) },
                            label = { Text(pair.display) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ApexGold, selectedLabelColor = ObsidianBg)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!cameraDenied) {
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                if (granted) launchCameraCapture() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ApexGold, contentColor = ObsidianBg),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("take_photo_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Take Photo", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        border = BorderStroke(1.dp, NeonGreen),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("upload_photo_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload Photo", color = NeonGreen)
                    }
                }
            }
        }

        if (scan.isProcessing) {
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = ApexGold, modifier = Modifier.size(28.dp))
                        Text("Enhancing 2x & running Vision Chart Analysis...", color = TextPrimary)
                    }
                }
            }
        }

        if (!scan.errorMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = CrimsonRed.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, CrimsonRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(scan.errorMessage, modifier = Modifier.padding(14.dp), color = CrimsonRed, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (scan.originalBitmap != null && scan.enhancedBitmap != null) {
            item {
                GlassCard {
                    Text("Before / After Enhancement Slider", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                    Spacer(Modifier.height(8.dp))
                    BeforeAfterImageSlider(original = scan.originalBitmap, enhanced = scan.enhancedBitmap)
                }
            }
        }

        scan.analysis?.let { res ->
            item {
                GlassCard(borderColor = if (res.isOutdated) CrimsonRed else NeonGreen.copy(alpha = 0.6f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("CHART PHOTO ANALYSIS - ${res.pair} ${res.timeframe}", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                        Text(res.engine.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Confidence: ${res.confidence}% | Score: ${res.score}/13 | Trend: ${res.trend}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("Pattern: ${res.pattern}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(Modifier.height(6.dp))
                    if (!res.priceUnreadable && res.entry != null) {
                        Text(
                            "Suggested: ${res.bias?.name ?: "WAIT"} | Entry: ${res.entry} | SL: ${res.sl} | TP1: ${res.tp1} | TP2: ${res.tp2}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (res.bias?.name == "BUY") NeonGreen else CrimsonRed
                        )
                        Text("Net R:R: 1:${"%.1f".format(res.netRr)} | Reason: ${res.reason}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    } else {
                        Text("Price axis unreadable — structure only (no automated entry price).", style = MaterialTheme.typography.bodyMedium, color = CrimsonRed)
                    }

                    res.warnings.forEach { warn ->
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            color = CrimsonRed.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, CrimsonRed),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(warn, modifier = Modifier.padding(8.dp), style = MaterialTheme.typography.labelSmall, color = CrimsonRed)
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onTradePhotoSignal,
                            enabled = !res.priceUnreadable && res.bias != null,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = ObsidianBg),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("trade_photo_signal_button")
                        ) {
                            Text("Trade Signal", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onSaveToJournal,
                            border = BorderStroke(1.dp, ApexGold),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("save_photo_journal_button")
                        ) {
                            Text("Save Journal", color = ApexGold)
                        }
                    }
                }
            }
        }

        if (photoJournalItems.isNotEmpty()) {
            item {
                Text("Photo Scan History (${photoJournalItems.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            items(photoJournalItems.take(6), key = { it.id }) { item ->
                val thumb = remember(item.enhancedPhotoPath) {
                    item.enhancedPhotoPath?.let { path -> BitmapFactory.decodeFile(path) }
                }
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (thumb != null) {
                            Image(
                                bitmap = thumb.asImageBitmap(),
                                contentDescription = "Chart scan thumbnail",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.pair} • ${item.direction} (${item.confidence}%)", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                            Text(item.reasons, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, maxLines = 2)
                            Text(item.timestampGmt, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}
