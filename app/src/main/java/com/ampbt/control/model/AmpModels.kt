package com.ampbt.control.model

enum class AmpBrand(val label: String, val shortLabel: String) {
    ZK("ZK / Wuzhi Audio", "ZK"),
    GEM("GEM / GEMAUDIO", "GEM"),
    GENERIC("Generic / Other", "อื่นๆ")
}

enum class AmpProtocolProfile(
    val displayName: String,
    val description: String,
    val defaultServiceUuid: String,
    val defaultWriteUuid: String,
    val defaultNotifyUuid: String
) {
    ZK_WUZHI_RCSP(
        displayName = "ZK / Wuzhi (JieLi RCSP)",
        description = "สำหรับ ZK-MT21, ZK-TB21, ZK-AS21, ZK-HT21 (BLE AE00/AE01/AE02)",
        defaultServiceUuid = "0000ae00-0000-1000-8000-00805f9b34fb",
        defaultWriteUuid = "0000ae01-0000-1000-8000-00805f9b34fb",
        defaultNotifyUuid = "0000ae02-0000-1000-8000-00805f9b34fb"
    ),
    GEM_DSP_BLE(
        displayName = "GEM Audio (BLE DSP)",
        description = "สำหรับ GEMAUDIO M60 / 2.1 DSP (รองรับ AE00, FFF0, FFE0)",
        defaultServiceUuid = "0000ae00-0000-1000-8000-00805f9b34fb",
        defaultWriteUuid = "0000ae01-0000-1000-8000-00805f9b34fb",
        defaultNotifyUuid = "0000ae02-0000-1000-8000-00805f9b34fb"
    ),
    SINILINK_UART(
        displayName = "Sinilink / UART BLE",
        description = "สำหรับบอร์ดที่ใช้ Serial over BLE (FFE0/FFE1)",
        defaultServiceUuid = "0000ffe0-0000-1000-8000-00805f9b34fb",
        defaultWriteUuid = "0000ffe1-0000-1000-8000-00805f9b34fb",
        defaultNotifyUuid = "0000ffe1-0000-1000-8000-00805f9b34fb"
    ),
    CLASSIC_SPP(
        displayName = "Bluetooth Classic (SPP)",
        description = "เชื่อมต่อแบบ RFCOMM Serial สำหรับบอร์ดที่ไม่มี BLE",
        defaultServiceUuid = "00001101-0000-1000-8000-00805f9b34fb",
        defaultWriteUuid = "00001101-0000-1000-8000-00805f9b34fb",
        defaultNotifyUuid = "00001101-0000-1000-8000-00805f9b34fb"
    )
}

enum class ConnectionType(val label: String) {
    NONE("ยังไม่เชื่อมต่อ"),
    BLE("BLE (GATT)"),
    CLASSIC_SPP("Classic (SPP)"),
    DEMO("โหมดจำลอง (Demo)")
}

enum class ConnectionStatus(val label: String) {
    DISCONNECTED("ตัดการเชื่อมต่อ"),
    SCANNING("กำลังสแกน..."),
    CONNECTING("กำลังเชื่อมต่อ..."),
    CONNECTED("เชื่อมต่อแล้ว")
}

enum class InputMode(val code: Byte, val label: String) {
    BLUETOOTH(0x00, "Bluetooth"),
    AUX(0x01, "AUX"),
    USB(0x02, "USB"),
    TF_CARD(0x03, "TF Card")
}

data class ScannedAmpDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val isClassic: Boolean = false,
    val detectedBrand: AmpBrand = AmpBrand.GENERIC,
    val advertisedUuids: List<String> = emptyList()
)

data class GattCharInfo(
    val serviceUuid: String,
    val characteristicUuid: String,
    val canRead: Boolean,
    val canWrite: Boolean,
    val canNotify: Boolean,
    val lastValueHex: String = ""
)

data class PacketLogEntry(
    val timestamp: String,
    val direction: String, // "TX", "RX", "SYS"
    val summary: String,
    val rawHex: String = ""
)

data class EqPreset(
    val id: String,
    val name: String,
    val gains: List<Int>, // 10 bands, range -12..+12 dB
    val isCustom: Boolean = false,
    val brandTag: AmpBrand? = null
)

data class AmpParameters(
    val deviceName: String = "-",
    val macAddress: String = "-",
    val brand: AmpBrand = AmpBrand.ZK,
    val protocol: AmpProtocolProfile = AmpProtocolProfile.ZK_WUZHI_RCSP,
    val connectionType: ConnectionType = ConnectionType.NONE,
    val rssiDbm: Int? = null,
    val volume: Int = 65,          // 0..100
    val maxVolume: Int = 100,
    val isMuted: Boolean = false,
    val inputMode: InputMode = InputMode.BLUETOOTH,
    val promptToneEnabled: Boolean = true,
    val batteryPercent: Int? = null,
    val supplyVoltage: Float? = null,
    val temperatureC: Float? = null,
    val firmwareVersion: String = "-",
    val hardwareInfo: String = "-",
    val manufacturerName: String = "-",
    val eqModeName: String = "Flat",
    val eqBands: List<Int> = List(10) { 0 }, // 31Hz..16kHz, -12..+12 dB
    val bassBoost: Int = 0,
    val trebleBoost: Int = 0,
    val subGain: Int = 0
)

object EqConstants {
    val BAND_LABELS = listOf(
        "31Hz", "62Hz", "125Hz", "250Hz", "500Hz",
        "1kHz", "2kHz", "4kHz", "8kHz", "16kHz"
    )

    val BUILTIN_PRESETS = listOf(
        EqPreset("flat", "Flat (มาตรฐาน)", listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)),
        EqPreset("bass", "Bass Boost", listOf(7, 6, 5, 2, 0, 0, 1, 2, 3, 2)),
        EqPreset("rock", "Rock", listOf(5, 4, 2, -1, -2, 0, 2, 4, 5, 5)),
        EqPreset("pop", "Pop", listOf(-1, 1, 3, 4, 3, 1, -1, -1, 1, 2)),
        EqPreset("jazz", "Jazz", listOf(3, 2, 1, 2, -1, -1, 0, 2, 3, 4)),
        EqPreset("vocal", "Vocal (เสียงร้องชัด)", listOf(-2, -1, 0, 2, 4, 5, 4, 2, 0, -1)),
        EqPreset("outdoor", "Outdoor (กลางแจ้ง)", listOf(6, 5, 3, 1, 2, 3, 4, 5, 6, 5))
    )
}
