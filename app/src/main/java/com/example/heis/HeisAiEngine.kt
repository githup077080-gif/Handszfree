package com.example.heis

import android.graphics.Bitmap
import android.util.Log
import com.example.bluetooth.BluetoothAudioDevice
import com.example.data.local.BatterySampleEntity
import com.example.data.local.DiagnosticReportEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import kotlin.math.log10
import kotlin.math.sqrt

private const val TAG = "HeisAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

object HeisAiEngine {

    private val identificationSchema = Schema.obj(
        properties = mapOf(
            "manufacturer" to Schema.string(description = "Brand or manufacturer name, or 'Unknown / Generic'"),
            "model" to Schema.string(description = "Specific earbud model name or generic description"),
            "productFamily" to Schema.string(description = "Product line or 'Generic TWS'"),
            "confidenceScore" to Schema.integer(description = "Confidence 0 to 100 based on visible markings/metadata"),
            "bluetoothVersion" to Schema.string(description = "Verified or estimated Bluetooth version, or 'Unknown'"),
            "codecs" to Schema.array(items = Schema.string(), description = "List of supported audio codecs"),
            "drivers" to Schema.string(description = "Driver architecture or 'Unknown / Unverified'"),
            "microphoneSpecs" to Schema.string(description = "Microphone configuration or 'Unknown / Unverified'"),
            "officialIpRating" to Schema.string(description = "Official IP rating ONLY if known, else 'Unknown / Unverified'"),
            "ipRatingVerified" to Schema.boolean(description = "True only if IP rating is officially known for an exact model"),
            "countryOfManufacture" to Schema.string(description = "Country of manufacture if known, else 'Unknown'"),
            "estimatedPriceUsd" to Schema.string(description = "Estimated retail price band or 'Unknown'"),
            "gamingCapabilities" to Schema.string(description = "Gaming latency & codec capability summary"),
            "authenticityScore" to Schema.integer(description = "Authenticity likelihood 0 to 100 based on visual/metadata cues"),
            "authenticityVerdict" to Schema.string(description = "Short authenticity assessment avoiding false certainty"),
            "authenticityCheckpoints" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 physical/software checkpoints to verify authenticity"
            ),
            "estimatedSummary" to Schema.string(description = "Concise engineering summary clearly marking any uncertainties")
        )
    )

    private val ipLookupSchema = Schema.obj(
        properties = mapOf(
            "deviceName" to Schema.string(),
            "officialIpRating" to Schema.string(description = "Official IP code or 'Unknown / Unverified'"),
            "isVerified" to Schema.boolean(),
            "details" to Schema.string()
        )
    )

    private val comparisonSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(),
            "winnerGaming" to Schema.string(),
            "winnerAcoustics" to Schema.string(),
            "winnerDurability" to Schema.string()
        )
    )

    private fun buildIdentificationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = identificationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildTextConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryIdModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildIdentificationConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackIdModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildIdentificationConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildTextConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTextConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryIpModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = ipLookupSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackIpModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = ipLookupSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val primaryCompareModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = comparisonSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackCompareModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = comparisonSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException || e is IOException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    internal fun mapAiExceptionMessage(e: Throwable): String {
        val raw = e.message.orEmpty().lowercase()
        val causeIo = generateSequence(e) { it.cause }.any { it is IOException }
        return when {
            e is IllegalStateException && ("firebaseapp" in raw || "not initialized" in raw) ->
                "HEIS AI is unavailable because Firebase is not configured in this build."
            e is QuotaExceededException || "quota" in raw || "429" in raw ->
                "AI service quota or rate limit reached. Please wait a moment and try again."
            e is RequestTimeoutException || e is TimeoutCancellationException ->
                "AI analysis timed out. Check your connection and retry."
            e is ContentBlockedException ->
                "AI request was blocked by safety filters. Please try a different image or description."
            e is ResponseStoppedException ->
                "AI response ended early before completing. Please retry."
            e is JSONException ->
                "HEIS AI returned malformed structured data. Please retry."
            e is ServerException && ("app check" in raw || "401" in raw || "403" in raw) ->
                "Firebase App Check verification failed for AI Logic. Verify App Check debug token or reCAPTCHA configuration."
            e is FirebaseAIException && ("network" in raw || "unable to resolve" in raw) ->
                "Network unavailable. Connect to the internet to run HEIS Cloud AI analysis."
            causeIo ->
                "Network connection failed while reaching Firebase AI. Check internet connectivity and retry."
            e is FirebaseAIException ->
                e.localizedMessage ?: "Firebase AI Logic request failed."
            else ->
                e.localizedMessage ?: "AI analysis failed."
        }
    }

    internal fun parseJsonObjectSafe(rawText: String): JSONObject {
        val cleaned = rawText.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (cleaned.isBlank()) {
            throw IllegalStateException("HEIS AI returned an empty response.")
        }
        return try {
            JSONObject(cleaned)
        } catch (e: JSONException) {
            throw IllegalStateException("HEIS AI returned malformed structured data.", e)
        }
    }

    private suspend fun <T> runWithFallback(
        primaryProvider: () -> GenerativeModel,
        fallbackProvider: () -> GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        return try {
            try {
                withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryProvider()) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model timed out; falling back", e)
                withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackProvider()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                Log.w(TAG, "Primary model transient failure; falling back", e)
                withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackProvider()) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val friendly = mapAiExceptionMessage(e)
            Log.e(TAG, "Firebase AI execution failed: $friendly", e)
            throw IllegalStateException(friendly, e)
        }
    }

    /**
     * Modules: EarbudsVisionAI + DeviceRecognitionAI + ProductKnowledgeEngine + AuthenticityAnalyzer
     */
    suspend fun identifyHardware(
        bitmap: Bitmap?,
        queryText: String,
        bluetoothDevice: BluetoothAudioDevice?
    ): HeisIdentificationResult {
        val catalogMatch = ProductKnowledgeEngine.findBestMatch(
            query = queryText,
            bluetoothDeviceName = bluetoothDevice?.name
        )

        val scaledBitmap = bitmap?.let { scaleBitmapForPayload(it) }
        val btContext = bluetoothDevice?.let {
            """
            Connected Bluetooth Metadata:
            - Advertised Name: ${it.name}
            - Type: ${it.deviceTypeLabel}
            - LE Audio Supported: ${it.supportsLeAudio}
            - Sample Rates: ${it.sampleRatesHz.joinToString().ifBlank { "Unknown" }}
            - Battery Reported by OS: ${it.batteryPercent?.let { b -> "$b%" } ?: "Unsupported"}
            """.trimIndent()
        } ?: "No Bluetooth device metadata attached."

        val catalogHint = catalogMatch?.let {
            "Matched Verified Catalog Record: ${it.manufacturer} ${it.model} (Official IP: ${it.officialIpRating}, BT: ${it.bluetoothVersion}, Codecs: ${it.codecs.joinToString()})."
        } ?: "No exact match in local verified catalog. Evaluate honestly; if generic/unknown, clearly mark fields as Unknown or Estimated."

        val prompt = content {
            if (scaledBitmap != null) {
                image(scaledBitmap)
            }
            text(
                """
                You are HEIS (Hybrid Earbuds Intelligence System). Analyze the provided earbud image (if any), user text clue, and Bluetooth metadata.
                User Clue / Markings: "${queryText.ifBlank { "None provided" }}"
                $btContext
                $catalogHint

                STRICT RULES:
                1. NEVER invent or fabricate specifications, IP ratings, prices, or authenticity guarantees.
                2. If the device is unknown or generic TWS, say "Unknown / Generic" and provide honest visual/category observations.
                3. For authenticityScore (0-100), evaluate visual build cues, markings, hinge/mesh/LED consistency, or metadata consistency; if no photo and limited metadata, keep authenticityScore conservative (<= 60) and state what physical checks are still needed.
                4. Return strict JSON matching the schema.
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback({ primaryIdModel }, { fallbackIdModel }) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val json = parseJsonObjectSafe(jsonText)
        val aiManufacturer = json.optString("manufacturer", "Unknown")
        val aiModel = json.optString("model", "Unknown Earbuds")
        val aiFamily = json.optString("productFamily", "Generic")
        val aiConfidence = json.optInt("confidenceScore", 50).coerceIn(0, 100)
        val aiCodecs = json.optJSONArray("codecs").toStringList()
        val aiCheckpoints = json.optJSONArray("authenticityCheckpoints").toStringList()

        // Hybrid merge: verified catalog overrides AI guesses for verified specs, with clear provenance!
        return if (catalogMatch != null) {
            HeisIdentificationResult(
                manufacturer = catalogMatch.manufacturer,
                model = catalogMatch.model,
                productFamily = catalogMatch.productFamily,
                confidenceScore = maxOf(aiConfidence, 88),
                dataSourceStatus = DataSourceStatus.HYBRID_CATALOG_AND_AI,
                isVerifiedCatalogMatch = true,
                bluetoothVersion = catalogMatch.bluetoothVersion,
                codecs = catalogMatch.codecs,
                drivers = catalogMatch.drivers,
                microphoneSpecs = catalogMatch.microphoneSpecs,
                officialIpRating = catalogMatch.officialIpRating,
                ipRatingVerified = true,
                countryOfManufacture = catalogMatch.countryOfManufacture,
                countryVerified = true,
                estimatedPriceUsd = catalogMatch.estimatedMsrpUsd,
                priceVerified = true,
                gamingCapabilities = catalogMatch.gamingCapabilities,
                authenticityScore = json.optInt("authenticityScore", 70).coerceIn(0, 100),
                authenticityVerdict = json.optString(
                    "authenticityVerdict",
                    "Catalog match found; verify physical serial markings & codec behavior."
                ),
                authenticityCheckpoints = aiCheckpoints.ifEmpty {
                    listOf(
                        "Inspect hinge alignment and laser-etched model number inside charging case lid",
                        "Verify official companion app recognition and firmware update check",
                        "Confirm expected codecs (${catalogMatch.codecs.joinToString()}) in Developer Options"
                    )
                },
                verifiedSummary = catalogMatch.flagshipSignatureNote,
                estimatedSummary = json.optString("estimatedSummary", "")
            )
        } else {
            val isGeneric = aiManufacturer.contains("unknown", ignoreCase = true) ||
                aiManufacturer.contains("generic", ignoreCase = true)
            HeisIdentificationResult(
                manufacturer = aiManufacturer,
                model = aiModel,
                productFamily = aiFamily,
                confidenceScore = aiConfidence,
                dataSourceStatus = if (isGeneric) DataSourceStatus.UNKNOWN_GENERIC else DataSourceStatus.GEMINI_AI_ESTIMATED,
                isVerifiedCatalogMatch = false,
                bluetoothVersion = json.optString("bluetoothVersion", "Unknown"),
                codecs = aiCodecs.ifEmpty { listOf("SBC / AAC (Standard Baseline)") },
                drivers = json.optString("drivers", "Unknown / Unverified"),
                microphoneSpecs = json.optString("microphoneSpecs", "Unknown / Unverified"),
                officialIpRating = json.optString("officialIpRating", "Unknown / Unverified"),
                ipRatingVerified = json.optBoolean("ipRatingVerified", false),
                countryOfManufacture = json.optString("countryOfManufacture", "Unknown"),
                countryVerified = false,
                estimatedPriceUsd = json.optString("estimatedPriceUsd", "Unknown"),
                priceVerified = false,
                gamingCapabilities = json.optString(
                    "gamingCapabilities",
                    "Standard Android Bluetooth latency (unverified)"
                ),
                authenticityScore = json.optInt("authenticityScore", 45).coerceIn(0, 100),
                authenticityVerdict = json.optString(
                    "authenticityVerdict",
                    "Not present in verified catalog; physical and codec inspection recommended."
                ),
                authenticityCheckpoints = aiCheckpoints.ifEmpty {
                    listOf(
                        "Check FCC ID / CE regulatory markings printed on charging case",
                        "Run Stereo Channel & Phase Test in Lab to confirm balanced drivers",
                        "Measure real Bluetooth tap latency in Diagnostic Lab"
                    )
                },
                verifiedSummary = "No exact verified manufacturer catalog entry matched.",
                estimatedSummary = json.optString("estimatedSummary", "")
            )
        }
    }

    /**
     * Module: ProductKnowledgeEngine — Official IP rating verification
     */
    suspend fun lookupOfficialIpRating(deviceName: String): Triple<String, Boolean, String> {
        val catalog = ProductKnowledgeEngine.findBestMatch(deviceName)
        if (catalog != null) {
            return Triple(
                catalog.officialIpRating,
                true,
                "Verified from HEIS manufacturer catalog (${catalog.manufacturer} ${catalog.model})."
            )
        }
        val prompt = """
            Look up the official manufacturer IP water/dust resistance rating for: "$deviceName".
            If an official IP rating is NOT confirmed or the device is generic/ambiguous, set officialIpRating to "Unknown / Unverified" and isVerified to false.
            Never fabricate an IP rating.
        """.trimIndent()

        val jsonText = runWithFallback({ primaryIpModel }, { fallbackIpModel }) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString()
        }
        val json = parseJsonObjectSafe(jsonText)
        return Triple(
            json.optString("officialIpRating", "Unknown / Unverified"),
            json.optBoolean("isVerified", false),
            json.optString("details", "Unverified model.")
        )
    }

    /**
     * Module: AudioDiagnosticEngine — Grounded AI analysis of real measured lab reports
     */
    suspend fun analyzeDiagnosticReport(report: DiagnosticReportEntity, languageCode: String): String {
        val langInstruction = if (languageCode == "fa") "Respond concisely in Persian (Farsi)." else "Respond concisely in English."
        val prompt = """
            You are HEIS AudioDiagnosticEngine. Analyze ONLY the following REAL measured hardware test metrics. Do NOT invent missing metrics.
            Device: ${report.deviceName}
            Left Channel Check: ${if (report.leftChannelOk) "Passed" else "Issue / Untested"}
            Right Channel Check: ${if (report.rightChannelOk) "Passed" else "Issue / Untested"}
            Stereo Phase Alignment: ${if (report.stereoPhaseOk) "In-Phase" else "Phase Issue / Untested"}
            Measured Mic Ambient Noise Floor: ${report.micNoiseFloorDbfs?.let { "%.1f dBFS".format(it) } ?: "Not measured"}
            Measured Audio-Visual Tap Latency: ${report.measuredLatencyMs?.let { "$it ms" } ?: "Not measured"}
            Battery Telemetry: ${report.batteryPercent?.let { "$it%" } ?: "Unsupported by OS/Device"}
            Official IP Rating: ${report.ipRatingOfficial}

            Provide:
            1. Overall Hardware Health Summary
            2. Actionable Acoustic / Care Recommendations based strictly on the measured values
            $langInstruction
        """.trimIndent()

        return runWithFallback({ primaryTextModel }, { fallbackTextModel }) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString().ifBlank { "No diagnostic summary generated." }
        }
    }

    /**
     * Module: ProductComparisonEngine
     */
    suspend fun compareCatalogOrSavedDevices(
        deviceASummary: String,
        deviceBSummary: String,
        deviceAName: String,
        deviceBName: String
    ): ComparisonResult {
        val prompt = """
            Compare these two earbuds objectively using only provided facts and verified audio knowledge. Do not invent specs.
            Device A ($deviceAName): $deviceASummary
            Device B ($deviceBName): $deviceBSummary
        """.trimIndent()

        val jsonText = runWithFallback({ primaryCompareModel }, { fallbackCompareModel }) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString()
        }
        val json = parseJsonObjectSafe(jsonText)
        return ComparisonResult(
            deviceAName = deviceAName,
            deviceBName = deviceBName,
            summary = json.optString("summary", "Comparison completed."),
            winnerGaming = json.optString("winnerGaming", "Tie / Depends on codec"),
            winnerAcoustics = json.optString("winnerAcoustics", "Tie"),
            winnerDurability = json.optString("winnerDurability", "Check IP ratings")
        )
    }

    /**
     * Module: BatteryIntelligence — Real drain & runtime estimation strictly from measured history
     */
    fun evaluateBatteryHistory(samples: List<BatterySampleEntity>): BatteryHealthAssessment {
        val valid = samples.filter { it.batteryPercent in 0..100 }.sortedBy { it.timestampMs }
        if (valid.isEmpty()) {
            return BatteryHealthAssessment(
                sampleCount = 0,
                latestPercent = null,
                drainRatePercentPerHour = null,
                estimatedRemainingHours = null,
                statusNote = "No battery telemetry recorded yet."
            )
        }
        val latest = valid.last()
        if (valid.size < 2) {
            return BatteryHealthAssessment(
                sampleCount = valid.size,
                latestPercent = latest.batteryPercent,
                drainRatePercentPerHour = null,
                estimatedRemainingHours = null,
                statusNote = "Need at least 2 samples across active listening to compute drain rate."
            )
        }
        val first = valid.first()
        val elapsedHours = (latest.timestampMs - first.timestampMs) / 3_600_000.0
        val dropPercent = first.batteryPercent - latest.batteryPercent

        return if (elapsedHours >= 0.05 && dropPercent > 0) {
            val ratePerHour = dropPercent / elapsedHours
            val remainingHours = latest.batteryPercent / ratePerHour
            BatteryHealthAssessment(
                sampleCount = valid.size,
                latestPercent = latest.batteryPercent,
                drainRatePercentPerHour = ratePerHour,
                estimatedRemainingHours = remainingHours,
                statusNote = "Measured across ${"%.1f".format(elapsedHours)} hr window."
            )
        } else {
            BatteryHealthAssessment(
                sampleCount = valid.size,
                latestPercent = latest.batteryPercent,
                drainRatePercentPerHour = null,
                estimatedRemainingHours = null,
                statusNote = "Battery has not drained enough across recorded samples to compute rate."
            )
        }
    }

    /**
     * Module: GamingAudioOptimizer — 4 Real EQ/DSP Profiles
     */
    val gamingProfiles: List<GamingAudioProfile> = listOf(
        GamingAudioProfile(
            id = "pubg_mobile",
            gameName = "PUBG Mobile",
            gameNameFa = "پابجی موبایل",
            descriptionEn = "Enhances 2–6 kHz footsteps & reload cues while taming low-end explosion mud.",
            descriptionFa = "تقویت صدای قدم و خشاب‌گذاری (۲ تا ۶ کیلوهرتز) و کنترل بیس انفجارها.",
            eqBandOffsetsDb = listOf(-2, 0, 2, 5, 3),
            bassBoostStrength = 180,
            voiceEnhancementGainMb = 650,
            focusFrequencyHz = 3600f
        ),
        GamingAudioProfile(
            id = "cod_mobile",
            gameName = "Call of Duty Mobile",
            gameNameFa = "کال آف دیوتی موبایل",
            descriptionEn = "Balances directional midrange gunfire transients with crisp spatial cues.",
            descriptionFa = "تعادل دقیق جهت‌یابی شلیک‌ها و شفافیت میانی صدا در درگیری‌های سریع.",
            eqBandOffsetsDb = listOf(-1, 1, 3, 4, 4),
            bassBoostStrength = 250,
            voiceEnhancementGainMb = 550,
            focusFrequencyHz = 4200f
        ),
        GamingAudioProfile(
            id = "minecraft",
            gameName = "Minecraft",
            gameNameFa = "ماینکرفت",
            descriptionEn = "Warm ambient clarity for cave audio cues, mob sounds, and team voice chat.",
            descriptionFa = "شفافیت صدای محیط، تشخیص جهت موجودات در غار و وضوح چت صوتی.",
            eqBandOffsetsDb = listOf(1, 2, 2, 2, 1),
            bassBoostStrength = 300,
            voiceEnhancementGainMb = 450,
            focusFrequencyHz = 1800f
        ),
        GamingAudioProfile(
            id = "general_gaming",
            gameName = "General Gaming",
            gameNameFa = "گیمینگ عمومی",
            descriptionEn = "Balanced V-shape clarity for action, racing, and voice comms.",
            descriptionFa = "تنظیم متعادل و پویا برای بازی‌های اکشن، مسابقه‌ای و مکالمه تیمی.",
            eqBandOffsetsDb = listOf(2, 1, 0, 3, 3),
            bassBoostStrength = 350,
            voiceEnhancementGainMb = 400,
            focusFrequencyHz = 2500f
        )
    )

    /**
     * Module: FrequencyAnalyzer — Real PCM frame analysis (RMS dBFS & Peak)
     */
    fun analyzePcmFrame(samples: ShortArray, length: Int): Pair<Float, Float> {
        if (length <= 0) return -90f to -90f
        var sumSq = 0.0
        var peak = 0
        for (i in 0 until length) {
            val s = samples[i].toInt()
            val absS = kotlin.math.abs(s)
            if (absS > peak) peak = absS
            sumSq += s.toDouble() * s.toDouble()
        }
        val rms = sqrt(sumSq / length)
        val rmsDbfs = if (rms > 1.0) (20.0 * log10(rms / 32767.0)).toFloat().coerceIn(-90f, 0f) else -90f
        val peakDbfs = if (peak > 1) (20.0 * log10(peak / 32767.0)).toFloat().coerceIn(-90f, 0f) else -90f
        return rmsDbfs to peakDbfs
    }

    private fun scaleBitmapForPayload(bitmap: Bitmap, maxDim: Int = 1024): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h)
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }
    }
}
