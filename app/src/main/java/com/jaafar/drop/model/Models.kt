package com.jaafar.drop.model

import android.net.Uri

enum class AppLanguage(val code: String, val isRtl: Boolean) {
    AR("ar", true),
    EN("en", false)
}

enum class TransferMode(val id: String) {
    JAAFARDROP("jaafardrop"),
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
    DAMASCUS_GOLD(
        id = "damascus_gold",
        nameAr = "ذهب دمشقي ملكي (الافتراضي)",
        nameEn = "Damascus Gold",
        isDark = true,
        bgTop = 0xFF070604,
        bgMid = 0xFF100C07,
        bgBottom = 0xFF050403,
        blob1 = 0xFFD4A24C,
        blob2 = 0xFF8C6B30,
        blob3 = 0xFF4A3514,
        defaultAccent = 0xFFE3BE72,
        secondaryAccent = 0xFFC4943E,
        textPrimary = 0xFFFAF5EA,
        textSecondary = 0xFFB8A686,
        glassTint = 0xFF19130B,
        borderHighlight = 0xFFE8C476
    ),
    OUD_AMBER(
        id = "oud_amber",
        nameAr = "عود عنبري",
        nameEn = "Oud Amber",
        isDark = true,
        bgTop = 0xFF090604,
        bgMid = 0xFF140D07,
        bgBottom = 0xFF060402,
        blob1 = 0xFFC2783A,
        blob2 = 0xFF7B4A23,
        blob3 = 0xFF472A12,
        defaultAccent = 0xFFDFA065,
        secondaryAccent = 0xFFB9763B,
        textPrimary = 0xFFFCF6EE,
        textSecondary = 0xFFBA9E84,
        glassTint = 0xFF1B120A,
        borderHighlight = 0xFFE8B47E
    ),
    DAMASK_ROSE(
        id = "damask_rose",
        nameAr = "وردة الشام",
        nameEn = "Damask Rose",
        isDark = true,
        bgTop = 0xFF0B0608,
        bgMid = 0xFF160C10,
        bgBottom = 0xFF070405,
        blob1 = 0xFFBE647B,
        blob2 = 0xFF8E5B69,
        blob3 = 0xFF4E2330,
        defaultAccent = 0xFFE5A3B3,
        secondaryAccent = 0xFFC47B8E,
        textPrimary = 0xFFFDF5F7,
        textSecondary = 0xFFC2A0AA,
        glassTint = 0xFF1D1015,
        borderHighlight = 0xFFECB8C5
    ),
    CELESTIAL_NUR(
        id = "celestial_nur",
        nameAr = "نور سماوي",
        nameEn = "Celestial Nur",
        isDark = true,
        bgTop = 0xFF07070A,
        bgMid = 0xFF100F16,
        bgBottom = 0xFF050508,
        blob1 = 0xFFE0BE6E,
        blob2 = 0xFFA6B4CC,
        blob3 = 0xFF3A3548,
        defaultAccent = 0xFFF2D99B,
        secondaryAccent = 0xFFB6C2D9,
        textPrimary = 0xFFFBF9F3,
        textSecondary = 0xFFB6B1A4,
        glassTint = 0xFF17161E,
        borderHighlight = 0xFFF5E1B0
    ),
    EDEN_EMERALD(
        id = "eden_emerald",
        nameAr = "زمرد الفردوس",
        nameEn = "Eden Emerald",
        isDark = true,
        bgTop = 0xFF040A08,
        bgMid = 0xFF081611,
        bgBottom = 0xFF030806,
        blob1 = 0xFF1AA87D,
        blob2 = 0xFF2EB8A6,
        blob3 = 0xFF0D3A2B,
        defaultAccent = 0xFF6EE0BA,
        secondaryAccent = 0xFF39C196,
        textPrimary = 0xFFF2FBF7,
        textSecondary = 0xFF93BBA9,
        glassTint = 0xFF0C1C16,
        borderHighlight = 0xFF8BEAD0
    ),
    OBSIDIAN_TITANIUM(
        id = "obsidian_titanium",
        nameAr = "تيتانيوم أوبسيديان",
        nameEn = "Obsidian Titanium",
        isDark = true,
        bgTop = 0xFF060709,
        bgMid = 0xFF0E1117,
        bgBottom = 0xFF050608,
        blob1 = 0xFF5D8AA0,
        blob2 = 0xFF7B8594,
        blob3 = 0xFF222938,
        defaultAccent = 0xFF8FD8E8,
        secondaryAccent = 0xFFA8B3C2,
        textPrimary = 0xFFF5F8FA,
        textSecondary = 0xFF97A4B5,
        glassTint = 0xFF141820,
        borderHighlight = 0xFFB3E3EE
    ),
    SAPPHIRE_NIGHT(
        id = "sapphire_night",
        nameAr = "ياقوت الأطلسي",
        nameEn = "Sapphire Night",
        isDark = true,
        bgTop = 0xFF050811,
        bgMid = 0xFF0B1224,
        bgBottom = 0xFF04060D,
        blob1 = 0xFF3A73C9,
        blob2 = 0xFF5A65B8,
        blob3 = 0xFF1B2B57,
        defaultAccent = 0xFF7AB2F7,
        secondaryAccent = 0xFF90A7E8,
        textPrimary = 0xFFF4F7FD,
        textSecondary = 0xFF95A8CC,
        glassTint = 0xFF10182B,
        borderHighlight = 0xFFA4C9FA
    ),
    APPLE_FROST_LIGHT(
        id = "apple_frost_light",
        nameAr = "عاجي دمشقي نهاري",
        nameEn = "Ivory Gold Light",
        isDark = false,
        bgTop = 0xFFFAF7F0,
        bgMid = 0xFFF4EDE0,
        bgBottom = 0xFFFAF7F0,
        blob1 = 0xFFEDD9AE,
        blob2 = 0xFFE6D1AE,
        blob3 = 0xFFF5E8CA,
        defaultAccent = 0xFF7A5612,
        secondaryAccent = 0xFF9E7328,
        textPrimary = 0xFF171104,
        textSecondary = 0xFF6B5B40,
        glassTint = 0xFFFFFFFF,
        borderHighlight = 0xFFD9BC80
    );

    companion object {
        fun fromId(id: String): GlassThemePreset =
            entries.firstOrNull { it.id == id } ?: DAMASCUS_GOLD
    }
}

data class GlassSettings(
    val preset: GlassThemePreset = GlassThemePreset.DAMASCUS_GOLD,
    val glassOpacity: Float = 0.80f,          // Content / Glass translucency balance
    val blurIntensity: Float = 28f,           // 4f .. 40f dp
    val specularStrength: Float = 0.72f,      // 0.1f .. 1.0f
    val cornerRadiusDp: Float = 26f,          // Concentric card radius
    val customAccentArgb: Long? = null,
    val animateBackdrop: Boolean = true,
    val parallelStreams: Int = 4,             // 1 .. 8 parallel TCP streams
    val prefer5GhzBand: Boolean = true,
    val autoBoostBrightnessOnReceive: Boolean = true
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
    VIDEOS,
    PHOTOS,
    AUDIO,
    APPS,
    DOCUMENTS,
    ZIP,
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

enum class SessionRole {
    SEND,
    RECEIVE
}

enum class WebClientTarget {
    PC,
    IOS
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
