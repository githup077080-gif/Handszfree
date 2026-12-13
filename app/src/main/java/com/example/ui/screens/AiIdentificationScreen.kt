package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.heis.ComparisonResult
import com.example.heis.DataSourceStatus
import com.example.heis.HeisIdentificationResult
import com.example.ui.AiTaskState
import com.example.ui.HendzfreeViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.ProvenanceBadge
import com.example.ui.components.SectionHeader
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalHeisStrings
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiIdentificationScreen(
    viewModel: HendzfreeViewModel,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val s = LocalHeisStrings.current
    val context = LocalContext.current
    val prefill by viewModel.prefillIdentifyQuery.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedAndConnectedDevices.collectAsStateWithLifecycle()
    val idState by viewModel.identificationState.collectAsStateWithLifecycle()
    val isSaved by viewModel.deviceSavedFlag.collectAsStateWithLifecycle()
    val compareState by viewModel.comparisonState.collectAsStateWithLifecycle()

    var queryText by remember { mutableStateOf("") }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(prefill) {
        if (prefill.isNotBlank() && queryText.isBlank()) {
            queryText = prefill
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            selectedBitmap = decodeBitmapFromUri(context, it)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            pendingCameraUri?.let { uri ->
                selectedBitmap = decodeBitmapFromUri(context, uri)
            }
        }
    }

    val comparisonOptions = remember(pairedDevices, idState) {
        viewModel.buildComparisonOptions()
    }
    var selectedA by remember(comparisonOptions) { mutableStateOf(comparisonOptions.firstOrNull()?.first ?: "") }
    var selectedB by remember(comparisonOptions) { mutableStateOf(comparisonOptions.getOrNull(1)?.first ?: "") }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(title = s.navIdentify, subtitle = s.idHeaderSubtitle)
            }

            item {
                GlassCard(highlighted = true) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("pick_earbud_photo_btn")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.pickPhoto)
                        }

                        FilledTonalButton(
                            onClick = {
                                val dir = File(context.cacheDir, "captures").apply { mkdirs() }
                                val file = File(dir, "heis_${System.currentTimeMillis()}.jpg")
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    file
                                )
                                pendingCameraUri = uri
                                cameraLauncher.launch(uri)
                            },
                            modifier = Modifier.testTag("camera_earbud_photo_btn")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.takePhoto)
                        }

                        if (pairedDevices.isNotEmpty()) {
                            AssistChip(
                                onClick = { queryText = pairedDevices.first().name },
                                label = { Text("${s.useConnectedDevice}: ${pairedDevices.first().name}") }
                            )
                        }
                    }

                    selectedBitmap?.let { bmp ->
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Selected earbud image",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(MaterialTheme.shapes.medium),
                                contentScale = ContentScale.Crop
                            )
                            FilledTonalButton(
                                onClick = { selectedBitmap = null },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = s.clearPhoto, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(s.clearPhoto)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = queryText,
                        onValueChange = { queryText = it },
                        label = { Text(s.modelOrClueLabel) },
                        placeholder = { Text(s.modelOrClueHint) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("heis_query_input"),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            viewModel.identifyEarbuds(
                                bitmap = selectedBitmap,
                                queryText = queryText,
                                activeDevice = pairedDevices.firstOrNull { it.isActiveAudioRoute || it.isConnected }
                            )
                        },
                        enabled = idState !is AiTaskState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("run_heis_analysis_btn")
                    ) {
                        if (idState is AiTaskState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(s.analyzingHardware)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(s.runHeisAnalysis)
                        }
                    }
                }
            }

            when (val state = idState) {
                is AiTaskState.Idle -> {}
                is AiTaskState.Loading -> {
                    item {
                        GlassCard {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(s.analyzingHardware, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                is AiTaskState.Error -> {
                    item {
                        GlassCard(accentColor = MaterialTheme.colorScheme.error, highlighted = true) {
                            Text(
                                text = "${s.errorPrefix}: ${state.message}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                is AiTaskState.Success -> {
                    item {
                        IdentificationDossierCard(
                            result = state.data,
                            language = language,
                            isSaved = isSaved,
                            onSave = { viewModel.saveCurrentIdentificationToLocker() }
                        )
                    }
                }
            }

            item {
                SectionHeader(title = s.compareDevices)
            }

            item {
                ComparisonCard(
                    options = comparisonOptions,
                    selectedA = selectedA,
                    selectedB = selectedB,
                    onSelectA = { selectedA = it },
                    onSelectB = { selectedB = it },
                    compareState = compareState,
                    onCompare = { viewModel.compareDevices(selectedA, selectedB) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdentificationDossierCard(
    result: HeisIdentificationResult,
    language: AppLanguage,
    isSaved: Boolean,
    onSave: () -> Unit
) {
    val s = LocalHeisStrings.current
    val sourceLabel = if (language == AppLanguage.FA) result.dataSourceStatus.labelFa else result.dataSourceStatus.labelEn
    val isUnknown = result.dataSourceStatus == DataSourceStatus.UNKNOWN_GENERIC

    GlassCard(highlighted = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(s.manufacturerModel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text("${result.manufacturer} ${result.model}", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "${s.productFamily}: ${result.productFamily}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ProvenanceBadge(
                label = when {
                    result.isVerifiedCatalogMatch -> s.verifiedBadge
                    isUnknown -> s.unknownBadge
                    else -> s.estimatedBadge
                },
                isVerified = result.isVerifiedCatalogMatch,
                isUnknown = isUnknown
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "${s.dataSourceLabel}: $sourceLabel · ${s.confidenceScore}: ${result.confidenceScore}%",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { result.confidenceScore / 100f },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))
        SpecProvenanceRow(s.btAndCodecs, "${result.bluetoothVersion} · ${result.codecs.joinToString()}", result.isVerifiedCatalogMatch)
        SpecProvenanceRow(s.driversAndAcoustics, result.drivers, result.isVerifiedCatalogMatch)
        SpecProvenanceRow(s.micAndGaming, "${result.microphoneSpecs}\n${result.gamingCapabilities}", result.isVerifiedCatalogMatch)
        SpecProvenanceRow(s.ipRatingLookup, result.officialIpRating, result.ipRatingVerified)
        SpecProvenanceRow(s.countryOfManufacture, result.countryOfManufacture, result.countryVerified)
        SpecProvenanceRow(s.estimatedPrice, result.estimatedPriceUsd, result.priceVerified)

        Spacer(modifier = Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("${s.authenticityAnalysis}: ${result.authenticityScore}%", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(result.authenticityVerdict, style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(6.dp))
        result.authenticityCheckpoints.forEach { cp ->
            Text("• $cp", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (result.verifiedSummary.isNotBlank() || result.estimatedSummary.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = listOf(result.verifiedSummary, result.estimatedSummary).filter { it.isNotBlank() }.joinToString("\n"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = onSave,
            enabled = !isSaved,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_identified_device_btn")
        ) {
            Icon(
                imageVector = if (isSaved) Icons.Default.BookmarkAdded else Icons.Default.BookmarkBorder,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isSaved) s.savedToLocker else s.saveToLocker)
        }
    }
}

@Composable
private fun SpecProvenanceRow(
    title: String,
    value: String,
    isVerified: Boolean
) {
    val s = LocalHeisStrings.current
    Column(modifier = Modifier.padding(vertical = 5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            ProvenanceBadge(
                label = if (isVerified) s.verifiedBadge else s.estimatedBadge,
                isVerified = isVerified
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ComparisonCard(
    options: List<Triple<String, String, String>>,
    selectedA: String,
    selectedB: String,
    onSelectA: (String) -> Unit,
    onSelectB: (String) -> Unit,
    compareState: AiTaskState<ComparisonResult>,
    onCompare: () -> Unit
) {
    val s = LocalHeisStrings.current
    var expandA by remember { mutableStateOf(false) }
    var expandB by remember { mutableStateOf(false) }
    val nameA = options.firstOrNull { it.first == selectedA }?.second ?: s.selectDeviceA
    val nameB = options.firstOrNull { it.first == selectedB }?.second ?: s.selectDeviceB

    GlassCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.weight(1f)) {
                OutlinedButton(onClick = { expandA = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(nameA, maxLines = 1)
                }
                DropdownMenu(expanded = expandA, onDismissRequest = { expandA = false }) {
                    options.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(item.second) },
                            onClick = {
                                onSelectA(item.first)
                                expandA = false
                            }
                        )
                    }
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                OutlinedButton(onClick = { expandB = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(nameB, maxLines = 1)
                }
                DropdownMenu(expanded = expandB, onDismissRequest = { expandB = false }) {
                    options.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(item.second) },
                            onClick = {
                                onSelectB(item.first)
                                expandB = false
                            }
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        FilledTonalButton(
            onClick = onCompare,
            enabled = selectedA.isNotBlank() && selectedB.isNotBlank() && compareState !is AiTaskState.Loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(s.runComparison)
        }

        when (compareState) {
            is AiTaskState.Loading -> {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            is AiTaskState.Error -> {
                Spacer(modifier = Modifier.height(8.dp))
                Text(compareState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            is AiTaskState.Success -> {
                val res = compareState.data
                Spacer(modifier = Modifier.height(10.dp))
                Text(res.summary, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Gaming: ${res.winnerGaming}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("Acoustics: ${res.winnerAcoustics}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("Durability: ${res.winnerDurability}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            is AiTaskState.Idle -> {}
        }
    }
}

private fun decodeBitmapFromUri(context: android.content.Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    } catch (_: Exception) {
        null
    }
}
