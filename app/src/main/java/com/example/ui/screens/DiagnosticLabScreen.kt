package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.example.audio.MicrophoneLabEngine
import com.example.audio.StereoRoute
import com.example.data.local.BatterySampleEntity
import com.example.data.local.DiagnosticReportEntity
import com.example.ui.AiTaskState
import com.example.ui.HendzfreeViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionHeader
import com.example.ui.i18n.LocalHeisStrings
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSignal
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagnosticLabScreen(
    viewModel: HendzfreeViewModel,
    micLabEngine: MicrophoneLabEngine,
    modifier: Modifier = Modifier
) {
    val s = LocalHeisStrings.current
    val pairedDevices by viewModel.pairedAndConnectedDevices.collectAsStateWithLifecycle()
    val capabilities by viewModel.hardwareCapabilities.collectAsStateWithLifecycle()
    val labState by viewModel.labState.collectAsStateWithLifecycle()
    val micState by viewModel.micLabState.collectAsStateWithLifecycle()
    val batterySamples by viewModel.batterySamples.collectAsStateWithLifecycle()
    val batteryAssessment by viewModel.batteryAssessment.collectAsStateWithLifecycle()
    val reports by viewModel.diagnosticReports.collectAsStateWithLifecycle()
    val aiAdviceState by viewModel.labAiAdviceState.collectAsStateWithLifecycle()

    val activeDevice = pairedDevices.firstOrNull { it.isActiveAudioRoute || it.isConnected }
    var deviceNameInput by remember(labState.selectedDeviceName, activeDevice?.name) {
        mutableStateOf(
            labState.selectedDeviceName.ifBlank { activeDevice?.name ?: capabilities.activeRouteName }
        )
    }
    var hasMicPermission by remember { mutableStateOf(micLabEngine.hasRecordPermission()) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) viewModel.startMicCapture()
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
                SectionHeader(title = s.navLab, subtitle = s.labHeaderSubtitle)
            }

            // Target Device & Official IP Rating Lookup
            item {
                GlassCard(highlighted = true) {
                    OutlinedTextField(
                        value = deviceNameInput,
                        onValueChange = {
                            deviceNameInput = it
                            viewModel.setLabDeviceName(it)
                        },
                        label = { Text("Active / Target Earbuds") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.ipRatingLookup, style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = labState.officialIpRating,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (labState.ipLookupDetail.isNotBlank()) {
                                Text(
                                    text = labState.ipLookupDetail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { viewModel.lookupOfficialIpRating(deviceNameInput) },
                            modifier = Modifier.testTag("lookup_ip_rating_btn")
                        ) {
                            Icon(Icons.Default.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Verify IP")
                        }
                    }
                }
            }

            // Battery Consumption & Runtime Intelligence
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(s.batteryTelemetry, style = MaterialTheme.typography.titleMedium)
                        }
                        FilledTonalButton(
                            onClick = { viewModel.recordRealBatterySample(activeDevice) },
                            enabled = activeDevice?.batteryPercent != null,
                            modifier = Modifier.testTag("record_battery_sample_btn")
                        ) {
                            Text(s.recordBatterySample)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = activeDevice?.batteryPercent?.let { "Live OS Telemetry: $it%" }
                            ?: "${s.batteryLabel}: ${s.batteryUnavailable}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (batteryAssessment.estimatedRemainingHours != null) {
                            "${s.batteryRuntimeEstimate}: ~${"%.1f".format(batteryAssessment.estimatedRemainingHours)} h (${"%.1f".format(batteryAssessment.drainRatePercentPerHour)}%/hr)"
                        } else {
                            s.insufficientBatteryHistory
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (batteryAssessment.estimatedRemainingHours != null) EmeraldSignal else AmberCaution
                    )
                    if (batterySamples.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        BatteryHistoryChart(samples = batterySamples)
                    }
                }
            }

            // Stereo Channel & Phase Check
            item {
                GlassCard {
                    Text(s.channelPhaseTest, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { viewModel.playLabChannelTest(StereoRoute.LEFT, 440f) },
                            modifier = Modifier.testTag("lab_test_left_btn")
                        ) {
                            if (labState.leftChannelOk) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldSignal)
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(s.testLeft)
                        }
                        FilledTonalButton(
                            onClick = { viewModel.playLabChannelTest(StereoRoute.RIGHT, 587f) },
                            modifier = Modifier.testTag("lab_test_right_btn")
                        ) {
                            if (labState.rightChannelOk) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldSignal)
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(s.testRight)
                        }
                        FilledTonalButton(
                            onClick = { viewModel.playLabChannelTest(StereoRoute.BOTH, 500f, invertedPhase = false) },
                            modifier = Modifier.testTag("lab_test_phase_btn")
                        ) {
                            if (labState.stereoPhaseOk) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldSignal)
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(s.testStereoPhase)
                        }
                        OutlinedButton(
                            onClick = { viewModel.playLabChannelTest(StereoRoute.BOTH, 500f, invertedPhase = true) }
                        ) {
                            Text(s.testInvertedPhase)
                        }
                    }
                }
            }

            // Microphone & Ambient Noise Floor (AudioRecord)
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.micNoiseTest, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (!hasMicPermission) {
                        Text(
                            text = s.lab_mic_permission_needed_text(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            modifier = Modifier.testTag("grant_mic_permission_btn")
                        ) {
                            Text(s.grantMicPermission)
                        }
                    } else {
                        val normalizedMeter = ((micState.rmsDbfs + 90f) / 90f).coerceIn(0f, 1f)
                        Text(
                            text = "RMS: ${"%.1f".format(micState.rmsDbfs)} dBFS · Peak: ${"%.1f".format(micState.peakDbfs)} dBFS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { normalizedMeter },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        )
                        micState.errorMessage?.let { err ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (micState.isCapturing) viewModel.stopMicCapture()
                                    else viewModel.startMicCapture()
                                },
                                modifier = Modifier.testTag("mic_capture_toggle_btn")
                            ) {
                                Icon(
                                    imageVector = if (micState.isCapturing) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (micState.isCapturing) "Stop (4s)" else "Capture 4s")
                            }
                            FilledTonalButton(
                                onClick = { viewModel.playMicLoopback() },
                                enabled = micState.hasRecordedSample && !micState.isPlayingLoopback
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (micState.isPlayingLoopback) "Playing..." else "Loopback")
                            }
                        }
                    }
                }
            }

            // Audio-Visual Tap Latency & Route Stability
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.latencyTapTest, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${s.connectionStabilityTest}: ${capabilities.activeRouteType} · ${capabilities.activeCodecHint}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    labState.measuredLatencyMs?.let { ms ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Measured Average Latency: $ms ms",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (labState.isLatencyRunning) {
                        Text(
                            text = "Step ${labState.latencyStepIndex} / ${labState.latencyTotalSteps}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { viewModel.registerLatencyTap() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (labState.latencyBeepPromptActive) EmeraldSignal else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("tap_on_beep_btn")
                        ) {
                            Text(
                                text = if (labState.latencyBeepPromptActive) "${s.tapOnBeep}!" else "Listen for beep...",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = { viewModel.startLatencyTapTest() },
                            modifier = Modifier.testTag("start_latency_test_btn")
                        ) {
                            Text(s.startLatencyTest)
                        }
                    }
                }
            }

            // Save & Run HEIS AI Lab Advisor
            item {
                Button(
                    onClick = { viewModel.saveAndAnalyzeDiagnosticReport(activeDevice) },
                    enabled = aiAdviceState !is AiTaskState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_analyze_lab_btn")
                ) {
                    if (aiAdviceState is AiTaskState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("HEIS Analyzing...")
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.runAiLabAdvisor)
                    }
                }
            }

            when (val ai = aiAdviceState) {
                is AiTaskState.Success -> {
                    item {
                        GlassCard(highlighted = true) {
                            Text("HEIS Diagnostic Summary", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(ai.data, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                is AiTaskState.Error -> {
                    item {
                        GlassCard(accentColor = MaterialTheme.colorScheme.error, highlighted = true) {
                            Text(ai.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                else -> {}
            }

            item {
                SectionHeader(title = s.diagnosticHistory)
            }

            if (reports.isEmpty()) {
                item {
                    GlassCard {
                        Text(s.noDiagnosticHistory, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(reports, key = { it.id }) { report ->
                    DiagnosticReportCard(report = report)
                }
            }
        }
    }
}

@Composable
private fun com.example.ui.i18n.HeisStrings.lab_mic_permission_needed_text(): String =
    if (this.navLab == "آزمایشگاه")
        "برای سنجش واقعی نویز محیط و تست برگشت صدا، دسترسی میکروفون را فعال کنید."
    else
        "Enable Microphone permission to measure real ambient noise floor (dBFS) and test 4s audio loopback."

@Composable
private fun BatteryHistoryChart(samples: List<BatterySampleEntity>) {
    val lineColor = ElectricCyan
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .padding(vertical = 4.dp)
    ) {
        val w = size.width
        val h = size.height
        // Grid lines 0%, 50%, 100%
        listOf(0f, 0.5f, 1f).forEach { frac ->
            val y = h * frac
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
        }
        val pts = samples.takeLast(20)
        if (pts.size == 1) {
            val y = h * (1f - (pts[0].batteryPercent / 100f))
            drawCircle(lineColor, radius = 8f, center = Offset(w / 2f, y))
        } else if (pts.size > 1) {
            val path = Path()
            pts.forEachIndexed { idx, sample ->
                val x = (idx.toFloat() / (pts.size - 1)) * w
                val y = h * (1f - (sample.batteryPercent / 100f)).coerceIn(0f, 1f)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                drawCircle(lineColor, radius = 5f, center = Offset(x, y))
            }
            drawPath(path, color = lineColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun DiagnosticReportCard(report: DiagnosticReportEntity) {
    val dateLabel = remember(report.createdAtMs) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(report.createdAtMs))
    }
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(report.deviceName, style = MaterialTheme.typography.titleMedium)
            Text(dateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProvenanceBadge(
                label = "L:${if (report.leftChannelOk) "OK" else "-"} R:${if (report.rightChannelOk) "OK" else "-"}",
                isVerified = report.leftChannelOk && report.rightChannelOk
            )
            report.measuredLatencyMs?.let {
                ProvenanceBadge(label = "${it}ms", isVerified = it < 180)
            }
            report.micNoiseFloorDbfs?.let {
                ProvenanceBadge(label = "${"%.0f".format(it)}dBFS", isVerified = true)
            }
        }
        if (report.aiSummary.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(report.aiSummary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
