# Jaafardrop ⚡

**Jaafardrop** is a custom Android file-sharing application (Kotlin + Jetpack Compose) engineered for **Galaxy S24 Ultra** (Android 14–16 / One UI) and Android 8.0+ devices, featuring **5 GHz Wi-Fi Direct**, **Multi-Stream Parallel TCP**, **Liquid Glass UI**, and bridge support for **ShareMe** and **SHAREit WebShare**.

## Key Features

- **5 GHz Ultra-Fast Mode (`WifiP2pConfig.GROUP_OWNER_BAND_5GHZ`)**: Creates a dedicated 5 GHz Wi-Fi Direct group with automatic `AUTO` / `LocalOnlyHotspot` fallback and live telemetry displaying negotiated band (`6 GHz` / `5 GHz` / `2.4 GHz`), frequency (`MHz`), Wi-Fi standard (`Wi-Fi 5/6/7`), and real-time throughput (`MB/s`).
- **Multi-Stream Parallel TCP Engine (`:47777` / `:47778`)**: Transfers files across 1–8 parallel TCP data lanes with `CRC32` chunk verification and zero-stall buffering.
- **Compatibility Bridges**:
  - **Jaafardrop ↔ Jaafardrop**: Full 5 GHz Wi-Fi Direct, NSD (`_jaafardrop._tcp.`), and CameraX/ZXing QR connect.
  - **ShareMe Bridge**: Stable RFC 959 FTP Client & Server (`:2121`) for ShareMe *Share to PC* mode + Experimental MiDrop `:8181` JSON protocol + BLE `0xFCC0` beacon scan.
  - **SHAREit Bridge**: Automated `:2999` WebShare gateway prober, integrated WebView portal downloader, and 1-tap APK beam.
  - **Universal WebShare Portal (`:8088`)**: Transfer with iPhone, PC, or any browser over local Wi-Fi — including offline download of `Jaafardrop.apk` via QR.
- **Share Any File Type**: Installed Apps (`.apk` extractor + self-share), Photos, Videos, Audio, Documents/Archives, System Picker, and Full Internal Storage Explorer.
- **Liquid Glass Theme Studio**: 6 built-in themes (*Obsidian Titanium*, *Prism Aurora*, *Frosted Ice*, *Emerald Cyber*, *Sunset Rose*, *Minimal Mono*) + customizable opacity, blur, specular rim glow, corner radius, accent swatches, and **Arabic (RTL) / English (LTR)** switch.

## Build & Test

```bash
./gradlew testDebugUnitTest assembleDebug
```
