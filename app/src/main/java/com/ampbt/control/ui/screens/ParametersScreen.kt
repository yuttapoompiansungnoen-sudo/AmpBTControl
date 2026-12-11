package com.ampbt.control.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ampbt.control.model.AmpBrand
import com.ampbt.control.model.AmpParameters
import com.ampbt.control.model.EqConstants
import com.ampbt.control.ui.theme.AmberGem
import com.ampbt.control.ui.theme.CyanZk
import com.ampbt.control.ui.theme.GreenConnected
import com.ampbt.control.ui.theme.SurfaceDark
import com.ampbt.control.ui.theme.TextSecondary

private data class TelemetryItem(
    val title: String,
    val value: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun ParametersScreen(
    isTablet: Boolean,
    parameters: AmpParameters,
    gattCount: Int,
    onRefresh: () -> Unit
) {
    val brandAccent = if (parameters.brand == AmpBrand.GEM) AmberGem else CyanZk
    val columns = if (isTablet) 3 else 2

    val items = listOf(
        TelemetryItem(
            title = "ชื่ออุปกรณ์ Bluetooth",
            value = parameters.deviceName,
            subtitle = parameters.macAddress,
            icon = Icons.Default.Bluetooth,
            accent = brandAccent
        ),
        TelemetryItem(
            title = "ยี่ห้อ / โปรโตคอล",
            value = parameters.brand.shortLabel,
            subtitle = parameters.protocol.displayName,
            icon = Icons.Default.DeveloperBoard,
            accent = brandAccent
        ),
        TelemetryItem(
            title = "ความแรงสัญญาณ (RSSI)",
            value = parameters.rssiDbm?.let { "$it dBm" } ?: "-",
            subtitle = signalQualityLabel(parameters.rssiDbm),
            icon = Icons.Default.NetworkCheck,
            accent = GreenConnected
        ),
        TelemetryItem(
            title = "ระดับเสียง (Volume)",
            value = if (parameters.isMuted) "MUTE" else "${parameters.volume}%",
            subtitle = "ช่วง 0–${parameters.maxVolume}%",
            icon = Icons.Default.VolumeUp,
            accent = brandAccent
        ),
        TelemetryItem(
            title = "แหล่งอินพุต (Input)",
            value = parameters.inputMode.label,
            subtitle = "เสียงแจ้งเตือน: ${if (parameters.promptToneEnabled) "เปิด" else "ปิด"}",
            icon = Icons.Default.Input,
            accent = CyanZk
        ),
        TelemetryItem(
            title = "โหมด EQ ปัจจุบัน",
            value = parameters.eqModeName,
            subtitle = "10-Band (-12 ถึง +12 dB)",
            icon = Icons.Default.GraphicEq,
            accent = AmberGem
        ),
        TelemetryItem(
            title = "แบตเตอรี่ (Battery)",
            value = parameters.batteryPercent?.let { "$it%" } ?: "ไม่รองรับ/รอค่า",
            subtitle = "อ่านจาก GATT 0x180F / RCSP",
            icon = Icons.Default.BatteryChargingFull,
            accent = GreenConnected
        ),
        TelemetryItem(
            title = "แรงดันไฟเลี้ยง (Voltage)",
            value = parameters.supplyVoltage?.let { "%.1f V".format(it) } ?: "ไม่รองรับ/รอค่า",
            subtitle = "เฉพาะบอร์ดที่ส่งค่าแรงดัน",
            icon = Icons.Default.Bolt,
            accent = AmberGem
        ),
        TelemetryItem(
            title = "อุณหภูมิบอร์ด",
            value = parameters.temperatureC?.let { "%.1f °C".format(it) } ?: "ไม่รองรับ/รอค่า",
            subtitle = "เฉพาะบอร์ดที่มีเซนเซอร์",
            icon = Icons.Default.Thermostat,
            accent = CyanZk
        ),
        TelemetryItem(
            title = "Firmware Version",
            value = parameters.firmwareVersion,
            subtitle = "GATT 0x2A26 / RCSP",
            icon = Icons.Default.Memory,
            accent = TextSecondary
        ),
        TelemetryItem(
            title = "Hardware / Chip",
            value = parameters.hardwareInfo,
            subtitle = parameters.manufacturerName,
            icon = Icons.Default.Info,
            accent = TextSecondary
        ),
        TelemetryItem(
            title = "GATT Characteristics",
            value = "$gattCount รายการ",
            subtitle = parameters.connectionType.label,
            icon = Icons.Default.Bluetooth,
            accent = brandAccent
        )
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(columns) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "พารามิเตอร์ที่อ่านได้จากแอมป์",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ข้อมูลจะอัปเดตอัตโนมัติตามที่บอร์ดส่งกลับมาผ่าน BLE/SPP",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ดึงค่าล่าสุด")
                }
            }
        }

        items(items) { item ->
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = item.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = item.value,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 2
                    )
                }
            }
        }

        // EQ Summary Table Card
        item(span = { GridItemSpan(columns) }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "สรุปค่า EQ 10 ย่านความถี่ (dB)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = brandAccent
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        parameters.eqBands.forEachIndexed { idx, db ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (db > 0) "+$db" else "$db",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (db != 0) brandAccent else TextSecondary
                                )
                                Text(
                                    text = EqConstants.BAND_LABELS.getOrElse(idx) { "" }
                                        .replace("Hz", ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun signalQualityLabel(rssi: Int?): String = when {
    rssi == null -> "ไม่ทราบสถานะ"
    rssi >= -60 -> "สัญญาณแรงมาก"
    rssi >= -75 -> "สัญญาณดี"
    rssi >= -88 -> "สัญญาณปานกลาง"
    else -> "สัญญาณอ่อน"
}
