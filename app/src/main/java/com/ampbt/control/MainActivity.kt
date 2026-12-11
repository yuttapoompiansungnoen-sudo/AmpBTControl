package com.ampbt.control

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ampbt.control.model.ConnectionStatus
import com.ampbt.control.ui.screens.ConnectScreen
import com.ampbt.control.ui.screens.EqualizerScreen
import com.ampbt.control.ui.screens.ParametersScreen
import com.ampbt.control.ui.screens.SettingsInspectorScreen
import com.ampbt.control.ui.theme.AmpBTControlTheme
import com.ampbt.control.ui.theme.BgDark
import com.ampbt.control.ui.theme.GreenConnected
import com.ampbt.control.ui.theme.SurfaceDark
import com.ampbt.control.ui.theme.TextSecondary
import com.ampbt.control.viewmodel.AmpViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AmpBTControlTheme {
                AmpBTControlApp()
            }
        }
    }
}

private data class NavTab(val label: String, val icon: ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmpBTControlApp(vm: AmpViewModel = viewModel()) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val connectionStatus by vm.connectionStatus.collectAsStateWithLifecycle()
    val scannedDevices by vm.scannedDevices.collectAsStateWithLifecycle()
    val pairedDevices by vm.pairedDevices.collectAsStateWithLifecycle()
    val parameters by vm.parameters.collectAsStateWithLifecycle()
    val gattChars by vm.gattCharacteristics.collectAsStateWithLifecycle()
    val activeWriteUuid by vm.activeWriteUuid.collectAsStateWithLifecycle()
    val activeNotifyUuid by vm.activeNotifyUuid.collectAsStateWithLifecycle()
    val packetLogs by vm.packetLogs.collectAsStateWithLifecycle()
    val customPresets by vm.customPresets.collectAsStateWithLifecycle()
    val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    var hasBtPermission by remember {
        mutableStateOf(
            requiredPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasBtPermission = grants.values.all { it }
        if (hasBtPermission) {
            vm.refreshPairedDevices()
            vm.showMessage("ได้รับสิทธิ์ Bluetooth แล้ว พร้อมสแกนหาแอมป์")
        } else {
            vm.showMessage("กรุณาอนุญาตสิทธิ์ Bluetooth เพื่อสแกนและเชื่อมต่อบอร์ด")
        }
    }

    LaunchedEffect(hasBtPermission) {
        if (hasBtPermission) {
            vm.refreshPairedDevices()
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearStatusMessage()
        }
    }

    val tabs = remember {
        listOf(
            NavTab("เชื่อมต่อ", Icons.Default.BluetoothSearching),
            NavTab("ปรับ EQ", Icons.Default.Equalizer),
            NavTab("พารามิเตอร์", Icons.Default.Dashboard),
            NavTab("ตั้งค่า & BLE", Icons.Default.Tune)
        )
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTablet = maxWidth >= 600.dp

        Scaffold(
            containerColor = BgDark,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "AmpBT Control",
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (connectionStatus == ConnectionStatus.CONNECTED) GreenConnected
                                        else TextSecondary
                                    )
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (connectionStatus == ConnectionStatus.CONNECTED) {
                                    parameters.deviceName
                                } else {
                                    "ZK / GEM"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!isTablet) {
                    NavigationBar(containerColor = SurfaceDark) {
                        tabs.forEachIndexed { idx, tab ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTablet) {
                    NavigationRail(
                        containerColor = SurfaceDark,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        tabs.forEachIndexed { idx, tab ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        0 -> ConnectScreen(
                            isTablet = isTablet,
                            connectionStatus = connectionStatus,
                            parameters = parameters,
                            scannedDevices = scannedDevices,
                            pairedDevices = pairedDevices,
                            hasBtPermission = hasBtPermission,
                            onRequestPermission = { permissionLauncher.launch(requiredPermissions) },
                            onStartScan = { vm.startScan() },
                            onStopScan = { vm.stopScan() },
                            onConnectDevice = { vm.connectDevice(it) },
                            onConnectDemo = { vm.connectDemo(it) },
                            onDisconnect = { vm.disconnect() }
                        )
                        1 -> EqualizerScreen(
                            isTablet = isTablet,
                            parameters = parameters,
                            customPresets = customPresets,
                            onUpdateBand = { idx, db -> vm.updateEqBand(idx, db) },
                            onApplyPreset = { vm.applyPreset(it) },
                            onResetFlat = { vm.resetEqFlat() },
                            onSaveCustomPreset = { vm.saveCustomPreset(it) },
                            onDeleteCustomPreset = { vm.deleteCustomPreset(it) },
                            onUpdateVolume = { vm.updateVolume(it) },
                            onToggleMute = { vm.toggleMute() },
                            onSelectInputMode = { vm.updateInputMode(it) }
                        )
                        2 -> ParametersScreen(
                            isTablet = isTablet,
                            parameters = parameters,
                            gattCount = gattChars.size,
                            onRefresh = { vm.refreshParameters() }
                        )
                        3 -> SettingsInspectorScreen(
                            parameters = parameters,
                            gattCharacteristics = gattChars,
                            activeWriteUuid = activeWriteUuid,
                            activeNotifyUuid = activeNotifyUuid,
                            packetLogs = packetLogs,
                            onRenameBluetooth = { vm.renameBluetooth(it) },
                            onTogglePromptTone = { vm.updatePromptTone(it) },
                            onSelectProtocol = { vm.updateProtocol(it) },
                            onSelectWriteUuid = { vm.btManager.selectWriteCharacteristic(it) },
                            onSelectNotifyUuid = { vm.btManager.selectNotifyCharacteristic(it) },
                            onReadUuid = { vm.btManager.readCharacteristic(it) },
                            onSendCustomHex = { vm.sendCustomHex(it) },
                            onSendCustomAscii = { vm.sendCustomAscii(it) },
                            onClearLogs = { vm.btManager.clearLogs() },
                            onBuildDiagnosticReport = { vm.btManager.buildDiagnosticReport() },
                            onNotifyCopied = { vm.showMessage("คัดลอกรายงาน BLE Diagnostic ลงคลิปบอร์ดแล้ว") }
                        )
                    }
                }
            }
        }
    }
}
