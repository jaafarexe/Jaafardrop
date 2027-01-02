package com.jaafar.drop.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Widgets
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaafar.drop.data.AppStrings
import com.jaafar.drop.data.CategoryCounts
import com.jaafar.drop.data.DeviceFileOpener
import com.jaafar.drop.data.FileCatalogRepository
import com.jaafar.drop.data.OpenFileOutcome
import com.jaafar.drop.data.RecentFileGroup
import com.jaafar.drop.data.StorageEntry
import com.jaafar.drop.data.StorageStats
import com.jaafar.drop.model.AppLanguage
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
    language: AppLanguage,
    fileRepo: FileCatalogRepository,
    isOverview: Boolean,
    categoryCounts: CategoryCounts,
    storageStats: StorageStats,
    recentGroups: List<RecentFileGroup>,
    activeCategory: FileCategory,
    categoryFiles: List<ShareableFile>,
    selectedFiles: List<ShareableFile>,
    loading: Boolean,
    currentStorageDir: File,
    storageEntries: List<StorageEntry>,
    onOpenCategory: (FileCategory) -> Unit,
    onBackToOverview: () -> Unit,
    onToggleFile: (ShareableFile) -> Unit,
    onBrowseDir: (File) -> Unit,
    onNavigateUpDir: () -> Unit,
    onSystemPickedUris: (List<Uri>) -> Unit,
    onClearSelection: () -> Unit,
    onOpenHistory: () -> Unit,
    onSendNow: () -> Unit
) {
    val context = LocalContext.current
    val isArabic = language == AppLanguage.AR
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val accent = Color(settings.activeAccent)
    val textPrimary = Color(preset.textPrimary)
    val textSecondary = Color(preset.textSecondary)

    var searchQuery by remember { mutableStateOf("") }
    val selectedIds = remember(selectedFiles) { selectedFiles.map { it.id }.toSet() }

    val systemPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onSystemPickedUris(uris)
    }

    val openInApp: (ShareableFile) -> Unit = { file ->
        val path = file.absolutePath
        if (!path.isNullOrBlank() && File(path).exists()) {
            DeviceFileOpener.openOrInstall(context, path, file.mimeType)
                .onSuccess { outcome ->
                    if (outcome == OpenFileOutcome.NEEDS_UNKNOWN_SOURCES_PERMISSION) {
                        Toast.makeText(
                            context,
                            if (isArabic) "اسمح بتثبيت التطبيقات من Jaafardrop ثم اضغط تثبيت"
                            else "Allow unknown app installs, then tap Install again",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                .onFailure { err ->
                    Toast.makeText(
                        context,
                        err.message ?: (if (isArabic) "تعذر فتح الملف" else "Cannot open file"),
                        Toast.LENGTH_SHORT
                    ).show()
                }
        } else {
            val uri = file.toUri()
            if (uri != null) {
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, file.mimeType.ifBlank { "*/*" })
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(Intent.createChooser(intent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.onFailure {
                    Toast.makeText(context, if (isArabic) "تعذر فتح الملف" else "Cannot open file", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val hasAllFilesAccess = remember(isOverview, activeCategory, currentStorageDir) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isOverview) {
            // ---- SCREENSHOT 5 LAYOUT: Luxury Liquid Glass Files Overview ----
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = if (selectedFiles.isNotEmpty()) 170.dp else 112.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header: "Files" + History clock + "+" picker
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.navFiles,
                            color = textPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidGlassCard(
                                modifier = Modifier.size(40.dp),
                                cornerRadius = 999.dp,
                                isFloatingGlass = true,
                                contentPadding = PaddingValues(0.dp),
                                onClick = { systemPicker.launch(arrayOf("*/*")) }
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Add, null, tint = textPrimary, modifier = Modifier.size(21.dp))
                                }
                            }
                            LiquidGlassCard(
                                modifier = Modifier.size(40.dp),
                                cornerRadius = 999.dp,
                                isFloatingGlass = true,
                                contentPadding = PaddingValues(0.dp),
                                onClick = onOpenHistory
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.History, null, tint = accent, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }

                // All Files Access nudge if missing
                if (!hasAllFilesAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    item {
                        LiquidGlassCard(
                            highlightAccent = Color(0xFFFFB020),
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = strings.grantAllFilesAccess,
                                    color = textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                LiquidGlassButton(
                                    text = strings.grantPermissions,
                                    accentColor = Color(0xFFFFB020),
                                    onClick = {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        runCatching { context.startActivity(intent) }
                                    }
                                )
                            }
                        }
                    }
                }

                // 2 x 3 Cohesive Metallic-Jewel Luxury Category Grid Card
                item {
                    LiquidGlassCard(
                        cornerRadius = 28.dp,
                        contentPadding = PaddingValues(vertical = 20.dp, horizontal = 10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                CategoryGridTile(
                                    label = strings.tabVideos,
                                    count = categoryCounts.videos,
                                    icon = Icons.Rounded.VideoLibrary,
                                    gradient = listOf(Color(0xFFE8C476), Color(0xFFA07428)),
                                    iconTint = Color(0xFF171104),
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    onClick = { onOpenCategory(FileCategory.VIDEOS) },
                                    modifier = Modifier.weight(1f)
                                )
                                CategoryGridTile(
                                    label = strings.tabPhotos,
                                    count = categoryCounts.photos,
                                    icon = Icons.Rounded.Image,
                                    gradient = listOf(Color(0xFF62D1A7), Color(0xFF1D7A58)),
                                    iconTint = Color(0xFF061A13),
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    onClick = { onOpenCategory(FileCategory.PHOTOS) },
                                    modifier = Modifier.weight(1f)
                                )
                                CategoryGridTile(
                                    label = strings.tabAudio,
                                    count = categoryCounts.audio,
                                    icon = Icons.Rounded.MusicNote,
                                    gradient = listOf(Color(0xFFE8A4B3), Color(0xFFA0485C)),
                                    iconTint = Color(0xFF21080E),
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    onClick = { onOpenCategory(FileCategory.AUDIO) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth()) {
                                CategoryGridTile(
                                    label = strings.tabApps,
                                    count = categoryCounts.apps,
                                    icon = Icons.Rounded.Widgets,
                                    gradient = listOf(Color(0xFFAADBE8), Color(0xFF3E788E)),
                                    iconTint = Color(0xFF081A22),
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    onClick = { onOpenCategory(FileCategory.APPS) },
                                    modifier = Modifier.weight(1f)
                                )
                                CategoryGridTile(
                                    label = strings.tabDocs,
                                    count = categoryCounts.documents,
                                    icon = Icons.Rounded.Description,
                                    gradient = listOf(Color(0xFFE5AB73), Color(0xFF9A5C28)),
                                    iconTint = Color(0xFF1F1104),
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    onClick = { onOpenCategory(FileCategory.DOCUMENTS) },
                                    modifier = Modifier.weight(1f)
                                )
                                CategoryGridTile(
                                    label = strings.tabZip,
                                    count = categoryCounts.zip,
                                    icon = Icons.Rounded.FolderZip,
                                    gradient = listOf(Color(0xFFDDD4C1), Color(0xFF8C7E66)),
                                    iconTint = Color(0xFF17140E),
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    onClick = { onOpenCategory(FileCategory.ZIP) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Internal Storage Meter Bar Card (Forged Champagne Gold)
                item {
                    val usedFrac = storageStats.usedFraction
                    val barColor = if (usedFrac > 0.88f) listOf(Color(0xFFE57A8C), Color(0xFFB54355))
                    else listOf(Color(0xFFF2D99B), accent, Color(0xFF8C6B30))
                    LiquidGlassCard(
                        cornerRadius = 24.dp,
                        contentPadding = PaddingValues(16.dp),
                        onClick = { onOpenCategory(FileCategory.STORAGE) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFFE8C476).copy(alpha = 0.24f), Color(0xFF1A140B))
                                        )
                                    )
                                    .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.PhoneAndroid, null, tint = accent, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = strings.internalStorage,
                                        color = textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (preset.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(usedFrac.coerceAtLeast(0.03f))
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Brush.horizontalGradient(barColor))
                                    )
                                }
                                Text(
                                    text = "${FileCatalogRepository.formatSize(storageStats.usedBytes)} / ${FileCatalogRepository.formatSize(storageStats.totalBytes)}",
                                    color = textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                // RECENT FILES section header
                item {
                    Text(
                        text = strings.recentFiles,
                        color = textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                if (loading && recentGroups.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = accent)
                        }
                    }
                } else {
                    items(recentGroups, key = { it.id }) { group ->
                        if (group.category == FileCategory.PHOTOS) {
                            RecentPhotosGroupCard(
                                group = group,
                                fileRepo = fileRepo,
                                selectedIds = selectedIds,
                                accent = accent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                onToggleFile = onToggleFile,
                                onOpenFile = openInApp
                            )
                        } else {
                            val file = group.files.first()
                            RecentSingleFileCard(
                                strings = strings,
                                group = group,
                                file = file,
                                fileRepo = fileRepo,
                                selected = selectedIds.contains(file.id),
                                accent = accent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                onToggle = { onToggleFile(file) },
                                onOpen = { openInApp(file) }
                            )
                        }
                    }
                }
            }
        } else {
            // ---- CATEGORY / FULL STORAGE DRILL-DOWN ----
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassCard(
                        modifier = Modifier.size(40.dp),
                        cornerRadius = 999.dp,
                        isFloatingGlass = true,
                        contentPadding = PaddingValues(0.dp),
                        onClick = {
                            if (activeCategory == FileCategory.STORAGE && currentStorageDir != Environment.getExternalStorageDirectory()) {
                                onNavigateUpDir()
                            } else {
                                onBackToOverview()
                            }
                        }
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                    Text(
                        text = when (activeCategory) {
                            FileCategory.VIDEOS -> strings.tabVideos
                            FileCategory.PHOTOS -> strings.tabPhotos
                            FileCategory.AUDIO -> strings.tabAudio
                            FileCategory.APPS -> strings.tabApps
                            FileCategory.DOCUMENTS -> strings.tabDocs
                            FileCategory.ZIP -> strings.tabZip
                            FileCategory.STORAGE -> strings.internalStorage
                        },
                        color = textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassCard(
                        modifier = Modifier.size(40.dp),
                        cornerRadius = 999.dp,
                        isFloatingGlass = true,
                        contentPadding = PaddingValues(0.dp),
                        onClick = { systemPicker.launch(arrayOf("*/*")) }
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, null, tint = accent, modifier = Modifier.size(21.dp))
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchPlaceholder, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = accent) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )

                Spacer(Modifier.height(10.dp))

                if (loading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = accent)
                    }
                } else if (activeCategory == FileCategory.STORAGE) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = if (selectedFiles.isNotEmpty()) 170.dp else 112.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = textSecondary)
                                    }
                                }
                            } else {
                                val item = remember(entry.file.absolutePath) { fileRepo.fileToShareable(entry.file) }
                                FileSelectableRow(
                                    strings = strings,
                                    file = item,
                                    selected = selectedIds.contains(item.id),
                                    fileRepo = fileRepo,
                                    accent = accent,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    onToggle = { onToggleFile(item) },
                                    onOpen = { openInApp(item) }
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
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = if (selectedFiles.isNotEmpty()) 170.dp else 112.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.id }) { file ->
                            FileSelectableRow(
                                strings = strings,
                                file = file,
                                selected = selectedIds.contains(file.id),
                                fileRepo = fileRepo,
                                accent = accent,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                onToggle = { onToggleFile(file) },
                                onOpen = { openInApp(file) }
                            )
                        }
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
                cornerRadius = 24.dp,
                isFloatingGlass = true,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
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
                            fontSize = 14.sp
                        )
                        val total = selectedFiles.sumOf { it.sizeBytes }
                        Text(
                            text = FileCatalogRepository.formatSize(total),
                            color = accent,
                            fontSize = 12.sp,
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
private fun CategoryGridTile(
    label: String,
    count: Int,
    icon: ImageVector,
    gradient: List<Color>,
    iconTint: Color,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = RoundedCornerShape(18.dp),
                    ambientColor = gradient.first().copy(alpha = 0.32f),
                    spotColor = Color.Black.copy(alpha = 0.65f)
                )
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(gradient))
                .border(1.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(27.dp))
        }
        Text(
            text = label,
            color = textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = count.toString(),
            color = textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun RecentPhotosGroupCard(
    group: RecentFileGroup,
    fileRepo: FileCatalogRepository,
    selectedIds: Set<String>,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    onToggleFile: (ShareableFile) -> Unit,
    onOpenFile: (ShareableFile) -> Unit
) {
    val shown = group.files.take(4)
    LiquidGlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF62D1A7), Color(0xFF1D7A58)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Image, null, tint = Color(0xFF061A13), modifier = Modifier.size(16.dp))
                    }
                    Text(group.folderName, color = textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                Text(
                    text = "${group.dateLabel} • ${group.files.size}",
                    color = textSecondary,
                    fontSize = 11.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                shown.forEach { file ->
                    val selected = selectedIds.contains(file.id)
                    val thumb by produceState<Bitmap?>(initialValue = null, key1 = file.id) {
                        value = withContext(Dispatchers.IO) { fileRepo.loadMediaThumbnail(file) }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(
                                width = if (selected) 2.2.dp else 0.7.dp,
                                color = if (selected) accent else accent.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onOpenFile(file) }
                    ) {
                        if (thumb != null) {
                            Image(
                                bitmap = thumb!!.asImageBitmap(),
                                contentDescription = file.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Image, null, tint = textSecondary, modifier = Modifier.size(20.dp))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (selected) accent else Color.Black.copy(alpha = 0.50f))
                                .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                                .clickable { onToggleFile(file) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    null,
                                    tint = com.jaafar.drop.ui.theme.onAccentColor(accent),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                repeat((4 - shown.size).coerceAtLeast(0)) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun RecentSingleFileCard(
    strings: AppStrings,
    group: RecentFileGroup,
    file: ShareableFile,
    fileRepo: FileCatalogRepository,
    selected: Boolean,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    onToggle: () -> Unit,
    onOpen: () -> Unit
) {
    val isApk = DeviceFileOpener.isApkFile(file.name, file.mimeType)
    val badgeColors = when (group.category) {
        FileCategory.VIDEOS -> listOf(Color(0xFFE8C476), Color(0xFFA07428))
        FileCategory.AUDIO -> listOf(Color(0xFFE8A4B3), Color(0xFFA0485C))
        FileCategory.APPS -> listOf(Color(0xFFAADBE8), Color(0xFF3E788E))
        FileCategory.DOCUMENTS -> listOf(Color(0xFFE5AB73), Color(0xFF9A5C28))
        FileCategory.ZIP -> listOf(Color(0xFFDDD4C1), Color(0xFF8C7E66))
        else -> listOf(accent, Color(0xFF8C6B30))
    }
    val thumb by produceState<Bitmap?>(initialValue = null, key1 = file.id) {
        value = withContext(Dispatchers.IO) {
            if (file.packageName != null) fileRepo.loadAppIconBitmap(file.packageName)
            else if (file.category == FileCategory.VIDEOS) fileRepo.loadMediaThumbnail(file)
            else null
        }
    }

    LiquidGlassCard(
        cornerRadius = 22.dp,
        highlightAccent = if (selected) accent else null,
        contentPadding = PaddingValues(14.dp),
        onClick = onToggle
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.linearGradient(badgeColors)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            categoryIcon(group.category),
                            null,
                            tint = Color(0xFF171104),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(group.folderName, color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(group.dateLabel, color = textSecondary, fontSize = 11.sp)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!.asImageBitmap(),
                        contentDescription = file.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(badgeColors)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(categoryIcon(group.category), null, tint = Color(0xFF171104), modifier = Modifier.size(24.dp))
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.name,
                        color = textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = FileCatalogRepository.formatSize(file.sizeBytes),
                        color = textSecondary,
                        fontSize = 12.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isApk) Color(0xFF34D399).copy(alpha = 0.18f) else accent.copy(alpha = 0.16f))
                        .border(
                            0.8.dp,
                            if (isApk) Color(0xFF34D399).copy(alpha = 0.5f) else accent.copy(alpha = 0.45f),
                            RoundedCornerShape(999.dp)
                        )
                        .clickable(onClick = onOpen)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = if (isApk) strings.installApkBtn else strings.openFileBtn,
                        color = if (isApk) Color(0xFF34D399) else accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun FileSelectableRow(
    strings: AppStrings,
    file: ShareableFile,
    selected: Boolean,
    fileRepo: FileCatalogRepository,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    onToggle: () -> Unit,
    onOpen: () -> Unit
) {
    val isApk = DeviceFileOpener.isApkFile(file.name, file.mimeType) && file.packageName == null
    val thumb by produceState<Bitmap?>(initialValue = null, key1 = file.id) {
        value = withContext(Dispatchers.IO) {
            when {
                file.packageName != null -> fileRepo.loadAppIconBitmap(file.packageName)
                file.category == FileCategory.PHOTOS || file.category == FileCategory.VIDEOS -> fileRepo.loadMediaThumbnail(file)
                else -> null
            }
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
            if (thumb != null) {
                Image(
                    bitmap = thumb!!.asImageBitmap(),
                    contentDescription = file.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(categoryIcon(file.category), null, tint = accent, modifier = Modifier.size(22.dp))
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

            if (file.packageName == null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent.copy(alpha = 0.12f))
                        .clickable(onClick = onOpen)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isApk) strings.installApkBtn else strings.openFileBtn,
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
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

private fun categoryIcon(category: FileCategory): ImageVector = when (category) {
    FileCategory.VIDEOS -> Icons.Rounded.VideoLibrary
    FileCategory.PHOTOS -> Icons.Rounded.Image
    FileCategory.AUDIO -> Icons.Rounded.AudioFile
    FileCategory.APPS -> Icons.Rounded.Android
    FileCategory.DOCUMENTS -> Icons.Rounded.Description
    FileCategory.ZIP -> Icons.Rounded.FolderZip
    FileCategory.STORAGE -> Icons.AutoMirrored.Rounded.InsertDriveFile
}
