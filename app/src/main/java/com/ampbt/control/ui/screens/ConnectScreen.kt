package com.ampbt.control.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ampbt.control.model.AmpBrand
import com.ampbt.control.model.AmpParameters
import com.ampbt.control.model.ConnectionStatus
import com.ampbt.control.model.ScannedAmpDevice
import com.ampbt.control.ui.theme.AmberGem
import com.ampbt.control.ui.theme.CyanZk
import com.ampbt.control.ui.theme.GreenConnected
import com.ampbt.control.ui.theme.RedAlert
import com.ampbt.control.ui.theme.SurfaceDark
import com.ampbt.control.ui.theme.SurfaceVariantDark
import com.ampbt.control.ui.theme.TextSecondary

@Composable
fun ConnectScreen(
    isTablet: Boolean,
    connectionStatus: ConnectionStatus,
    parameters: AmpParameters,
    scannedDevices: List<ScannedAmpDevice>,
    pairedDevices: List<ScannedAmpDevice>,
    hasBtPermission: Boolean,
    onRequestPermission: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectDevice: (ScannedAmpDevice) -> Unit,
    onConnectDemo: (AmpBrand) -> Unit,
    onDisconnect: () -> Unit
) {
    var brandFilter by remember { mutableStateOf<AmpBrand?>(null) }

    val filteredBle = remember(scannedDevices, brandFilter) {
        if (brandFilter == null) scannedDevices
        else scannedDevices.filter { it.detectedBrand == brandFilter }
    }
    val filteredClassic = remember(pairedDevices, brandFilter) {
        if (brandFilter == null) pairedDevices
        else pairedDevices.filter { it.detectedBrand == brandFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Active Connection Banner
        item {
            ConnectionStatusCard(
                status = connectionStatus,
                parameters = parameters,
                onDisconnect = onDisconnect
            )
        }

        // Demo Mode Card (for testing at work without physical amps)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                border = BorderStroke(1.dp, SurfaceVariantDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "โหมดจำลอง (ทดสอบที่ทำงานก่อนกลับบ้าน)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "ลองทดสอบหน้าปรับ EQ, พารามิเตอร์ และการเปลี่ยนชื่อบลูทูธได้ทันทีโดยไม่ต้องมีบอร์ดจริง",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onConnectDemo(AmpBrand.ZK) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = CyanZk)
                        ) {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("จำลอง ZK-AS21", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onConnectDemo(AmpBrand.GEM) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = AmberGem)
                        ) {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("จำลอง GEM M60", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Scan controls + Brand filter
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ค้นหาบอร์ดแอมป์จริง (BLE + Classic)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "รองรับ ZK (Wuzhi Audio) และ GEM (GEMAUDIO)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }

                        if (!hasBtPermission) {
                            Button(onClick = onRequestPermission) {
                                Text("ขอสิทธิ์ Bluetooth")
                            }
                        } else if (connectionStatus == ConnectionStatus.SCANNING) {
                            OutlinedButton(onClick = onStopScan) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("หยุดสแกน")
                            }
                        } else {
                            Button(onClick = onStartScan) {
                                Icon(Icons.Default.BluetoothSearching, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("สแกนหาแอมป์")
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = brandFilter == null,
                            onClick = { brandFilter = null },
                            label = { Text("ทั้งหมด") }
                        )
                        FilterChip(
                            selected = brandFilter == AmpBrand.ZK,
                            onClick = { brandFilter = AmpBrand.ZK },
                            label = { Text("เฉพาะ ZK") }
                        )
                        FilterChip(
                            selected = brandFilter == AmpBrand.GEM,
                            onClick = { brandFilter = AmpBrand.GEM },
                            label = { Text("เฉพาะ GEM") }
                        )
                    }
                }
            }
        }

        // BLE Devices Section
        item {
            Text(
                text = "อุปกรณ์ BLE ที่พบ (${filteredBle.size})",
                style = MaterialTheme.typography.titleSmall,
                color = CyanZk,
                fontWeight = FontWeight.Bold
            )
        }

        if (filteredBle.isEmpty()) {
            item {
                Text(
                    text = "ยังไม่พบอุปกรณ์ BLE — กด \"สแกนหาแอมป์\" เมื่อเปิดไฟบอร์ด ZK หรือ GEM",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        } else {
            items(filteredBle, key = { "ble_${it.address}" }) { device ->
                DeviceRowCard(device = device, onClick = { onConnectDevice(device) })
            }
        }

        // Classic Paired Devices Section
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "อุปกรณ์ Bluetooth ที่จับคู่แล้ว / Classic SPP (${filteredClassic.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = AmberGem,
                    fontWeight = FontWeight.Bold
                )
                if (hasBtPermission) {
                    OutlinedButton(
                        onClick = onStartScan,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("รีเฟรช", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        if (filteredClassic.isEmpty()) {
            item {
                Text(
                    text = "ไม่มีรายการอุปกรณ์ที่จับคู่ไว้ในเครื่อง Android",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        } else {
            items(filteredClassic, key = { "cls_${it.address}" }) { device ->
                DeviceRowCard(device = device, onClick = { onConnectDevice(device) })
            }
        }
    }
}

@Composable
private fun ConnectionStatusCard(
    status: ConnectionStatus,
    parameters: AmpParameters,
    onDisconnect: () -> Unit
) {
    val isConnected = status == ConnectionStatus.CONNECTED
    val accent = when {
        !isConnected -> TextSecondary
        parameters.brand == AmpBrand.GEM -> AmberGem
        else -> GreenConnected
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        border = BorderStroke(1.dp, if (isConnected) accent else SurfaceVariantDark),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isConnected) Icons.Default.BluetoothConnected else Icons.Default.Bluetooth,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (isConnected) parameters.deviceName else "ยังไม่ได้เชื่อมต่อแอมป์",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isConnected) {
                            "${parameters.connectionType.label} • ${parameters.protocol.displayName}"
                        } else {
                            status.label
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = accent
                    )
                }
            }

            if (isConnected) {
                OutlinedButton(
                    onClick = onDisconnect,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RedAlert),
                    border = BorderStroke(1.dp, RedAlert)
                ) {
                    Icon(Icons.Default.LinkOff, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ตัดการเชื่อมต่อ")
                }
            }
        }
    }
}

@Composable
private fun DeviceRowCard(
    device: ScannedAmpDevice,
    onClick: () -> Unit
) {
    val badgeColor = when (device.detectedBrand) {
        AmpBrand.ZK -> CyanZk
        AmpBrand.GEM -> AmberGem
        AmpBrand.GENERIC -> TextSecondary
    }

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Speaker,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = device.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = badgeColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = device.detectedBrand.shortLabel,
                                color = badgeColor,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${device.address} • ${if (device.isClassic) "Classic SPP" else "BLE ${device.rssi} dBm"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            Text(
                text = "เชื่อมต่อ",
                color = CyanZk,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
