package com.ampbt.control.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.ampbt.control.model.AmpBrand
import com.ampbt.control.model.AmpParameters
import com.ampbt.control.model.EqConstants
import com.ampbt.control.model.EqPreset
import com.ampbt.control.model.InputMode
import com.ampbt.control.ui.theme.AmberGem
import com.ampbt.control.ui.theme.CyanZk
import com.ampbt.control.ui.theme.SurfaceDark
import com.ampbt.control.ui.theme.SurfaceVariantDark
import com.ampbt.control.ui.theme.TextSecondary

@Composable
fun EqualizerScreen(
    isTablet: Boolean,
    parameters: AmpParameters,
    customPresets: List<EqPreset>,
    onUpdateBand: (Int, Int) -> Unit,
    onApplyPreset: (EqPreset) -> Unit,
    onResetFlat: () -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onUpdateVolume: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onSelectInputMode: (InputMode) -> Unit
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }

    val accent = if (parameters.brand == AmpBrand.GEM) AmberGem else CyanZk

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Master Volume + Input Source Card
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onToggleMute) {
                            Icon(
                                imageVector = if (parameters.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                contentDescription = "Mute",
                                tint = accent
                            )
                        }
                        Text(
                            text = "Master Volume",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (parameters.isMuted) "MUTE" else "${parameters.volume}%",
                        style = MaterialTheme.typography.titleLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }

                Slider(
                    value = parameters.volume.toFloat(),
                    onValueChange = { onUpdateVolume(it.toInt()) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent
                    )
                )

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InputMode.entries.forEach { mode ->
                        FilterChip(
                            selected = parameters.inputMode == mode,
                            onClick = { onSelectInputMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        }

        // EQ Frequency Response Curve + 10-Band Sliders Card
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
                    Column {
                        Text(
                            text = "10-Band Graphic Equalizer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "โหมดปัจจุบัน: ${parameters.eqModeName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { showSaveDialog = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.BookmarkAdd, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("บันทึก", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onResetFlat,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.RestartAlt, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Flat", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Smooth Frequency Curve Visualization
                EqCurveCanvas(
                    bands = parameters.eqBands,
                    accentColor = accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isTablet) 140.dp else 105.dp)
                )

                Spacer(Modifier.height(14.dp))

                // 10-Band Vertical Sliders (horizontally scrollable on narrow phones, full width on tablets)
                val rowModifier = if (isTablet) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                }

                Row(
                    modifier = rowModifier,
                    horizontalArrangement = if (isTablet) Arrangement.SpaceEvenly else Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    parameters.eqBands.forEachIndexed { index, dbValue ->
                        VerticalEqBandControl(
                            freqLabel = EqConstants.BAND_LABELS.getOrElse(index) { "B$index" },
                            valueDb = dbValue,
                            accentColor = accent,
                            onValueChange = { onUpdateBand(index, it) }
                        )
                    }
                }
            }
        }

        // Built-in & Saved Presets Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "EQ Presets สำเร็จรูป",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EqConstants.BUILTIN_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = parameters.eqModeName == preset.name,
                            onClick = { onApplyPreset(preset) },
                            label = { Text(preset.name) }
                        )
                    }
                }

                if (customPresets.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "EQ ที่บันทึกไว้เอง (ZK / GEM)",
                        style = MaterialTheme.typography.titleSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        customPresets.forEach { preset ->
                            val tag = preset.brandTag?.shortLabel?.let { "[$it] " } ?: ""
                            InputChip(
                                selected = parameters.eqModeName == preset.name,
                                onClick = { onApplyPreset(preset) },
                                label = { Text("$tag${preset.name}") },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { onDeleteCustomPreset(preset.id) },
                                        modifier = Modifier.size(18.dp)
                                    ) {
                                        Icon(Icons.Default.Close, "Delete", modifier = Modifier.size(14.dp))
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("บันทึก EQ Preset") },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    label = { Text("ชื่อ Preset (เช่น ZK เบสแน่น / GEM ห้องนั่งเล่น)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (presetNameInput.isNotBlank()) {
                            onSaveCustomPreset(presetNameInput)
                            presetNameInput = ""
                            showSaveDialog = false
                        }
                    }
                ) { Text("บันทึก") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("ยกเลิก") }
            }
        )
    }
}

@Composable
private fun EqCurveCanvas(
    bands: List<Int>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        // Horizontal grid lines (+12dB, 0dB, -12dB)
        drawLine(SurfaceVariantDark, Offset(0f, h * 0.15f), Offset(w, h * 0.15f), 1.5f)
        drawLine(TextSecondary.copy(alpha = 0.45f), Offset(0f, midY), Offset(w, midY), 2f)
        drawLine(SurfaceVariantDark, Offset(0f, h * 0.85f), Offset(w, h * 0.85f), 1.5f)

        if (bands.size < 2) return@Canvas

        val stepX = w / (bands.size - 1)
        val points = bands.mapIndexed { idx, db ->
            val norm = (db.coerceIn(-12, 12) / 12f)
            val y = midY - (norm * (h * 0.38f))
            Offset(idx * stepX, y)
        }

        val curvePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.size - 1) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(points.last().x, h)
            lineTo(points.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.30f), Color.Transparent)
            )
        )
        drawPath(
            path = curvePath,
            color = accentColor,
            style = Stroke(width = 5f, cap = StrokeCap.Round)
        )

        points.forEach { pt ->
            drawCircle(color = accentColor, radius = 6f, center = pt)
        }
    }
}

@Composable
private fun VerticalEqBandControl(
    freqLabel: String,
    valueDb: Int,
    accentColor: Color,
    onValueChange: (Int) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(50.dp)
    ) {
        Text(
            text = if (valueDb > 0) "+$valueDb" else "$valueDb",
            style = MaterialTheme.typography.labelSmall,
            color = if (valueDb != 0) accentColor else TextSecondary,
            fontWeight = FontWeight.Bold
        )
        Box(
            modifier = Modifier
                .height(175.dp)
                .width(44.dp),
            contentAlignment = Alignment.Center
        ) {
            Slider(
                value = valueDb.toFloat(),
                onValueChange = { onValueChange(it.toInt()) },
                valueRange = -12f..12f,
                steps = 23,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = SurfaceVariantDark
                ),
                modifier = Modifier
                    .graphicsLayer {
                        rotationZ = 270f
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            Constraints(
                                minWidth = constraints.minHeight,
                                maxWidth = constraints.maxHeight,
                                minHeight = constraints.minWidth,
                                maxHeight = constraints.maxWidth
                            )
                        )
                        layout(placeable.height, placeable.width) {
                            placeable.place(-placeable.width, 0)
                        }
                    }
                    .width(170.dp)
            )
        }
        Text(
            text = freqLabel,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}
