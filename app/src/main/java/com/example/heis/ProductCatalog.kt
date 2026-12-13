package com.example.heis

object ProductKnowledgeEngine {

    val verifiedCatalog: List<CatalogEarbudSpec> = listOf(
        CatalogEarbudSpec(
            catalogId = "apple_airpods_pro_2_usbc",
            manufacturer = "Apple",
            model = "AirPods Pro (2nd Gen, USB-C)",
            productFamily = "AirPods Pro",
            matchTokens = listOf("airpods pro", "a2931", "a3047", "a3048", "a2968", "mtjv3"),
            bluetoothVersion = "Bluetooth 5.3",
            codecs = listOf("AAC", "SBC"),
            drivers = "Custom high-excursion Apple driver + custom high dynamic range amplifier (H2 chip)",
            microphoneSpecs = "Dual beamforming microphones + inward-facing mic",
            officialIpRating = "IP54 (dust, sweat, and water resistant — earbuds & MagSafe case)",
            countryOfManufacture = "Vietnam / China (varies by production batch)",
            estimatedMsrpUsd = "$249 MSRP",
            gamingCapabilities = "Low-latency AAC on Apple ecosystem; ~140–180ms standard Bluetooth AAC on Android",
            expectedBtLatencyRangeMs = "140–200 ms",
            flagshipSignatureNote = "Adaptive Audio, Personalized Spatial Audio, H2 acoustic architecture."
        ),
        CatalogEarbudSpec(
            catalogId = "apple_airpods_4_anc",
            manufacturer = "Apple",
            model = "AirPods 4 with Active Noise Cancellation",
            productFamily = "AirPods",
            matchTokens = listOf("airpods 4", "a3056", "a3055", "a3057", "mxp93"),
            bluetoothVersion = "Bluetooth 5.3",
            codecs = listOf("AAC", "SBC"),
            drivers = "Custom high-excursion Apple driver (H2 chip)",
            microphoneSpecs = "Dual beamforming microphones + Voice Isolation",
            officialIpRating = "IP54 (dust, sweat, and water resistant)",
            countryOfManufacture = "Vietnam / China",
            estimatedMsrpUsd = "$179 MSRP",
            gamingCapabilities = "Standard AAC on Android (~150–210ms); open-ear ergonomic fit",
            expectedBtLatencyRangeMs = "150–210 ms",
            flagshipSignatureNote = "Open-ear design with H2 Active Noise Cancellation."
        ),
        CatalogEarbudSpec(
            catalogId = "sony_wf_1000xm5",
            manufacturer = "Sony",
            model = "WF-1000XM5",
            productFamily = "1000X Series",
            matchTokens = listOf("wf-1000xm5", "xm5", "yy2963"),
            bluetoothVersion = "Bluetooth 5.3 (LE Audio ready)",
            codecs = listOf("LDAC", "AAC", "SBC", "LC3"),
            drivers = "8.4mm Dynamic Driver X",
            microphoneSpecs = "3 mics per earbud + bone conduction sensor + AI DNN noise reduction",
            officialIpRating = "IPX4 (earbuds splash resistant; charging case not rated)",
            countryOfManufacture = "Malaysia / China",
            estimatedMsrpUsd = "$299 MSRP",
            gamingCapabilities = "LDAC high-bitrate (~200ms) or LC3 LE Audio low-latency on supported Android 13+ phones",
            expectedBtLatencyRangeMs = "90–210 ms",
            flagshipSignatureNote = "Integrated Processor V2 + HD Noise Cancelling Processor QN2e."
        ),
        CatalogEarbudSpec(
            catalogId = "sony_wf_1000xm4",
            manufacturer = "Sony",
            model = "WF-1000XM4",
            productFamily = "1000X Series",
            matchTokens = listOf("wf-1000xm4", "xm4", "yy2948"),
            bluetoothVersion = "Bluetooth 5.2",
            codecs = listOf("LDAC", "AAC", "SBC"),
            drivers = "6mm high-compliance dynamic driver",
            microphoneSpecs = "Dual beamforming mics + bone conduction sensor",
            officialIpRating = "IPX4 (earbuds only)",
            countryOfManufacture = "Malaysia / China",
            estimatedMsrpUsd = "$279 original MSRP (street ~$160–$200)",
            gamingCapabilities = "SBC/AAC (~160–220ms); LDAC prioritizes audio bitrate over gaming latency",
            expectedBtLatencyRangeMs = "160–240 ms",
            flagshipSignatureNote = "Sony V1 integrated processor with foam noise isolation tips."
        ),
        CatalogEarbudSpec(
            catalogId = "samsung_galaxy_buds3_pro",
            manufacturer = "Samsung",
            model = "Galaxy Buds3 Pro",
            productFamily = "Galaxy Buds",
            matchTokens = listOf("buds3 pro", "buds 3 pro", "sm-r630"),
            bluetoothVersion = "Bluetooth 5.4 (LE Audio / Auracast)",
            codecs = listOf("SSC UHQ", "SSC", "AAC", "SBC"),
            drivers = "2-way Dual Amp: 10.5mm Dynamic Woofer + 6.1mm Planar Tweeter",
            microphoneSpecs = "3 mics per bud + VPU (Voice Pickup Unit)",
            officialIpRating = "IP57 (dust & water immersion up to 1m for 30 min — earbuds)",
            countryOfManufacture = "Vietnam",
            estimatedMsrpUsd = "$249 MSRP",
            gamingCapabilities = "Samsung Seamless Codec + Galaxy Gaming Mode (~80–120ms on Galaxy; ~160ms standard)",
            expectedBtLatencyRangeMs = "85–170 ms",
            flagshipSignatureNote = "Blade-style stem with dual-amp planar/dynamic hybrid acoustics."
        ),
        CatalogEarbudSpec(
            catalogId = "samsung_galaxy_buds2_pro",
            manufacturer = "Samsung",
            model = "Galaxy Buds2 Pro",
            productFamily = "Galaxy Buds",
            matchTokens = listOf("buds2 pro", "buds 2 pro", "sm-r510"),
            bluetoothVersion = "Bluetooth 5.3 (LE Audio / Auracast)",
            codecs = listOf("SSC HiFi", "AAC", "SBC"),
            drivers = "Coaxial 2-way: 10mm Woofer + 5.3mm Tweeter",
            microphoneSpecs = "3 high-SNR mics per earbud + VPU",
            officialIpRating = "IPX7 (earbuds water immersion up to 1m for 30 min)",
            countryOfManufacture = "Vietnam",
            estimatedMsrpUsd = "$229 original MSRP (street ~$110–$160)",
            gamingCapabilities = "24-bit SSC on Samsung devices + Gaming Mode; standard AAC/SBC on other Androids",
            expectedBtLatencyRangeMs = "95–180 ms",
            flagshipSignatureNote = "Compact 2-way coaxial driver design with IPX7 waterproofing."
        ),
        CatalogEarbudSpec(
            catalogId = "bose_qc_ultra_earbuds",
            manufacturer = "Bose",
            model = "QuietComfort Ultra Earbuds",
            productFamily = "QuietComfort",
            matchTokens = listOf("quietcomfort ultra", "qc ultra", "bose qc"),
            bluetoothVersion = "Bluetooth 5.3",
            codecs = listOf("aptX Adaptive", "AAC", "SBC"),
            drivers = "Custom Bose single dynamic acoustic package + CustomTune calibration",
            microphoneSpecs = "4 mics per earbud with dynamic wind/noise rejection",
            officialIpRating = "IPX4 (sweat and weather resistant)",
            countryOfManufacture = "China",
            estimatedMsrpUsd = "$299 MSRP",
            gamingCapabilities = "Snapdragon Sound aptX Adaptive low-latency support (~80–110ms on compatible phones)",
            expectedBtLatencyRangeMs = "85–180 ms",
            flagshipSignatureNote = "Class-leading CustomTune ANC with Snapdragon Sound."
        ),
        CatalogEarbudSpec(
            catalogId = "sennheiser_mtw4",
            manufacturer = "Sennheiser",
            model = "Momentum True Wireless 4",
            productFamily = "Momentum",
            matchTokens = listOf("momentum true wireless 4", "mtw4", "sennheiser momentum 4"),
            bluetoothVersion = "Bluetooth 5.4 (LE Audio / Auracast)",
            codecs = listOf("aptX Lossless", "aptX Adaptive", "LC3", "AAC", "SBC"),
            drivers = "7mm TrueResponse dynamic transducer",
            microphoneSpecs = "3-mic beamforming array per side (6 total)",
            officialIpRating = "IP54 (dust and splash resistant — earbuds)",
            countryOfManufacture = "China (designed in Germany)",
            estimatedMsrpUsd = "$299 MSRP",
            gamingCapabilities = "aptX Adaptive Low Latency & LC3 LE Audio (~70–110ms on Qualcomm Snapdragon Sound)",
            expectedBtLatencyRangeMs = "70–160 ms",
            flagshipSignatureNote = "Qualcomm S5 Sound Gen 2 platform with Auracast & aptX Lossless."
        ),
        CatalogEarbudSpec(
            catalogId = "soundcore_liberty_4_nc",
            manufacturer = "Anker Soundcore",
            model = "Liberty 4 NC",
            productFamily = "Liberty",
            matchTokens = listOf("liberty 4 nc", "soundcore liberty 4", "a3947"),
            bluetoothVersion = "Bluetooth 5.3",
            codecs = listOf("LDAC", "AAC", "SBC"),
            drivers = "11mm custom-tuned dynamic driver",
            microphoneSpecs = "6-mic AI uplink noise reduction",
            officialIpRating = "IPX4 (water resistant)",
            countryOfManufacture = "China",
            estimatedMsrpUsd = "$99 MSRP",
            gamingCapabilities = "Soundcore App Gaming Mode lowers SBC/AAC buffering (~100–140ms)",
            expectedBtLatencyRangeMs = "100–180 ms",
            flagshipSignatureNote = "High-value LDAC ANC earbuds with 11mm bass-rich dynamic driver."
        ),
        CatalogEarbudSpec(
            catalogId = "nothing_ear_a",
            manufacturer = "Nothing",
            model = "Ear (a)",
            productFamily = "Nothing Ear",
            matchTokens = listOf("nothing ear (a)", "nothing ear a", "b162"),
            bluetoothVersion = "Bluetooth 5.3",
            codecs = listOf("LDAC", "AAC", "SBC"),
            drivers = "11mm dynamic driver (PMI + TPU diaphragm)",
            microphoneSpecs = "3 mics per bud + Clear Voice Technology",
            officialIpRating = "IP54 (earbuds) / IPX2 (case)",
            countryOfManufacture = "China",
            estimatedMsrpUsd = "$99 MSRP",
            gamingCapabilities = "Low Lag Mode (<120ms end-to-end on supported links)",
            expectedBtLatencyRangeMs = "110–175 ms",
            flagshipSignatureNote = "Transparent industrial stem housing with LDAC & 45dB ANC."
        ),
        CatalogEarbudSpec(
            catalogId = "xiaomi_redmi_buds_5_pro",
            manufacturer = "Xiaomi",
            model = "Redmi Buds 5 Pro",
            productFamily = "Redmi Buds",
            matchTokens = listOf("redmi buds 5 pro", "m2317e1"),
            bluetoothVersion = "Bluetooth 5.3",
            codecs = listOf("LDAC", "AAC", "SBC"),
            drivers = "Coaxial dual driver: 11mm titanium woofer + 10mm piezoelectric ceramic tweeter",
            microphoneSpecs = "3 mics + AI anti-wind noise cancellation",
            officialIpRating = "IP54 (dust and splash resistant — earbuds)",
            countryOfManufacture = "China",
            estimatedMsrpUsd = "$69–$79 MSRP",
            gamingCapabilities = "Dedicated 49ms Ultra-Low Latency wireless mode (on Xiaomi/HyperOS SBC/LHDC)",
            expectedBtLatencyRangeMs = "60–170 ms",
            flagshipSignatureNote = "Coaxial ceramic tweeter + titanium woofer architecture."
        ),
        CatalogEarbudSpec(
            catalogId = "huawei_freebuds_pro_3",
            manufacturer = "Huawei",
            model = "FreeBuds Pro 3",
            productFamily = "FreeBuds",
            matchTokens = listOf("freebuds pro 3", "t0018"),
            bluetoothVersion = "Bluetooth 5.2",
            codecs = listOf("L2HC 2.0", "LDAC", "AAC", "SBC"),
            drivers = "Ultra-hearing Dual Driver (11mm quad-magnet dynamic + planar tweeter)",
            microphoneSpecs = "3 mics + bone conduction VPU (Pure Voice 2.0)",
            officialIpRating = "IP54 (dust and splash resistant — earbuds)",
            countryOfManufacture = "China",
            estimatedMsrpUsd = "$199–$219 MSRP",
            gamingCapabilities = "Low-latency mode (~90–150ms); bone-conduction call clarity",
            expectedBtLatencyRangeMs = "95–180 ms",
            flagshipSignatureNote = "Kirin A2 acoustic pipeline with Hi-Res LDAC & L2HC."
        )
    )

    fun findBestMatch(query: String, bluetoothDeviceName: String? = null): CatalogEarbudSpec? {
        val combined = listOfNotNull(query, bluetoothDeviceName)
            .joinToString(" ")
            .lowercase()
            .trim()
        if (combined.isBlank()) return null

        return verifiedCatalog.firstOrNull { spec ->
            spec.matchTokens.any { token -> combined.contains(token) } ||
                combined.contains(spec.model.lowercase())
        }
    }
}
