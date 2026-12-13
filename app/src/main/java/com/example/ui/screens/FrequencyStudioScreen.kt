package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.SignalWaveform
import com.example.audio.StereoRoute
import com.example.data.local.FrequencyPresetEntity
import com.example.heis.HeisAiEngine
import com.example.ui.HendzfreeViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionHeader
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalHeisStrings
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import kotlin.math.exp
import kotlin.math.ln

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FrequencyStudioScreen(
    viewModel: HendzfreeViewModel,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val s = LocalHeisStrings.current
    val audioState by viewModel.studioAudioState.collectAsStateWithLifecycle()
    val capabilities by viewModel.hardwareCapabilities.collectAsStateWithLifecycle()
    val presets by viewModel.frequencyPresets.collectAsStateWithLifecycle()
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }

    // Log-scale slider position 0..1 <-> 20..20000 Hz
    val sliderPos = remember(audioState.frequencyHz) {
        ((ln(audioState.frequencyHz.toDouble().coerceIn(20.0, 20000.0)) - ln(20.0)) /
            (ln(20000.0) - ln(20.0))).toFloat().coerceIn(0f, 1f)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(title = s.navStudio, subtitle = s.studioHeaderSubtitle)
            }

            // Live Oscilloscope + Hz Digital Readout
            item {
                GlassCard(highlighted = audioState.isPlaying) {
                    OscilloscopeCanvas(
                        samples = audioState.oscilloscopeSamples,
                        isPlaying = audioState.isPlaying
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${"%.1f".format(audioState.frequencyHz)} Hz",
                                style = MaterialTheme.typography.displayLarge,
                                color = if (audioState.isPlaying) ElectricCyan else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${if (language == AppLanguage.FA) audioState.waveform.labelFa else audioState.waveform.labelEn} · ${if (language == AppLanguage.FA) audioState.stereoRoute.labelFa else audioState.stereoRoute.labelEn}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { viewModel.togglePlayback() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (audioState.isPlaying) CrimsonAlert else MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("studio_play_stop_btn")
                        ) {
                            Icon(
                                imageVector = if (audioState.isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (audioState.isPlaying) s.stopSignal else s.generateSignal)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Slider(
                        value = sliderPos,
                        onValueChange = { pos ->
                            val hz = exp(ln(20.0) + (ln(20000.0) - ln(20.0)) * pos).toFloat()
                            viewModel.setFrequency(hz)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_freq_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(-100f, -10f, -1f, 1f, 10f, 100f).forEach { delta ->
                            OutlinedButton(
                                onClick = { viewModel.setFrequency(audioState.frequencyHz + delta) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (delta > 0) "+${delta.toInt()}" else "${delta.toInt()}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }

            // Waveforms, Stereo, Phase, Sweep & Volume Safety
            item {
                GlassCard {
                    Text(s.waveformLabel, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SignalWaveform.entries.forEach { wf ->
                            FilterChip(
                                selected = audioState.waveform == wf,
                                onClick = { viewModel.setWaveform(wf) },
                                label = { Text(if (language == AppLanguage.FA) wf.labelFa else wf.labelEn) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(s.stereoRouting, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StereoRoute.entries.forEach { route ->
                            FilterChip(
                                selected = audioState.stereoRoute == route,
                                onClick = { viewModel.setStereoRoute(route) },
                                label = { Text(if (language == AppLanguage.FA) route.labelFa else route.labelEn) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.phaseInvert, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = audioState.phaseInverted,
                            onCheckedChange = { viewModel.setPhaseInverted(it) }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.volumeSafetyLock, style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = audioState.volumeSafetyLock,
                            onCheckedChange = { viewModel.setVolumeSafetyLock(it) },
                            modifier = Modifier.testTag("volume_safety_switch")
                        )
                    }

                    Text(
                        text = "Output Gain: ${(audioState.gain * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = audioState.gain,
                        onValueChange = { viewModel.setGain(it) },
                        valueRange = 0f..(if (audioState.volumeSafetyLock) 0.75f else 1.0f)
                    )
                    if (audioState.gain >= 0.7f) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = AmberCaution.copy(alpha = 0.16f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = AmberCaution, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(s.volumeSafetyWarning, style = MaterialTheme.typography.bodyMedium, color = AmberCaution)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { viewModel.toggleSweep() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_sweep_btn")
                        ) {
                            Icon(Icons.Default.Waves, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (audioState.isSweeping) s.stopSweep else s.startSweep)
                        }
                        OutlinedButton(
                            onClick = { showSaveDialog = true },
                            modifier = Modifier.testTag("save_preset_dialog_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.savePreset)
                        }
                    }
                    if (audioState.isSweeping) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { audioState.sweepProgress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Hardware AudioEffects: Equalizer + BassBoost + Voice Enhancement
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Equalizer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(s.eqAndEnhancement, style = MaterialTheme.typography.titleMedium)
                        }
                        ProvenanceBadge(
                            label = if (audioState.effectsSupported) "DSP ON" else "HAL LIMITED",
                            isVerified = audioState.effectsSupported,
                            isUnknown = !audioState.effectsSupported
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
                    bandLabels.forEachIndexed { idx, bandLabel ->
                        val currentDb = audioState.eqBandsDb.getOrElse(idx) { 0 }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = bandLabel,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.width(56.dp)
                            )
                            Slider(
                                value = currentDb.toFloat(),
                                onValueChange = { viewModel.setEqBand(idx, it.toInt()) },
                                valueRange = -6f..6f,
                                steps = 11,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${if (currentDb > 0) "+" else ""}$currentDb dB",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.width(48.dp)
                            )
                        }
                    }
                    Text("${s.bassBoost}: ${audioState.bassBoostStrength / 10}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = audioState.bassBoostStrength.toFloat(),
                        onValueChange = { viewModel.setBassBoost(it.toInt()) },
                        valueRange = 0f..1000f
                    )
                    Text("${s.voiceClarity}: +${audioState.voiceEnhanceMb / 100.0} dB", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = audioState.voiceEnhanceMb.toFloat(),
                        onValueChange = { viewModel.setVoiceEnhancement(it.toInt()) },
                        valueRange = 0f..1500f
                    )
                }
            }

            // Gaming Audio Optimizer (PUBG, CODM, Minecraft, General)
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SportsEsports, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.gamingProfiles, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Codec: ${capabilities.activeCodecHint} · ${s.gamingHardwareNote}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HeisAiEngine.gamingProfiles.forEach { profile ->
                            FilterChip(
                                selected = audioState.activeProfileId == profile.id,
                                onClick = { viewModel.applyGamingProfile(profile) },
                                label = { Text(if (language == AppLanguage.FA) profile.gameNameFa else profile.gameName) }
                            )
                        }
                    }
                    HeisAiEngine.gamingProfiles.firstOrNull { it.id == audioState.activeProfileId }?.let { active ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (language == AppLanguage.FA) active.descriptionFa else active.descriptionEn,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(s.positionalTest, style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.playPositionalCue(StereoRoute.LEFT) }, modifier = Modifier.weight(1f)) {
                            Text("L Cue")
                        }
                        OutlinedButton(onClick = { viewModel.playPositionalCue(StereoRoute.BOTH) }, modifier = Modifier.weight(1f)) {
                            Text("Center")
                        }
                        OutlinedButton(onClick = { viewModel.playPositionalCue(StereoRoute.RIGHT) }, modifier = Modifier.weight(1f)) {
                            Text("R Cue")
                        }
                    }
                }
            }

            // Controlled Water Ejection Utility (165 Hz · 15s Max)
            item {
                GlassCard(accentColor = AmberCaution) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WaterDrop, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.waterEjectionTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = s.waterEjectionDisclaimer,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = {
                            if (audioState.isWaterEjecting) viewModel.stopAudioStudio()
                            else viewModel.startWaterEjection()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("water_eject_btn")
                    ) {
                        Text(
                            if (audioState.isWaterEjecting) "Ejecting... ${audioState.waterEjectSecondsLeft}s (Tap to Stop)"
                            else s.startWaterEjection
                        )
                    }
                }
            }

            item {
                SectionHeader(title = s.calibrationPresets)
            }

            items(presets, key = { it.id }) { preset ->
                PresetRowCard(
                    preset = preset,
                    onApply = { viewModel.applyPreset(preset) },
                    onDelete = if (!preset.builtIn) ({ viewModel.deleteCustomPreset(preset.id) }) else null
                )
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(s.savePreset) },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    label = { Text("Preset Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveCurrentStudioPreset(presetNameInput)
                    presetNameInput = ""
                    showSaveDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun OscilloscopeCanvas(
    samples: FloatArray,
    isPlaying: Boolean
) {
    val waveColor = if (isPlaying) ElectricCyan else MaterialTheme.colorScheme.outline
    val centerLineColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        drawLine(centerLineColor, Offset(0f, midY), Offset(w, midY), strokeWidth = 1.5f)
        if (samples.isNotEmpty()) {
            val path = Path()
            samples.forEachIndexed { idx, sample ->
                val x = (idx.toFloat() / (samples.size - 1).coerceAtLeast(1)) * w
                val y = midY - (sample * (h * 0.42f))
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = waveColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun PresetRowCard(
    preset: FrequencyPresetEntity,
    onApply: () -> Unit,
    onDelete: (() -> Unit)?
) {
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(preset.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${"%.0f".format(preset.frequencyHz)} Hz · ${preset.waveformName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = onApply) {
                    Text("Load")
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = LocalHeisStrings.current.delete)
                    }
                }
            }
        }
    }
}
