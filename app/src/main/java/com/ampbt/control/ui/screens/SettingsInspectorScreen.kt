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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ampbt.control.model.AmpParameters
import com.ampbt.control.model.AmpProtocolProfile
import com.ampbt.control.model.GattCharInfo
import com.ampbt.control.model.PacketLogEntry
import com.ampbt.control.ui.theme.AmberGem
import com.ampbt.control.ui.theme.CyanZk
import com.ampbt.control.ui.theme.GreenConnected
import com.ampbt.control.ui.theme.SurfaceDark
import com.ampbt.control.ui.theme.SurfaceVariantDark
import com.ampbt.control.ui.theme.TextSecondary

@Composable
fun SettingsInspectorScreen(
    parameters: AmpParameters,
    gattCharacteristics: List<GattCharInfo>,
    activeWriteUuid: String?,
    activeNotifyUuid: String?,
    packetLogs: List<PacketLogEntry>,
    onRenameBluetooth: (String) -> Unit,
    onTogglePromptTone: (Boolean) -> Unit,
    onSelectProtocol: (AmpProtocolProfile) -> Unit,
    onSelectWriteUuid: (String) -> Unit,
    onSelectNotifyUuid: (String) -> Unit,
    onReadUuid: (String) -> Unit,
    onSendCustomHex: (String) -> Unit,
    onSendCustomAscii: (String) -> Unit,
    onClearLogs: () -> Unit,
    onBuildDiagnosticReport: () -> String,
    onNotifyCopied: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var btNameInput by remember { mutableStateOf("") }
    var customHexInput by remember { mutableStateOf("FE DC BA C0 07 00 05 01 FF FF FF FF EF") }
    var customAsciiInput by remember { mutableStateOf("") }

    LaunchedEffect(parameters.deviceName) {
        if (btNameInput.isEmpty() && parameters.deviceName != "-") {
            btNameInput = parameters.deviceName
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Rename Bluetooth Name Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                border = BorderStroke(1.dp, CyanZk.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "เปลี่ยนชื่อ Bluetooth ของบอร์ดแอมป์",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "ตั้งชื่อใหม่ได้สูงสุด 24 ตัวอักษร (แนะนำภาษาอังกฤษ/ตัวเลข เช่น ZK-LivingRoom หรือ GEM-M60)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = btNameInput,
                        onValueChange = { if (it.length <= 24) btNameInput = it },
                        label = { Text("ชื่อ Bluetooth ใหม่ (${btNameInput.length}/24)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "* บางรุ่นต้องปิด-เปิดไฟบอร์ดใหม่จึงจะแสดงชื่อใหม่",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGem,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { onRenameBluetooth(btNameInput) }) {
                            Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("บันทึกชื่อใหม่")
                        }
                    }
                }
            }
        }

        // 2. Board Controls & Protocol Selector
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "เสียงแจ้งเตือนบอร์ด (Prompt Tone)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "เปิด/ปิดเสียงติ๊งหรือเสียงพูดตอนเชื่อมต่อ (สำหรับบอร์ดที่รองรับ)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = parameters.promptToneEnabled,
                            onCheckedChange = onTogglePromptTone
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "โปรโตคอลการสื่อสาร (เลือกให้ตรงรุ่นบอร์ด)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AmpProtocolProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = parameters.protocol == profile,
                                onClick = { onSelectProtocol(profile) },
                                label = {
                                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                        Text(profile.displayName, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            profile.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // 3. BLE GATT Inspector (crucial when testing real ZK & GEM boards at home!)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "BLE Inspector (ตรวจสอบ Service/UUID บอร์ดจริง)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "พอกลับถึงบ้านสามารถดู UUID ที่บอร์ดมีและเลือกช่อง Write/Notify เองได้",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val report = onBuildDiagnosticReport()
                                clipboard.setText(AnnotatedString(report))
                                onNotifyCopied()
                            }
                        ) {
                            Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("คัดลอกรายงาน")
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    if (gattCharacteristics.isEmpty()) {
                        Text(
                            text = "ยังไม่มีรายการ GATT (เชื่อมต่อบอร์ด BLE หรือโหมด Demo เพื่อดูรายการ)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            gattCharacteristics.forEach { ch ->
                                val isWriteSel = ch.characteristicUuid == activeWriteUuid
                                val isNotifySel = ch.characteristicUuid == activeNotifyUuid
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = SurfaceVariantDark),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "CHR: ${ch.characteristicUuid}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (isWriteSel || isNotifySel) CyanZk else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "SVC: ${ch.serviceUuid}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = TextSecondary
                                        )
                                        if (ch.lastValueHex.isNotEmpty()) {
                                            Text(
                                                text = "VAL: ${ch.lastValueHex}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = GreenConnected
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (ch.canWrite) {
                                                FilterChip(
                                                    selected = isWriteSel,
                                                    onClick = { onSelectWriteUuid(ch.characteristicUuid) },
                                                    label = { Text(if (isWriteSel) "Write (ใช้งาน)" else "ใช้เป็น Write") }
                                                )
                                            }
                                            if (ch.canNotify) {
                                                FilterChip(
                                                    selected = isNotifySel,
                                                    onClick = { onSelectNotifyUuid(ch.characteristicUuid) },
                                                    label = { Text(if (isNotifySel) "Notify (เปิดอยู่)" else "เปิด Notify") }
                                                )
                                            }
                                            if (ch.canRead) {
                                                OutlinedButton(
                                                    onClick = { onReadUuid(ch.characteristicUuid) },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                                ) {
                                                    Text("Read", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Custom Command Console (Hex & ASCII)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "ส่งคำสั่งทดสอบ (Raw Hex / ASCII)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customHexInput,
                            onValueChange = { customHexInput = it },
                            label = { Text("Hex Bytes") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { onSendCustomHex(customHexInput) }) {
                            Icon(Icons.Default.Send, null, modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customAsciiInput,
                            onValueChange = { customAsciiInput = it },
                            label = { Text("ASCII Text (เช่น AT+NAME=...)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { onSendCustomAscii(customAsciiInput) }) {
                            Icon(Icons.Default.Send, null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // 5. Packet Log Console
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "บันทึกการรับ-ส่งข้อมูล (${packetLogs.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = CyanZk
                )
                OutlinedButton(
                    onClick = onClearLogs,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ล้าง Log", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        items(packetLogs.take(50)) { entry ->
            val dirColor = when (entry.direction) {
                "TX" -> CyanZk
                "RX" -> GreenConnected
                else -> AmberGem
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "[${entry.direction}] ${entry.summary}",
                            style = MaterialTheme.typography.labelMedium,
                            color = dirColor,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = entry.timestamp,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    if (entry.rawHex.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = entry.rawHex,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}
