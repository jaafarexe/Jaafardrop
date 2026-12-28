package com.jaafar.drop.model

import android.net.Uri

enum class AppLanguage(val code: String, val isRtl: Boolean) {
    AR("ar", true),
    EN("en", false)
}

enum class TransferMode(val id: String) {
    JAAFARDROP("jaafardrop"),
    SHAREME("shareme"),
    SHAREIT("shareit"),
    WEBSHARE("webshare")
}

enum class GlassThemePreset(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val isDark: Boolean,
    val bgTop: Long,
    val bgMid: Long,
    val bgBottom: Long,
    val blob1: Long,
    val blob2: Long,
    val blob3: Long,
    val defaultAccent: Long,
    val secondaryAccent: Long,
    val textPrimary: Long,
    val textSecondary: Long,
    val glassTint: Long,
    val borderHighlight: Long
) {
    APPLE_FROST_LIGHT(
        id = "apple_frost_light",
        nameAr = "أبيض أبل الزجاجي (الافتراضي)",
        nameEn = "Apple Frost Glass",
        isDark = false,
        bgTop = 0xFFF4F7FC,
        bgMid = 0xFFEAF1FB,
        bgBottom = 0xFFF7F9FD,
        blob1 = 0xFFBAE6FD,
        blob2 = 0xFFC7D2FE,
        blob3 = 0xFFE0F2FE,
        defaultAccent = 0xFF007AFF,
        secondaryAccent = 0xFF34AADC,
        textPrimary = 0xFF111318,
        textSecondary = 0xFF64748B,
        glassTint = 0xFFFFFFFF,
        borderHighlight = 0xFFFFFFFF
    ),
    APPLE_SMOKED_DARK(
        id = "apple_smoked_dark",
        nameAr = "أوبسيديان أبل الداكن",
        nameEn = "Apple Smoked Dark",
        isDark = true,
        bgTop = 0xFF0B0D12,
        bgMid = 0xFF121620,
        bgBottom = 0xFF090B10,
        blob1 = 0xFF1D4ED8,
        blob2 = 0xFF0284C7,
        blob3 = 0xFF312E81,
        defaultAccent = 0xFF0A84FF,
        secondaryAccent = 0xFF38BDF8,
        textPrimary = 0xFFF5F7FA,
        textSecondary = 0xFF94A3B8,
        glassTint = 0xFF1C2029,
        borderHighlight = 0xFFFFFFFF
    ),
    OBSIDIAN_TITANIUM(
        id = "obsidian_titanium",
        nameAr = "تيتانيوم S24",
        nameEn = "Titanium S24",
        isDark = true,
        bgTop = 0xFF0E1015,
        bgMid = 0xFF181B22,
        bgBottom = 0xFF0C0E13,
        blob1 = 0xFF475569,
        blob2 = 0xFF0EA5E9,
        blob3 = 0xFF334155,
        defaultAccent = 0xFF38BDF8,
        secondaryAccent = 0xFF94A3B8,
        textPrimary = 0xFFF8FAFC,
        textSecondary = 0xFF94A3B8,
        glassTint = 0xFF20242E,
        borderHighlight = 0xFFFFFFFF
    ),
    PRISM_AURORA(
        id = "prism_aurora",
        nameAr = "شفق سماوي ناعم",
        nameEn = "Soft Aurora",
        isDark = false,
        bgTop = 0xFFF5F3FF,
        bgMid = 0xFFEDE9FE,
        bgBottom = 0xFFF0F9FF,
        blob1 = 0xFFDDD6FE,
        blob2 = 0xFFBAE6FD,
        blob3 = 0xFFFBCFE8,
        defaultAccent = 0xFF5E5CE6,
        secondaryAccent = 0xFF007AFF,
        textPrimary = 0xFF18181B,
        textSecondary = 0xFF52525B,
        glassTint = 0xFFFFFFFF,
        borderHighlight = 0xFFFFFFFF
    ),
    EMERALD_MINT(
        id = "emerald_mint",
        nameAr = "نعناع زجاجي هادئ",
        nameEn = "Emerald Mist",
        isDark = false,
        bgTop = 0xFFF0FDF9,
        bgMid = 0xFFE6FAF3,
        bgBottom = 0xFFF4FBF8,
        blob1 = 0xFFA7F3D0,
        blob2 = 0xFFBAE6FD,
        blob3 = 0xFFD1FAE5,
        defaultAccent = 0xFF059669,
        secondaryAccent = 0xFF0D9488,
        textPrimary = 0xFF0F172A,
        textSecondary = 0xFF475569,
        glassTint = 0xFFFFFFFF,
        borderHighlight = 0xFFFFFFFF
    ),
    MIDNIGHT_AMETHYST(
        id = "midnight_amethyst",
        nameAr = "بنفسجي ليلي فخم",
        nameEn = "Midnight Plum",
        isDark = true,
        bgTop = 0xFF110C18,
        bgMid = 0xFF1B1328,
        bgBottom = 0xFF0D0914,
        blob1 = 0xFF6D28D9,
        blob2 = 0xFF0EA5E9,
        blob3 = 0xFF9333EA,
        defaultAccent = 0xFFBF5AF2,
        secondaryAccent = 0xFF64D2FF,
        textPrimary = 0xFFFAF5FF,
        textSecondary = 0xFFC4B5FD,
        glassTint = 0xFF221A30,
        borderHighlight = 0xFFFFFFFF
    );

    companion object {
        fun fromId(id: String): GlassThemePreset =
            entries.firstOrNull { it.id == id } ?: APPLE_FROST_LIGHT
    }
}

