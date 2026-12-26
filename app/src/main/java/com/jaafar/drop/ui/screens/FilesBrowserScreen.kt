package com.jaafar.drop.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaafar.drop.data.AppStrings
import com.jaafar.drop.data.FileCatalogRepository
import com.jaafar.drop.data.StorageEntry
import com.jaafar.drop.model.FileCategory
import com.jaafar.drop.model.ShareableFile
import com.jaafar.drop.ui.theme.LiquidGlassBadge
import com.jaafar.drop.ui.theme.LiquidGlassButton
import com.jaafar.drop.ui.theme.LiquidGlassCard
import com.jaafar.drop.ui.theme.LocalGlassSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun FilesBrowserScreen(
    strings: AppStrings,
    fileRepo: FileCatalogRepository,
    activeCategory: FileCategory,
    categoryFiles: List<ShareableFile>,
    selectedFiles: List<ShareableFile>,
    loading: Boolean,
    currentStorageDir: File,
    storageEntries: List<StorageEntry>,
    onSelectCategory: (FileCategory) -> Unit,
    onToggleFile: (ShareableFile) -> Unit,
    onBrowseDir: (File) -> Unit,
    onNavigateUpDir: () -> Unit,
    onSystemPickedUris: (List<Uri>) -> Unit,
    onClearSelection: () -> Unit,
    onSendNow: () -> Unit
) {
    val context = LocalContext.current
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val accent = Color(settings.activeAccent)
    val textPrimary = Color(preset.textPrimary)
    val textSecondary = Color(preset.textSecondary)

    var searchQuery by remember { mutableStateOf("") }

    val systemPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onSystemPickedUris(uris)
    }

    val selectedIds = remember(selectedFiles) { selectedFiles.map { it.id }.toSet() }
    val hasAllFilesAccess = remember(activeCategory, currentStorageDir) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else true
    }

    val categories = listOf(
        FileCategory.APPS to strings.tabApps,
        FileCategory.PHOTOS to strings.tabPhotos,
        FileCategory.VIDEOS to strings.tabVideos,
        FileCategory.AUDIO to strings.tabAudio,
        FileCategory.DOCUMENTS to strings.tabDocs,
        FileCategory.STORAGE to strings.tabStorage
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 10.dp)
        ) {
            // Search + System Any-File Picker Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchPlaceholder, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = accent) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                )
                LiquidGlassButton(
                    text = "+",
                    icon = Icons.Rounded.FolderOpen,
                    isPrimary = false,
                    onClick = { systemPicker.launch(arrayOf("*/*")) }
                )
            }

            Spacer(Modifier.height(10.dp))

            // Category Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { (cat, label) ->
                    val active = cat == activeCategory
                    val chipShape = RoundedCornerShape(999.dp)
                    val chipBg = when {
                        active -> accent.copy(alpha = 0.16f)
                        preset.isDark -> Color.White.copy(alpha = 0.08f)
                        else -> Color.White.copy(alpha = 0.78f)
                    }
                    val chipBorder = when {
                        active -> accent
                        preset.isDark -> Color.White.copy(alpha = 0.16f)
                        else -> Color.Black.copy(alpha = 0.08f)
                    }
                    Box(
                        modifier = Modifier
                            .clip(chipShape)
                            .background(chipBg)
                            .border(width = 1.dp, color = chipBorder, shape = chipShape)
                            .clickable { onSelectCategory(cat) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (active) accent else textSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accent)
                }
            } else if (activeCategory == FileCategory.STORAGE) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 155.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!hasAllFilesAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        item {
                            LiquidGlassCard(highlightAccent = Color(0xFFFBBF24)) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = strings.grantAllFilesAccess,
                                        color = textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    LiquidGlassButton(
                                        text = strings.grantPermissions,
                                        accentColor = Color(0xFFFBBF24),
                                        onClick = {
                                            val intent = Intent(
                                                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                                Uri.parse("package:${context.packageName}")
                                            )
                                            runCatching { context.startActivity(intent) }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    item {
                        LiquidGlassCard(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            onClick = onNavigateUpDir
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = accent, modifier = Modifier.size(18.dp))
                                Text(
                                    text = currentStorageDir.absolutePath,
                                    color = textPrimary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                LiquidGlassButton(
                                    text = strings.pickAnyFileSystem,
                                    isPrimary = false,
                                    onClick = { systemPicker.launch(arrayOf("*/*")) }
                                )
                            }
                        }
                    }

                    val filtered = storageEntries.filter {
                        searchQuery.isBlank() || it.file.name.contains(searchQuery, ignoreCase = true)
                    }
                    items(filtered, key = { it.file.absolutePath }) { entry ->
                        if (entry.isDirectory) {
                            LiquidGlassCard(
                                contentPadding = PaddingValues(12.dp),
                                onClick = { onBrowseDir(entry.file) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Folder, null, tint = Color(0xFFFBBF24), modifier = Modifier.size(28.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.file.name, color = textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Text("${entry.itemCount} items", color = textSecondary, fontSize = 11.sp)
                                    }
                                }
                            }
                        } else {
                            val item = remember(entry.file.absolutePath) { fileRepo.fileToShareable(entry.file) }
                            FileSelectableRow(
                                file = item,
                                selected = selectedIds.contains(item.id),
                                fileRepo = fileRepo,
                                accent = accent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                onToggle = { onToggleFile(item) }
                            )
                        }
                    }
                }
            } else {
                val filtered = categoryFiles.filter {
                    searchQuery.isBlank() ||
                        it.name.contains(searchQuery, ignoreCase = true) ||
                        it.subtitle.contains(searchQuery, ignoreCase = true)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 155.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { file ->
                        FileSelectableRow(
                            file = file,
                            selected = selectedIds.contains(file.id),
                            fileRepo = fileRepo,
                            accent = accent,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onToggle = { onToggleFile(file) }
                        )
                    }
                }
            }
        }

        // Floating Send Queue Dock above Bottom Nav
        if (selectedFiles.isNotEmpty()) {
            LiquidGlassCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 92.dp),
                highlightAccent = accent,
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.selectedFilesCount(selectedFiles.size),
                            color = textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        val total = selectedFiles.sumOf { it.sizeBytes }
                        Text(
                            text = FileCatalogRepository.formatSize(total),
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidGlassButton(
                            text = strings.clearSelection,
                            isPrimary = false,
                            onClick = onClearSelection
                        )
                        LiquidGlassButton(
                            text = strings.sendNow,
                            icon = Icons.AutoMirrored.Rounded.Send,
                            isPrimary = true,
                            onClick = onSendNow
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FileSelectableRow(
    file: ShareableFile,
    selected: Boolean,
    fileRepo: FileCatalogRepository,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    onToggle: () -> Unit
) {
    val appIcon by produceState<Bitmap?>(initialValue = null, key1 = file.packageName) {
        value = file.packageName?.let { pkg ->
            withContext(Dispatchers.IO) { fileRepo.loadAppIconBitmap(pkg) }
        }
    }

    LiquidGlassCard(
        cornerRadius = 18.dp,
        highlightAccent = if (selected) accent else null,
        contentPadding = PaddingValues(12.dp),
        onClick = onToggle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (appIcon != null) {
                Image(
                    bitmap = appIcon!!.asImageBitmap(),
                    contentDescription = file.name,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                )
            } else {
                val icon = when (file.category) {
                    FileCategory.APPS -> Icons.Rounded.Android
                    FileCategory.PHOTOS -> Icons.Rounded.Image
                    FileCategory.VIDEOS -> Icons.Rounded.VideoFile
                    FileCategory.AUDIO -> Icons.Rounded.AudioFile
                    FileCategory.DOCUMENTS -> Icons.Rounded.Description
                    FileCategory.STORAGE -> Icons.AutoMirrored.Rounded.InsertDriveFile
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(22.dp))
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    color = textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = FileCatalogRepository.formatSize(file.sizeBytes),
                        color = textSecondary,
                        fontSize = 11.sp
                    )
                    if (file.packageName == "com.jaafar.drop") {
                        LiquidGlassBadge(text = "This App", color = Color(0xFF34D399))
                    }
                }
            }

            if (selected) {
                Icon(Icons.Rounded.CheckCircle, null, tint = accent, modifier = Modifier.size(24.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .border(1.4.dp, textSecondary.copy(alpha = 0.45f), CircleShape)
                )
            }
        }
    }
}
