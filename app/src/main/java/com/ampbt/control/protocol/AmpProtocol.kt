package com.ampbt.control.protocol

import com.ampbt.control.model.AmpBrand
import com.ampbt.control.model.AmpParameters
import com.ampbt.control.model.AmpProtocolProfile
import com.ampbt.control.model.InputMode
import java.nio.charset.StandardCharsets

/**
 * Protocol encoder/decoder for ZK (Wuzhi Audio / JieLi RCSP), GEM (GEMAUDIO BLE DSP),
 * and Sinilink/Generic UART BLE amplifier boards.
 *
 * Frame reference:
 * - JieLi RCSP: [FE DC BA] [Flag] [OpCode] [LenHi LenLo] [SN] [Payload...] [EF]
 * - Sinilink / UART: [7E] [Len] [Cmd] [Payload...] [Checksum] [EF]
 */
object AmpProtocol {

    private var packetSeq: Int = 1

    private fun nextSeq(): Byte {
        packetSeq = (packetSeq + 1) and 0xFF
        if (packetSeq == 0) packetSeq = 1
        return packetSeq.toByte()
    }

    /** Auto-detect likely amplifier brand from advertised Bluetooth name. */
    fun detectBrand(deviceName: String?): AmpBrand {
        val upper = deviceName?.uppercase().orEmpty()
        return when {
            upper.contains("ZK") || upper.contains("WUZHI") || upper.contains("BT-WUZHI") ||
                upper.contains("MT21") || upper.contains("TB21") || upper.contains("AS21") ||
                upper.contains("HT21") -> AmpBrand.ZK
            upper.contains("GEM") || upper.contains("M60") || upper.contains("M3221") -> AmpBrand.GEM
            else -> AmpBrand.GENERIC
        }
    }

    fun defaultProfileForBrand(brand: AmpBrand): AmpProtocolProfile {
        return when (brand) {
            AmpBrand.ZK -> AmpProtocolProfile.ZK_WUZHI_RCSP
            AmpBrand.GEM -> AmpProtocolProfile.GEM_DSP_BLE
            AmpBrand.GENERIC -> AmpProtocolProfile.ZK_WUZHI_RCSP
        }
    }

    // ---- Command Builders ----

    fun buildQueryParametersPacket(profile: AmpProtocolProfile): ByteArray {
        return when (profile) {
            AmpProtocolProfile.ZK_WUZHI_RCSP,
            AmpProtocolProfile.GEM_DSP_BLE -> {
                // JieLi RCSP: OpCode 0x07 (SYS_INFO_GET), mask 0xFFFFFFFF (all readable params)
                buildRcspFrame(
                    opCode = 0x07,
                    payload = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
                )
            }
            AmpProtocolProfile.SINILINK_UART,
            AmpProtocolProfile.CLASSIC_SPP -> {
                buildUartFrame(cmd = 0x01, payload = byteArrayOf(0x00))
            }
        }
    }

    fun buildSetVolumePacket(profile: AmpProtocolProfile, volumePercent: Int): ByteArray {
        val clamped = volumePercent.coerceIn(0, 100)
        // JieLi typical volume range is 0..31 or 0..100 depending on firmware; send 0..31 mapped for RCSP
        val jlVol = ((clamped * 31) / 100).coerceIn(0, 31).toByte()
        return when (profile) {
            AmpProtocolProfile.ZK_WUZHI_RCSP,
            AmpProtocolProfile.GEM_DSP_BLE -> {
                // RCSP OpCode 0x08 (SYS_INFO_SET), Type 0x01 (Volume)
                buildRcspFrame(
                    opCode = 0x08,
                    payload = byteArrayOf(0x01, 0x01, jlVol)
                )
            }
            AmpProtocolProfile.SINILINK_UART,
            AmpProtocolProfile.CLASSIC_SPP -> {
                buildUartFrame(cmd = 0x02, payload = byteArrayOf(clamped.toByte()))
            }
        }
    }

