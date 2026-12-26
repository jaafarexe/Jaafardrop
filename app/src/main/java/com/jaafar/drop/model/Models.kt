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
    OBSIDIAN_TITANIUM(
        id = "obsidian_titanium",
        nameAr = "تيتانيوم داكن (S24)",
        nameEn = "Obsidian Titanium",
        isDark = true,
        bgTop = 0xFF070B14,
        bgMid = 0xFF0F172A,
        bgBottom = 0xFF090D18,
        blob1 = 0xFF38BDF8,
        blob2 = 0xFF818CF8,
        blob3 = 0xFF2DD4BF,
        defaultAccent = 0xFF38BDF8,
        secondaryAccent = 0xFFA855F7,
        textPrimary = 0xFFF8FAFC,
        textSecondary = 0xFF94A3B8,
        glassTint = 0xFFFFFFFF,
        borderHighlight = 0xFFFFFFFF
    ),
    PRISM_AURORA(
        id = "prism_aurora",
        nameAr = "شفق الأورورا",
        nameEn = "Prism Aurora",
        isDark = true,
        bgTop = 0xFF0B061D,
        bgMid = 0xFF170B3B,
        bgBottom = 0xFF091229,
        blob1 = 0xFFE879F9,
        blob2 = 0xFF22D3EE,
        blob3 = 0xFF6366F1,
        defaultAccent = 0xFFE879F9,
        secondaryAccent = 0xFF22D3EE,
        textPrimary = 0xFFFAF5FF,
        textSecondary = 0xFFC4B5FD,
        glassTint = 0xFFF5D0FE,
        borderHighlight = 0xFFFFFFFF
    ),
    FROSTED_ICE(
        id = "frosted_ice",
        nameAr = "الجليد الصافي (نهاري)",
        nameEn = "Frosted Ice (Light)",
        isDark = false,
        bgTop = 0xFFE8F4FF,
        bgMid = 0xFFD8EBFF,
        bgBottom = 0xFFF1F5FF,
        blob1 = 0xFF60A5FA,
        blob2 = 0xFF38BDF8,
        blob3 = 0xFFA78BFA,
        defaultAccent = 0xFF0284C7,
        secondaryAccent = 0xFF6366F1,
        textPrimary = 0xFF0F172A,
        textSecondary = 0xFF475569,
        glassTint = 0xFFFFFFFF,
        borderHighlight = 0xFFFFFFFF
    ),
    EMERALD_CYBER(
        id = "emerald_cyber",
        nameAr = "الزمرد السيبراني",
        nameEn = "Emerald Cyber",
        isDark = true,
        bgTop = 0xFF041411,
        bgMid = 0xFF06251F,
        bgBottom = 0xFF05131B,
        blob1 = 0xFF10B981,
        blob2 = 0xFF06B6D4,
        blob3 = 0xFF34D399,
        defaultAccent = 0xFF34D399,
        secondaryAccent = 0xFF22D3EE,
        textPrimary = 0xFFECFDF5,
        textSecondary = 0xFF6EE7B7,
        glassTint = 0xFFD1FAE5,
        borderHighlight = 0xFFA7F3D0
    ),
    SUNSET_ROSE(
        id = "sunset_rose",
        nameAr = "الزجاج الوردي الذهبي",
        nameEn = "Sunset Rose",
        isDark = true,
        bgTop = 0xFF190A14,
        bgMid = 0xFF2A1021,
        bgBottom = 0xFF170B1E,
        blob1 = 0xFFFB7185,
        blob2 = 0xFFF59E0B,
        blob3 = 0xFFC084FC,
        defaultAccent = 0xFFFB7185,
        secondaryAccent = 0xFFFBBF24,
        textPrimary = 0xFFFFF1F2,
        textSecondary = 0xFFFDA4AF,
        glassTint = 0xFFFFE4E6,
        borderHighlight = 0xFFFFF1F2
    ),
    MINIMAL_MONO(
        id = "minimal_mono",
        nameAr = "أحادي بلاتيني",
        nameEn = "Minimal Mono",
        isDark = true,
        bgTop = 0xFF0A0A0C,
        bgMid = 0xFF141418,
        bgBottom = 0xFF08080A,
        blob1 = 0xFFA1A1AA,
        blob2 = 0xFF52525B,
        blob3 = 0xFFD4D4D8,
        defaultAccent = 0xFFF4F4F5,
        secondaryAccent = 0xFFA1A1AA,
        textPrimary = 0xFFFAFAFA,
        textSecondary = 0xFFA1A1AA,
        glassTint = 0xFFFFFFFF,
        borderHighlight = 0xFFFFFFFF
    );

    companion object {
        fun fromId(id: String): GlassThemePreset =
            entries.firstOrNull { it.id == id } ?: OBSIDIAN_TITANIUM
    }
}

data class GlassSettings(
    val preset: GlassThemePreset = GlassThemePreset.OBSIDIAN_TITANIUM,
    val glassOpacity: Float = 0.14f,          // 0.06f .. 0.34f
    val blurIntensity: Float = 24f,           // 0f .. 40f dp
    val specularStrength: Float = 0.55f,      // 0.1f .. 1.0f
    val cornerRadiusDp: Float = 26f,          // 14f .. 36f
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
