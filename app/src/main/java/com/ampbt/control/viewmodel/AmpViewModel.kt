package com.ampbt.control.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.ampbt.control.bluetooth.BluetoothAmpManager
import com.ampbt.control.data.PresetRepository
import com.ampbt.control.model.AmpBrand
import com.ampbt.control.model.AmpProtocolProfile
import com.ampbt.control.model.EqConstants
import com.ampbt.control.model.EqPreset
import com.ampbt.control.model.InputMode
import com.ampbt.control.model.ScannedAmpDevice
import com.ampbt.control.protocol.AmpProtocol
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class AmpViewModel(application: Application) : AndroidViewModel(application) {

    val btManager = BluetoothAmpManager(application.applicationContext)
    private val presetRepo = PresetRepository(application.applicationContext)

    val connectionStatus = btManager.connectionStatus
    val scannedDevices = btManager.scannedDevices
    val pairedDevices = btManager.pairedDevices
    val parameters = btManager.parameters
    val gattCharacteristics = btManager.gattCharacteristics
    val activeWriteUuid = btManager.activeWriteUuid
    val activeNotifyUuid = btManager.activeNotifyUuid
    val packetLogs = btManager.packetLogs

    private val _customPresets = MutableStateFlow(presetRepo.loadCustomPresets())
    val customPresets: StateFlow<List<EqPreset>> = _customPresets.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun startScan() {
        btManager.loadPairedClassicDevices()
        btManager.startBleScan()
    }

    fun stopScan() = btManager.stopBleScan()

    fun refreshPairedDevices() = btManager.loadPairedClassicDevices()

    fun connectDevice(device: ScannedAmpDevice) {
        if (device.isClassic) {
            btManager.connectClassicSpp(device)
        } else {
            btManager.connectBle(device)
        }
    }

    fun connectDemo(brand: AmpBrand) {
        btManager.connectDemo(brand)
        showMessage("เชื่อมต่อโหมดจำลอง ${brand.label} แล้ว")
    }

    fun disconnect() = btManager.disconnect()

    fun refreshParameters() {
        btManager.requestParameters()
        showMessage("ส่งคำขอดึงค่าพารามิเตอร์ล่าสุดแล้ว")
    }

    fun updateVolume(vol: Int) = btManager.setVolume(vol)

    fun toggleMute() = btManager.toggleMute()

    fun updateEqBand(index: Int, valueDb: Int) {
        val current = parameters.value.eqBands.toMutableList()
        if (index in current.indices) {
            current[index] = valueDb.coerceIn(-12, 12)
            btManager.setEqBands(current, "Custom", 7)
        }
    }

    fun applyPreset(preset: EqPreset) {
        val idx = EqConstants.BUILTIN_PRESETS.indexOfFirst { it.id == preset.id }
            .let { if (it >= 0) it else 7 }
        btManager.setEqBands(preset.gains, preset.name, idx)
    }

    fun resetEqFlat() {
        applyPreset(EqConstants.BUILTIN_PRESETS.first())
    }

    fun saveCustomPreset(name: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val preset = EqPreset(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            gains = parameters.value.eqBands,
            isCustom = true,
            brandTag = parameters.value.brand
        )
        _customPresets.value = presetRepo.saveCustomPreset(preset)
        showMessage("บันทึก EQ Preset \"$cleanName\" เรียบร้อย")
    }

    fun deleteCustomPreset(id: String) {
        _customPresets.value = presetRepo.deleteCustomPreset(id)
    }

    fun updateInputMode(mode: InputMode) = btManager.setInputMode(mode)

    fun updatePromptTone(enabled: Boolean) = btManager.setPromptTone(enabled)

    fun updateProtocol(profile: AmpProtocolProfile) = btManager.setProtocolProfile(profile)

    fun renameBluetooth(newName: String) {
        val ok = btManager.renameBluetooth(newName)
        if (ok) {
            showMessage("ส่งคำสั่งเปลี่ยนชื่อเป็น \"$newName\" แล้ว (อาจต้องปิด-เปิดแอมป์ใหม่เพื่อให้แสดงชื่อใหม่)")
        } else {
            showMessage("ชื่อต้องมีความยาว 1–24 ตัวอักษร")
        }
    }

    fun sendCustomHex(hexText: String) {
        val bytes = AmpProtocol.hexToBytes(hexText)
        if (bytes == null) {
            showMessage("รูปแบบ Hex ไม่ถูกต้อง (ตัวอย่าง: FE DC BA C0 07 00 01 01 EF)")
            return
        }
        btManager.sendRawPacket(bytes, "Custom Hex")
    }

    fun sendCustomAscii(text: String) {
        if (text.isEmpty()) return
        btManager.sendRawPacket(text.toByteArray(), "Custom ASCII: $text")
    }

    override fun onCleared() {
        super.onCleared()
        btManager.disconnect()
    }
}