    fun buildSetEqPacket(
        profile: AmpProtocolProfile,
        presetIndex: Int,
        bands: List<Int>
    ): ByteArray {
        val safeBands = List(10) { idx ->
            (bands.getOrElse(idx) { 0 }).coerceIn(-12, 12).toByte()
        }.toByteArray()

        return when (profile) {
            AmpProtocolProfile.ZK_WUZHI_RCSP,
            AmpProtocolProfile.GEM_DSP_BLE -> {
                // RCSP OpCode 0x08 (SYS_INFO_SET), Type 0x04 (EQ_INFO):
                // [Len=12, Type=0x04, ModeByte, BandCount=10, 10x signed dB]
                val modeByte = (0x80 or (presetIndex and 0x0F)).toByte()
                val payload = byteArrayOf(0x0C, 0x04, modeByte, 0x0A) + safeBands
                buildRcspFrame(opCode = 0x08, payload = payload)
            }
            AmpProtocolProfile.SINILINK_UART,
            AmpProtocolProfile.CLASSIC_SPP -> {
                val payload = byteArrayOf(presetIndex.toByte()) + safeBands
                buildUartFrame(cmd = 0x04, payload = payload)
            }
        }
    }

    fun buildSetInputModePacket(profile: AmpProtocolProfile, mode: InputMode): ByteArray {
        return when (profile) {
            AmpProtocolProfile.ZK_WUZHI_RCSP,
            AmpProtocolProfile.GEM_DSP_BLE -> {
                // RCSP OpCode 0x0C (FUNCTION_SET)
                buildRcspFrame(opCode = 0x0C, payload = byteArrayOf(mode.code))
            }
            AmpProtocolProfile.SINILINK_UART,
            AmpProtocolProfile.CLASSIC_SPP -> {
                buildUartFrame(cmd = 0x05, payload = byteArrayOf(mode.code))
            }
        }
    }

    fun buildRenameBluetoothPacket(profile: AmpProtocolProfile, newName: String): ByteArray {
        val cleanName = newName.trim().take(24)
        val nameBytes = cleanName.toByteArray(StandardCharsets.UTF_8)
        return when (profile) {
            AmpProtocolProfile.ZK_WUZHI_RCSP,
            AmpProtocolProfile.GEM_DSP_BLE -> {
                // RCSP OpCode 0x08 (SYS_INFO_SET) / ADV_SETTINGS: Type 0x02 (BT_NAME)
                val payload = byteArrayOf((nameBytes.size + 1).toByte(), 0x02) + nameBytes
                buildRcspFrame(opCode = 0x08, payload = payload)
            }
            AmpProtocolProfile.SINILINK_UART,
            AmpProtocolProfile.CLASSIC_SPP -> {
                buildUartFrame(cmd = 0x06, payload = nameBytes)
            }
        }
    }

    fun buildPromptTonePacket(profile: AmpProtocolProfile, enabled: Boolean): ByteArray {
        val flag: Byte = if (enabled) 0x01 else 0x00
        return when (profile) {
            AmpProtocolProfile.ZK_WUZHI_RCSP,
            AmpProtocolProfile.GEM_DSP_BLE -> {
                // RCSP OpCode 0x08, Type 0x0A (Prompt Tone / Key Sound)
                buildRcspFrame(opCode = 0x08, payload = byteArrayOf(0x02, 0x0A, flag))
            }
            AmpProtocolProfile.SINILINK_UART,
            AmpProtocolProfile.CLASSIC_SPP -> {
                buildUartFrame(cmd = 0x07, payload = byteArrayOf(flag))
            }
        }
    }

    // ---- Low-level Framing ----

    private fun buildRcspFrame(opCode: Int, payload: ByteArray): ByteArray {
        val body = byteArrayOf(nextSeq()) + payload
        val lenHi = ((body.size shr 8) and 0xFF).toByte()
        val lenLo = (body.size and 0xFF).toByte()
        return byteArrayOf(
            0xFE.toByte(),
            0xDC.toByte(),
            0xBA.toByte(),
            0xC0.toByte(), // Command + needs response
            opCode.toByte(),
            lenHi,
            lenLo
        ) + body + byteArrayOf(0xEF.toByte())
    }