data class GlassSettings(
    val preset: GlassThemePreset = GlassThemePreset.APPLE_FROST_LIGHT,
    val glassOpacity: Float = 0.78f,          // Content / Glass translucency balance
    val blurIntensity: Float = 26f,           // 4f .. 40f dp
    val specularStrength: Float = 0.65f,      // 0.1f .. 1.0f
    val cornerRadiusDp: Float = 24f,          // Concentric card radius
    val customAccentArgb: Long? = null,
    val animateBackdrop: Boolean = true,
    val parallelStreams: Int = 4,             // 1 .. 8 parallel TCP streams
    val prefer5GhzBand: Boolean = true
) {
    val activeAccent: Long get() = customAccentArgb ?: preset.defaultAccent
}

enum class WifiBand {
    BAND_6GHZ,
    BAND_5GHZ,
    BAND_2_4GHZ,
    UNKNOWN
}

data class NetworkTelemetry(
    val isWifiConnected: Boolean = false,
    val ssid: String = "",
    val frequencyMhz: Int = 0,
    val band: WifiBand = WifiBand.UNKNOWN,
    val wifiStandardLabel: String = "—",
    val linkSpeedMbps: Int = 0,
    val maxRxSpeedMbps: Int = 0,
    val maxTxSpeedMbps: Int = 0,
    val localIp: String = "0.0.0.0",
    val gatewayIp: String = "",
    val p2pGroupFrequencyMhz: Int = 0,
    val p2pGroupSsid: String = "",
    val p2pGroupPassphrase: String = "",
    val p2pIsGroupOwner: Boolean = false,
    val is5GhzSupported: Boolean = true,
    val is6GhzSupported: Boolean = false
)

enum class FileCategory {
    APPS,
    PHOTOS,
    VIDEOS,
    AUDIO,
    DOCUMENTS,
    STORAGE
}

data class ShareableFile(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val category: FileCategory,
    val uriString: String? = null,
    val absolutePath: String? = null,
    val packageName: String? = null,
    val subtitle: String = "",
    val lastModified: Long = 0L
) {
    fun toUri(): Uri? = uriString?.let { Uri.parse(it) }
}

data class PeerDevice(
    val id: String,
    val name: String,
    val model: String = "",
    val ipAddress: String = "",
    val port: Int = 47777,
    val p2pDeviceAddress: String = "",
    val source: TransferMode = TransferMode.JAAFARDROP,
    val supports5Ghz: Boolean = true,
    val bandLabel: String = "5 GHz",
    val extraHint: String = ""
)

enum class TransferDirection {
    SENDING,
    RECEIVING
}

enum class TransferStatus {
    IDLE,
    PREPARING,
    CONNECTING,
    TRANSFERRING,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class ActiveTransferState(
    val status: TransferStatus = TransferStatus.IDLE,
    val direction: TransferDirection = TransferDirection.SENDING,
    val mode: TransferMode = TransferMode.JAAFARDROP,
    val peerName: String = "",
    val currentFileName: String = "",
    val completedFiles: Int = 0,
    val totalFiles: Int = 0,
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val currentSpeedMbps: Double = 0.0,     // MB/s
    val peakSpeedMbps: Double = 0.0,        // MB/s
    val activeStreams: Int = 1,
    val speedSamples: List<Float> = emptyList(),
    val statusMessage: String = "",
    val errorMessage: String? = null
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) (bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class TransferHistoryEntry(
    val id: String,
    val timestampMillis: Long,
    val fileName: String,
    val fileCount: Int,
    val totalBytes: Long,
    val averageSpeedMBps: Double,
    val peakSpeedMBps: Double,
    val direction: TransferDirection,
    val mode: TransferMode,
    val peerName: String,
    val bandUsed: String,
    val savedPath: String? = null,
    val success: Boolean = true
)

data class FtpRemoteEntry(
    val name: String,
    val fullPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val rawLine: String = ""
)

enum class SessionRole {
    SEND,
    RECEIVE
}

data class ReceivedFileRecord(
    val id: String,
    val name: String,
    val savedPath: String,
    val sizeBytes: Long,
    val mimeType: String,
    val isApk: Boolean,
    val mode: TransferMode,
    val peerName: String,
    val timestampMillis: Long = System.currentTimeMillis()
)
