package com.example.heis

enum class DataSourceStatus(val labelEn: String, val labelFa: String) {
    VERIFIED_CATALOG("Verified Manufacturer Catalog", "کاتالوگ رسمی تاییدشده"),
    HYBRID_CATALOG_AND_AI("Verified Catalog + Gemini AI", "کاتالوگ رسمی + تحلیل جمنای"),
    GEMINI_AI_ESTIMATED("Gemini AI Estimated", "تخمین هوش مصنوعی جمنای"),
    MEASURED_HARDWARE("Measured Device Hardware", "سنجش واقعی سخت‌افزار"),
    UNKNOWN_GENERIC("Unverified / Generic Device", "نامشخص / متفرقه")
}

data class CatalogEarbudSpec(
    val catalogId: String,
    val manufacturer: String,
    val model: String,
    val productFamily: String,
    val matchTokens: List<String>,
    val bluetoothVersion: String,
    val codecs: List<String>,
    val drivers: String,
    val microphoneSpecs: String,
    val officialIpRating: String,
    val countryOfManufacture: String,
    val estimatedMsrpUsd: String,
    val gamingCapabilities: String,
    val expectedBtLatencyRangeMs: String,
    val flagshipSignatureNote: String
)

data class HeisIdentificationResult(
    val manufacturer: String,
    val model: String,
    val productFamily: String,
    val confidenceScore: Int,
    val dataSourceStatus: DataSourceStatus,
    val isVerifiedCatalogMatch: Boolean,
    val bluetoothVersion: String,
    val codecs: List<String>,
    val drivers: String,
    val microphoneSpecs: String,
    val officialIpRating: String,
    val ipRatingVerified: Boolean,
    val countryOfManufacture: String,
    val countryVerified: Boolean,
    val estimatedPriceUsd: String,
    val priceVerified: Boolean,
    val gamingCapabilities: String,
    val authenticityScore: Int,
    val authenticityVerdict: String,
    val authenticityCheckpoints: List<String>,
    val verifiedSummary: String,
    val estimatedSummary: String
)

data class BatteryHealthAssessment(
    val sampleCount: Int,
    val latestPercent: Int?,
    val drainRatePercentPerHour: Double?,
    val estimatedRemainingHours: Double?,
    val statusNote: String
)

data class GamingAudioProfile(
    val id: String,
    val gameName: String,
    val gameNameFa: String,
    val descriptionEn: String,
    val descriptionFa: String,
    val eqBandOffsetsDb: List<Int>, // 5 normalized bands: 60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz (-6..+6 dB)
    val bassBoostStrength: Int,     // 0..1000
    val voiceEnhancementGainMb: Int,// 0..1500 mB
    val focusFrequencyHz: Float
)

data class ComparisonResult(
    val deviceAName: String,
    val deviceBName: String,
    val summary: String,
    val winnerGaming: String,
    val winnerAcoustics: String,
    val winnerDurability: String
)
