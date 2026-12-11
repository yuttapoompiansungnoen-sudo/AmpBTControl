package com.ampbt.control.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import com.ampbt.control.model.AmpBrand
import com.ampbt.control.model.AmpParameters
import com.ampbt.control.model.AmpProtocolProfile
import com.ampbt.control.model.ConnectionStatus
import com.ampbt.control.model.ConnectionType
import com.ampbt.control.model.GattCharInfo
import com.ampbt.control.model.InputMode
import com.ampbt.control.model.PacketLogEntry
import com.ampbt.control.model.ScannedAmpDevice
import com.ampbt.control.protocol.AmpProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class BluetoothAmpManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _scannedDevices = MutableStateFlow<List<ScannedAmpDevice>>(emptyList())
    val scannedDevices: StateFlow<List<ScannedAmpDevice>> = _scannedDevices.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<ScannedAmpDevice>>(emptyList())
    val pairedDevices: StateFlow<List<ScannedAmpDevice>> = _pairedDevices.asStateFlow()

    private val _parameters = MutableStateFlow(AmpParameters())
    val parameters: StateFlow<AmpParameters> = _parameters.asStateFlow()

    private val _gattCharacteristics = MutableStateFlow<List<GattCharInfo>>(emptyList())
    val gattCharacteristics: StateFlow<List<GattCharInfo>> = _gattCharacteristics.asStateFlow()

    private val _activeWriteUuid = MutableStateFlow<String?>(null)
    val activeWriteUuid: StateFlow<String?> = _activeWriteUuid.asStateFlow()

    private val _activeNotifyUuid = MutableStateFlow<String?>(null)
    val activeNotifyUuid: StateFlow<String?> = _activeNotifyUuid.asStateFlow()

    private val _packetLogs = MutableStateFlow<List<PacketLogEntry>>(emptyList())
    val packetLogs: StateFlow<List<PacketLogEntry>> = _packetLogs.asStateFlow()

    private var activeGatt: BluetoothGatt? = null
    private var writeCharacteristic: BluetoothGattCharacteristic? = null
    private var notifyCharacteristic: BluetoothGattCharacteristic? = null

    private var sppSocket: BluetoothSocket? = null
    private var sppInput: InputStream? = null
    private var sppOutput: OutputStream? = null
    private var sppReadJob: Job? = null
    private var scanStopJob: Job? = null

    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    private fun log(direction: String, summary: String, rawHex: String = "") {
        val entry = PacketLogEntry(
            timestamp = timeFormat.format(Date()),
            direction = direction,
            summary = summary,
            rawHex = rawHex
        )
        _packetLogs.update { (listOf(entry) + it).take(200) }
    }

    fun clearLogs() {
        _packetLogs.value = emptyList()
    }

    // ---- Scanning ----

    @SuppressLint("MissingPermission")
    fun loadPairedClassicDevices() {
        val adapter = bluetoothAdapter ?: return
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        _pairedDevices.value = bonded.map { dev ->
            val name = dev.name ?: "Unknown Classic BT"
            ScannedAmpDevice(
                name = name,
                address = dev.address,
                rssi = 0,
                isClassic = true,
                detectedBrand = AmpProtocol.detectBrand(name)
            )
        }.sortedBy { it.detectedBrand.ordinal }
    }

    @SuppressLint("MissingPermission")
    fun startBleScan() {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            log("SYS", "กรุณาเปิด Bluetooth ก่อนสแกน")
            return
        }
        val scanner = adapter.bluetoothLeScanner ?: run {
            log("SYS", "อุปกรณ์นี้ไม่รองรับ BLE Scanner")
            return
        }

        _scannedDevices.value = emptyList()
        _connectionStatus.value = ConnectionStatus.SCANNING
        log("SYS", "เริ่มสแกนอุปกรณ์ BLE (12 วินาที)...")

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(null, settings, bleScanCallback)
        }.onFailure {
            log("SYS", "ไม่สามารถเริ่มสแกน BLE: ${it.message}")
            _connectionStatus.value = ConnectionStatus.DISCONNECTED
            return
        }

        scanStopJob?.cancel()
        scanStopJob = scope.launch {
            delay(12_000)
            stopBleScan()
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBleScan() {
        scanStopJob?.cancel()
        runCatching {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(bleScanCallback)
        }
        if (_connectionStatus.value == ConnectionStatus.SCANNING) {
            _connectionStatus.value = ConnectionStatus.DISCONNECTED
        }
    }

    private val bleScanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = result.scanRecord?.deviceName ?: device.name ?: "Unnamed BLE"
            val uuids = result.scanRecord?.serviceUuids?.map { it.uuid.toString() }.orEmpty()
            val item = ScannedAmpDevice(
                name = name,
                address = device.address,
                rssi = result.rssi,
                isClassic = false,
                detectedBrand = AmpProtocol.detectBrand(name),
                advertisedUuids = uuids
            )
            _scannedDevices.update { list ->
                val filtered = list.filterNot { it.address == item.address }
                (filtered + item).sortedWith(
                    compareBy<ScannedAmpDevice> { it.detectedBrand.ordinal }
                        .thenByDescending { it.rssi }
                )
            }
        }

        override fun onScanFailed(errorCode: Int) {
            log("SYS", "BLE Scan ผิดพลาด (code=$errorCode)")
            _connectionStatus.value = ConnectionStatus.DISCONNECTED
        }
    }

    // ---- Connect BLE ----

    @SuppressLint("MissingPermission")
    fun connectBle(device: ScannedAmpDevice) {
        stopBleScan()
        disconnect()

        val adapter = bluetoothAdapter ?: return
        val btDevice = runCatching { adapter.getRemoteDevice(device.address) }.getOrNull() ?: return

        val profile = AmpProtocol.defaultProfileForBrand(device.detectedBrand)
        _connectionStatus.value = ConnectionStatus.CONNECTING
        _parameters.value = AmpParameters(
            deviceName = device.name,
            macAddress = device.address,
            brand = device.detectedBrand,
            protocol = profile,
            connectionType = ConnectionType.BLE,
            rssiDbm = device.rssi
        )
        log("SYS", "กำลังเชื่อมต่อ BLE ไปยัง ${device.name} (${device.address})")

        activeGatt = btDevice.connectGatt(
            context,
            false,
            gattCallback,
            BluetoothDevice.TRANSPORT_LE
        )
    }

    // ---- Connect Classic SPP ----

    @SuppressLint("MissingPermission")
    fun connectClassicSpp(device: ScannedAmpDevice) {
        stopBleScan()
        disconnect()

        val adapter = bluetoothAdapter ?: return
        val btDevice = runCatching { adapter.getRemoteDevice(device.address) }.getOrNull() ?: return

        _connectionStatus.value = ConnectionStatus.CONNECTING
        _parameters.value = AmpParameters(
            deviceName = device.name,
            macAddress = device.address,
            brand = device.detectedBrand,
            protocol = AmpProtocolProfile.CLASSIC_SPP,
            connectionType = ConnectionType.CLASSIC_SPP
        )
        log("SYS", "กำลังเชื่อมต่อ Classic SPP ไปยัง ${device.name}...")

        scope.launch {
            runCatching {
                adapter.cancelDiscovery()
                val socket = btDevice.createRfcommSocketToServiceRecord(SPP_UUID)
                socket.connect()
                sppSocket = socket
                sppInput = socket.inputStream
                sppOutput = socket.outputStream
                _connectionStatus.value = ConnectionStatus.CONNECTED
                log("SYS", "เชื่อมต่อ Classic SPP สำเร็จ")
                startSppReadLoop()
                requestParameters()
            }.onFailure { err ->
                log("SYS", "เชื่อมต่อ Classic SPP ไม่สำเร็จ: ${err.message}")
                _connectionStatus.value = ConnectionStatus.DISCONNECTED
            }
        }
    }

    private fun startSppReadLoop() {
        sppReadJob?.cancel()
        sppReadJob = scope.launch {
            val buffer = ByteArray(1024)
            while (sppSocket?.isConnected == true) {
                val readCount = runCatching { sppInput?.read(buffer) ?: -1 }.getOrDefault(-1)
                if (readCount <= 0) break
                val data = buffer.copyOf(readCount)
                handleIncomingBytes(data)
            }
            if (_parameters.value.connectionType == ConnectionType.CLASSIC_SPP) {
                _connectionStatus.value = ConnectionStatus.DISCONNECTED
                log("SYS", "การเชื่อมต่อ Classic SPP ถูกตัด")
            }
        }
    }

    // ---- Connect Demo Mode (for testing at work!) ----

    fun connectDemo(brand: AmpBrand) {
        stopBleScan()
        disconnect()

        val isZk = brand == AmpBrand.ZK
        val name = if (isZk) "ZK-AS21 (Wuzhi Demo)" else "GEM-M60 DSP (Demo)"
        val mac = if (isZk) "AA:BB:CC:21:00:ZK" else "AA:BB:CC:60:00:GM"
        val profile = AmpProtocol.defaultProfileForBrand(brand)

        _parameters.value = AmpParameters(
            deviceName = name,
            macAddress = mac,
            brand = brand,
            protocol = profile,
            connectionType = ConnectionType.DEMO,
            rssiDbm = if (isZk) -54 else -49,
            volume = 68,
            inputMode = InputMode.BLUETOOTH,
            promptToneEnabled = true,
            batteryPercent = if (isZk) 92 else 85,
            supplyVoltage = if (isZk) 24.2f else 21.8f,
            temperatureC = if (isZk) 36.5f else 39.2f,
            firmwareVersion = if (isZk) "JL-AC695X-v2.4.1" else "GEM-DSP-v3.1.0",
            hardwareInfo = if (isZk) "TPA3255 2.1CH (Wuzhi)" else "TPA3221 2.1CH DSP",
            manufacturerName = if (isZk) "Wuzhi Audio (ZK)" else "GEMAUDIO",
            eqModeName = "Flat (มาตรฐาน)",
            eqBands = List(10) { 0 }
        )

        _gattCharacteristics.value = listOf(
            GattCharInfo(
                serviceUuid = "0000ae00-0000-1000-8000-00805f9b34fb",
                characteristicUuid = "0000ae01-0000-1000-8000-00805f9b34fb",
                canRead = false, canWrite = true, canNotify = false
            ),
            GattCharInfo(
                serviceUuid = "0000ae00-0000-1000-8000-00805f9b34fb",
                characteristicUuid = "0000ae02-0000-1000-8000-00805f9b34fb",
                canRead = false, canWrite = false, canNotify = true
            ),
            GattCharInfo(
                serviceUuid = "0000180a-0000-1000-8000-00805f9b34fb",
                characteristicUuid = "00002a26-0000-1000-8000-00805f9b34fb",
                canRead = true, canWrite = false, canNotify = false,
                lastValueHex = AmpProtocol.bytesToHex(
                    _parameters.value.firmwareVersion.toByteArray()
                )
            ),
            GattCharInfo(
                serviceUuid = "0000180f-0000-1000-8000-00805f9b34fb",
                characteristicUuid = "00002a19-0000-1000-8000-00805f9b34fb",
                canRead = true, canWrite = false, canNotify = true,
                lastValueHex = "%02X".format(_parameters.value.batteryPercent ?: 90)
            )
        )
        _activeWriteUuid.value = "0000ae01-0000-1000-8000-00805f9b34fb"
        _activeNotifyUuid.value = "0000ae02-0000-1000-8000-00805f9b34fb"
        _connectionStatus.value = ConnectionStatus.CONNECTED

        log("SYS", "เชื่อมต่อโหมดจำลอง $name สำเร็จ (พร้อมทดสอบ UI และ Packet)")
    }

    // ---- Disconnect ----

    @SuppressLint("MissingPermission")
    fun disconnect() {
        sppReadJob?.cancel()
        runCatching { sppSocket?.close() }
        sppSocket = null
        sppInput = null
        sppOutput = null

        runCatching {
            activeGatt?.disconnect()
            activeGatt?.close()
        }
        activeGatt = null
        writeCharacteristic = null
        notifyCharacteristic = null

        _gattCharacteristics.value = emptyList()
        _activeWriteUuid.value = null
        _activeNotifyUuid.value = null
        _connectionStatus.value = ConnectionStatus.DISCONNECTED
        _parameters.update { it.copy(connectionType = ConnectionType.NONE) }
        log("SYS", "ตัดการเชื่อมต่อแล้ว")
    }

    // ---- GATT Callback ----

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                _connectionStatus.value = ConnectionStatus.CONNECTED
                log("SYS", "เชื่อมต่อ GATT สำเร็จ กำลังขอ MTU และค้นหา Services...")
                gatt.requestMtu(247)
                gatt.discoverServices()
                gatt.readRemoteRssi()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                _connectionStatus.value = ConnectionStatus.DISCONNECTED
                log("SYS", "GATT ตัดการเชื่อมต่อ (status=$status)")
                runCatching { gatt.close() }
                if (activeGatt == gatt) activeGatt = null
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            log("SYS", "MTU ปรับเป็น $mtu bytes (status=$status)")
        }

        override fun onReadRemoteRssi(gatt: BluetoothGatt, rssi: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                _parameters.update { it.copy(rssiDbm = rssi) }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                log("SYS", "Discover Services ล้มเหลว (status=$status)")
                return
            }

            val discovered = mutableListOf<GattCharInfo>()
            var bestWrite: BluetoothGattCharacteristic? = null
            var bestNotify: BluetoothGattCharacteristic? = null

            for (service in gatt.services) {
                for (ch in service.characteristics) {
                    val props = ch.properties
                    val canRead = (props and BluetoothGattCharacteristic.PROPERTY_READ) != 0
                    val canWrite = (props and (BluetoothGattCharacteristic.PROPERTY_WRITE or
                        BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
                    val canNotify = (props and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or
                        BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0

                    val uuidStr = ch.uuid.toString().lowercase()
                    discovered.add(
                        GattCharInfo(
                            serviceUuid = service.uuid.toString().lowercase(),
                            characteristicUuid = uuidStr,
                            canRead = canRead,
                            canWrite = canWrite,
                            canNotify = canNotify
                        )
                    )

                    // Priority match for ZK / Wuzhi / GEM / Sinilink characteristics
                    if (canWrite && (uuidStr.contains("ae01") || uuidStr.contains("ffe1") || uuidStr.contains("fff2"))) {
                        bestWrite = ch
                    } else if (canWrite && bestWrite == null && !service.uuid.toString().startsWith("00001800")) {
                        bestWrite = ch
                    }

                    if (canNotify && (uuidStr.contains("ae02") || uuidStr.contains("ffe1") || uuidStr.contains("fff1"))) {
                        bestNotify = ch
                    } else if (canNotify && bestNotify == null) {
                        bestNotify = ch
                    }
                }
            }

            _gattCharacteristics.value = discovered
            writeCharacteristic = bestWrite
            notifyCharacteristic = bestNotify
            _activeWriteUuid.value = bestWrite?.uuid?.toString()?.lowercase()
            _activeNotifyUuid.value = bestNotify?.uuid?.toString()?.lowercase()

            log("SYS", "พบ ${gatt.services.size} Services / ${discovered.size} Characteristics")
            if (bestWrite != null) {
                log("SYS", "เลือก Write UUID อัตโนมัติ: ${bestWrite.uuid}")
            }
            if (bestNotify != null) {
                log("SYS", "เปิด Notify UUID อัตโนมัติ: ${bestNotify.uuid}")
                enableNotifications(gatt, bestNotify)
            }

            // Query standard GATT Device Info & Amp RCSP parameters
            scope.launch {
                delay(400)
                readStandardGattInfo(gatt)
                delay(400)
                requestParameters()
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleIncomingBytes(value, characteristic.uuid.toString())
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            val value = characteristic.value ?: return
            handleIncomingBytes(value, characteristic.uuid.toString())
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                handleReadCharacteristicValue(characteristic.uuid.toString().lowercase(), value)
            }
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                @Suppress("DEPRECATION")
                val value = characteristic.value ?: return
                handleReadCharacteristicValue(characteristic.uuid.toString().lowercase(), value)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableNotifications(gatt: BluetoothGatt, ch: BluetoothGattCharacteristic) {
        gatt.setCharacteristicNotification(ch, true)
        val cccd = ch.getDescriptor(CCCD_UUID) ?: return
        val value = if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        } else {
            BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(cccd, value)
        } else {
            @Suppress("DEPRECATION")
            cccd.value = value
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(cccd)
        }
    }

    @SuppressLint("MissingPermission")
    private fun readStandardGattInfo(gatt: BluetoothGatt) {
        val interestingUuids = listOf(
            "00002a29-0000-1000-8000-00805f9b34fb", // Manufacturer Name
            "00002a26-0000-1000-8000-00805f9b34fb", // Firmware Revision
            "00002a27-0000-1000-8000-00805f9b34fb", // Hardware Revision
            "00002a19-0000-1000-8000-00805f9b34fb"  // Battery Level
        )
        scope.launch {
            for (uuidStr in interestingUuids) {
                val ch = gatt.services.flatMap { it.characteristics }
                    .firstOrNull { it.uuid.toString().equals(uuidStr, ignoreCase = true) }
                if (ch != null) {
                    gatt.readCharacteristic(ch)
                    delay(250)
                }
            }
        }
    }

    private fun handleReadCharacteristicValue(uuid: String, value: ByteArray) {
        val hex = AmpProtocol.bytesToHex(value)
        _gattCharacteristics.update { list ->
            list.map { if (it.characteristicUuid == uuid) it.copy(lastValueHex = hex) else it }
        }
        val text = value.toString(StandardCharsets.UTF_8).trim()
        when {
            uuid.contains("2a29") -> _parameters.update { it.copy(manufacturerName = text) }
            uuid.contains("2a26") -> _parameters.update { it.copy(firmwareVersion = text) }
            uuid.contains("2a27") -> _parameters.update { it.copy(hardwareInfo = text) }
            uuid.contains("2a19") && value.isNotEmpty() -> {
                val batt = value[0].toInt() and 0xFF
                _parameters.update { it.copy(batteryPercent = batt.coerceIn(0, 100)) }
            }
        }
        log("RX", "Read ${uuid.take(8)}: $text", hex)
    }

    private fun handleIncomingBytes(data: ByteArray, sourceUuid: String = "") {
        val (updatedParams, summary) = AmpProtocol.parseIncomingPacket(data, _parameters.value)
        _parameters.value = updatedParams
        val prefix = if (sourceUuid.isNotEmpty()) "[${sourceUuid.take(8)}] " else ""
        log("RX", "$prefix$summary", AmpProtocol.bytesToHex(data))
    }

    // ---- Manual Inspector Selection ----

    @SuppressLint("MissingPermission")
    fun selectWriteCharacteristic(uuid: String) {
        val gatt = activeGatt
        if (gatt != null) {
            val ch = gatt.services.flatMap { it.characteristics }
                .firstOrNull { it.uuid.toString().equals(uuid, ignoreCase = true) }
            if (ch != null) {
                writeCharacteristic = ch
                _activeWriteUuid.value = uuid.lowercase()
                log("SYS", "ตั้งค่า Write UUID เป็น $uuid")
            }
        } else {
            _activeWriteUuid.value = uuid.lowercase()
            log("SYS", "ตั้งค่า Write UUID (Demo) เป็น $uuid")
        }
    }

    @SuppressLint("MissingPermission")
    fun selectNotifyCharacteristic(uuid: String) {
        val gatt = activeGatt
        if (gatt != null) {
            val ch = gatt.services.flatMap { it.characteristics }
                .firstOrNull { it.uuid.toString().equals(uuid, ignoreCase = true) }
            if (ch != null) {
                notifyCharacteristic = ch
                _activeNotifyUuid.value = uuid.lowercase()
                enableNotifications(gatt, ch)
                log("SYS", "เปิดรับ Notify จาก UUID $uuid")
            }
        } else {
            _activeNotifyUuid.value = uuid.lowercase()
            log("SYS", "ตั้งค่า Notify UUID (Demo) เป็น $uuid")
        }
    }

    @SuppressLint("MissingPermission")
    fun readCharacteristic(uuid: String) {
        val gatt = activeGatt ?: run {
            log("SYS", "โหมด Demo: ไม่มีการอ่าน GATT จริง")
            return
        }
        val ch = gatt.services.flatMap { it.characteristics }
            .firstOrNull { it.uuid.toString().equals(uuid, ignoreCase = true) } ?: return
        gatt.readCharacteristic(ch)
        log("SYS", "ส่งคำขอ Read UUID: $uuid")
    }

    // ---- High-level Amp Commands ----

    fun setProtocolProfile(profile: AmpProtocolProfile) {
        _parameters.update { it.copy(protocol = profile) }
        log("SYS", "เปลี่ยนโปรโตคอลเป็น ${profile.displayName}")
    }

    @SuppressLint("MissingPermission")
    fun requestParameters() {
        val params = _parameters.value
        val packet = AmpProtocol.buildQueryParametersPacket(params.protocol)
        sendRawPacket(packet, "ดึงพารามิเตอร์แอมป์")

        if (params.connectionType == ConnectionType.BLE) {
            activeGatt?.readRemoteRssi()
            activeGatt?.let { readStandardGattInfo(it) }
        } else if (params.connectionType == ConnectionType.DEMO) {
            // Simulate realistic response
            val simVol = (params.volume * 31) / 100
            val simBatt = params.batteryPercent ?: 90
            val fakeResp = byteArrayOf(
                0xFE.toByte(), 0xDC.toByte(), 0xBA.toByte(), 0x00, 0x07, 0x00, 0x08, 0x01,
                0x02, 0x00, simBatt.toByte(),
                0x02, 0x01, simVol.toByte(),
                0xEF.toByte()
            )
            handleIncomingBytes(fakeResp, "ae02")
        }
    }

    fun setVolume(volumePercent: Int) {
        val clamped = volumePercent.coerceIn(0, 100)
        _parameters.update { it.copy(volume = clamped, isMuted = clamped == 0) }
        val packet = AmpProtocol.buildSetVolumePacket(_parameters.value.protocol, clamped)
        sendRawPacket(packet, "ปรับระดับเสียง $clamped%")
    }

    fun toggleMute() {
        val current = _parameters.value
        if (current.isMuted) {
            val restored = if (current.volume == 0) 50 else current.volume
            setVolume(restored)
        } else {
            _parameters.update { it.copy(isMuted = true) }
            val packet = AmpProtocol.buildSetVolumePacket(current.protocol, 0)
            sendRawPacket(packet, "ปิดเสียง (Mute)")
        }
    }

    fun setEqBands(bands: List<Int>, presetName: String, presetIndex: Int = 7) {
        _parameters.update { it.copy(eqBands = bands, eqModeName = presetName) }
        val packet = AmpProtocol.buildSetEqPacket(_parameters.value.protocol, presetIndex, bands)
        sendRawPacket(packet, "ตั้งค่า EQ: $presetName")
    }

    fun setInputMode(mode: InputMode) {
        _parameters.update { it.copy(inputMode = mode) }
        val packet = AmpProtocol.buildSetInputModePacket(_parameters.value.protocol, mode)
        sendRawPacket(packet, "สลับอินพุตเป็น ${mode.label}")
    }

    fun setPromptTone(enabled: Boolean) {
        _parameters.update { it.copy(promptToneEnabled = enabled) }
        val packet = AmpProtocol.buildPromptTonePacket(_parameters.value.protocol, enabled)
        sendRawPacket(packet, "เสียงแจ้งเตือนบอร์ด: ${if (enabled) "เปิด" else "ปิด"}")
    }

    fun renameBluetooth(newName: String): Boolean {
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed.length > 24) return false
        val packet = AmpProtocol.buildRenameBluetoothPacket(_parameters.value.protocol, trimmed)
        sendRawPacket(packet, "เปลี่ยนชื่อ Bluetooth เป็น \"$trimmed\"")
        _parameters.update { it.copy(deviceName = trimmed) }
        return true
    }

    // ---- Low-level Send ----

    @SuppressLint("MissingPermission")
    fun sendRawPacket(bytes: ByteArray, label: String = "Custom Packet") {
        val hex = AmpProtocol.bytesToHex(bytes)
        val connType = _parameters.value.connectionType

        when (connType) {
            ConnectionType.DEMO -> {
                log("TX", "[Demo] $label", hex)
            }
            ConnectionType.BLE -> {
                val gatt = activeGatt
                val ch = writeCharacteristic
                if (gatt == null || ch == null) {
                    log("SYS", "ส่งไม่สำเร็จ: ยังไม่ได้เลือก Write Characteristic")
                    return
                }
                val writeType =
                    if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
                        BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                    } else {
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    }

                val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeCharacteristic(ch, bytes, writeType) == BluetoothGatt.GATT_SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    ch.writeType = writeType
                    @Suppress("DEPRECATION")
                    ch.value = bytes
                    @Suppress("DEPRECATION")
                    gatt.writeCharacteristic(ch)
                }
                log("TX", "$label ${if (ok) "" else "(เขียนไม่สำเร็จ)"}", hex)
            }
            ConnectionType.CLASSIC_SPP -> {
                scope.launch {
                    runCatching {
                        sppOutput?.write(bytes)
                        sppOutput?.flush()
                        log("TX", "[SPP] $label", hex)
                    }.onFailure {
                        log("SYS", "ส่ง SPP ล้มเหลว: ${it.message}")
                    }
                }
            }
            ConnectionType.NONE -> {
                log("SYS", "ยังไม่ได้เชื่อมต่อแอมป์ (ลองเปิดโหมด Demo หรือเชื่อมต่อบอร์ดก่อน)")
            }
        }
    }

    fun buildDiagnosticReport(): String {
        val p = _parameters.value
        val sb = StringBuilder()
        sb.appendLine("=== AmpBT Control Diagnostic Report ===")
        sb.appendLine("Device: ${p.deviceName} (${p.macAddress})")
        sb.appendLine("Brand: ${p.brand.label} | Protocol: ${p.protocol.displayName}")
        sb.appendLine("Connection: ${p.connectionType.label} | RSSI: ${p.rssiDbm ?: "-"} dBm")
        sb.appendLine("Write UUID: ${_activeWriteUuid.value ?: "-"}")
        sb.appendLine("Notify UUID: ${_activeNotifyUuid.value ?: "-"}")
        sb.appendLine("\n--- Discovered GATT Characteristics (${_gattCharacteristics.value.size}) ---")
        _gattCharacteristics.value.forEach { c ->
            val flags = listOfNotNull(
                if (c.canRead) "R" else null,
                if (c.canWrite) "W" else null,
                if (c.canNotify) "N" else null
            ).joinToString("/")
            sb.appendLine("SVC=${c.serviceUuid} | CHR=${c.characteristicUuid} [$flags] val=${c.lastValueHex}")
        }
        sb.appendLine("\n--- Recent Packet Logs (last 30) ---")
        _packetLogs.value.take(30).forEach { l ->
            sb.appendLine("${l.timestamp} [${l.direction}] ${l.summary} ${if (l.rawHex.isNotEmpty()) "| ${l.rawHex}" else ""}")
        }
        return sb.toString()
    }

    companion object {
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
    }
}