    private fun buildUartFrame(cmd: Int, payload: ByteArray): ByteArray {
        val len = (payload.size + 1).toByte()
        var checksum = (len.toInt() and 0xFF) + (cmd and 0xFF)
        payload.forEach { checksum += (it.toInt() and 0xFF) }
        val csByte = (checksum and 0xFF).toByte()
        return byteArrayOf(0x7E, len, cmd.toByte()) + payload + byteArrayOf(csByte, 0xEF.toByte())
    }

    // ---- Incoming Packet Parser ----

    fun parseIncomingPacket(
        data: ByteArray,
        current: AmpParameters
    ): Pair<AmpParameters, String> {
        if (data.isEmpty()) return current to "Empty packet"

        // Check JieLi RCSP header: FE DC BA
        if (data.size >= 8 &&
            data[0] == 0xFE.toByte() &&
            data[1] == 0xDC.toByte() &&
            data[2] == 0xBA.toByte()
        ) {
            val opCode = data[4].toInt() and 0xFF
            var updated = current
            val details = mutableListOf<String>()

            // Parse TLV-like payload inside RCSP response (starts around index 8)
            var idx = 8
            while (idx + 2 < data.size - 1) {
                val len = data[idx].toInt() and 0xFF
                if (len <= 0 || idx + 1 + len >= data.size) break
                val type = data[idx + 1].toInt() and 0xFF
                val valStart = idx + 2
                val valLen = len - 1
                when (type) {
                    0x00 -> { // Battery
                        if (valLen >= 1) {
                            val batt = (data[valStart].toInt() and 0xFF).coerceIn(0, 100)
                            updated = updated.copy(batteryPercent = batt)
                            details.add("Battery=$batt%")
                        }
                    }
                    0x01 -> { // Volume
                        if (valLen >= 1) {
                            val rawVol = data[valStart].toInt() and 0xFF
                            val pct = if (rawVol <= 31) (rawVol * 100) / 31 else rawVol.coerceIn(0, 100)
                            updated = updated.copy(volume = pct)
                            details.add("Vol=$pct%")
                        }
                    }
                    0x04 -> { // EQ Bands
                        if (valLen >= 12) {
                            val bands = (0 until 10).map { b ->
                                data[valStart + 2 + b].toInt().coerceIn(-12, 12)
                            }
                            updated = updated.copy(eqBands = bands)
                            details.add("EQ updated")
                        }
                    }
                    0x09 -> { // Input Mode
                        if (valLen >= 1) {
                            val modeByte = data[valStart]
                            val mode = InputMode.entries.firstOrNull { it.code == modeByte }
                            if (mode != null) {
                                updated = updated.copy(inputMode = mode)
                                details.add("Mode=${mode.label}")
                            }
                        }
                    }
                }
                idx += 1 + len
            }
            val summary = if (details.isNotEmpty()) {
                "RCSP Op=0x${opCode.toString(16).uppercase()}: ${details.joinToString(", ")}"
            } else {
                "RCSP Frame Op=0x${opCode.toString(16).uppercase()} (${data.size} bytes)"
            }
            return updated to summary
        }

        // Check Generic UART frame: 7E ... EF
        if (data.size >= 5 && data[0] == 0x7E.toByte() && data.last() == 0xEF.toByte()) {
            val cmd = data[2].toInt() and 0xFF
            var updated = current
            if (cmd == 0x02 && data.size >= 6) {
                val vol = (data[3].toInt() and 0xFF).coerceIn(0, 100)
                updated = updated.copy(volume = vol)
                return updated to "UART Vol=$vol%"
            }
            return updated to "UART Frame Cmd=0x${cmd.toString(16).uppercase()} (${data.size} bytes)"
        }

        // Plain ASCII / Unknown raw packet
        val ascii = data.toString(StandardCharsets.UTF_8).filter { it.code in 32..126 }
        val hint = if (ascii.length >= 3) "ASCII: \"$ascii\"" else "Raw ${data.size} bytes"
        return current to hint
    }

    // ---- Hex Utilities ----

    fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it) }

    fun hexToBytes(hex: String): ByteArray? {
        val cleaned = hex.replace("0x", "", ignoreCase = true)
            .replace(Regex("[^0-9A-Fa-f]"), "")
        if (cleaned.isEmpty() || cleaned.length % 2 != 0) return null
        return ByteArray(cleaned.length / 2) { i ->
            cleaned.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
