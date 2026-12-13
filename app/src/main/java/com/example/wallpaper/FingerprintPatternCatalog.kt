package com.example.wallpaper

import kotlin.math.abs
import kotlin.random.Random

enum class FingerprintFamily(val label: String) {
    RADIAL_LOOP("Radial Loop"),
    SACRED_MANDALA("Sacred Mandala"),
    CYBER_CIRCUIT("Cyber Circuit"),
    COSMIC_VORTEX("Cosmic Vortex"),
    AURORA_RIBBON("Aurora Ribbon"),
    PRISM_GEOMETRY("Prism Geometry")
}

enum class ColorEffectMode(val label: String, val subtitle: String) {
    SINGLE_COLOR("Single Color", "Pure focused neon glow"),
    DUAL_COLOR("Dual Color", "Twin harmonic neon blend"),
    GRADIENT("Gradient Sweep", "Smooth multi-stop gradient"),
    RAINBOW_MULTICOLOR("Rainbow", "Flowing prismatic spectrum"),
    SPECTRUM_COMBINATION("Spectrum Matrix", "Custom HSV + background fusion")
}

enum class BackgroundLightingTheme(val label: String, val baseHue: Float, val secondaryHue: Float, val deepHex: Long) {
    COSMIC_VIOLET("Cosmic Violet", 272f, 322f, 0xFF0A0418L),
    DEEP_OBSIDIAN("Deep Obsidian", 215f, 255f, 0xFF05070FL),
    MIDNIGHT_CYAN("Midnight Cyan", 190f, 225f, 0xFF030D1AL),
    AURORA_ROSE("Aurora Rose", 330f, 285f, 0xFF150418L),
    SOLAR_AMBER("Solar Amber", 32f, 355f, 0xFF140905L),
    EMERALD_ABYSS("Emerald Abyss", 155f, 195f, 0xFF03140EL),
    CUSTOM_HUE("Custom Hue", 260f, 300f, 0xFF090616L)
}

data class FingerprintPatternSpec(
    val id: Int,
    val name: String,
    val family: FingerprintFamily,
    val ridgeCount: Int,
    val symmetryFold: Int,
    val whorlTwist: Float,
    val harmonicFreqA: Float,
    val harmonicFreqB: Float,
    val ridgeBreakDensity: Float,
    val eccentricity: Float,
    val particleOrbitStyle: Int,
    val haloRingStyle: Int
)

data class FingerprintWallpaperConfig(
    val voiceLockAutomationEnabled: Boolean = false,
    val wakeScreenByVoiceEnabled: Boolean = false,
    val swipeAutomationEnabled: Boolean = false,
    val openDgAiAfterUnlockEnabled: Boolean = true,
    val fingerprintAnimationEnabled: Boolean = true,
    val fingerprintDesignChangeEnabled: Boolean = true,
    val randomDesignMode: Boolean = true,
    val autoWallpaperChangeEnabled: Boolean = true,
    val wallpaperIntervalSeconds: Int = 90,
    val patternVariationSeconds: Int = 4,
    val animationSpeed: Float = 1.0f,
    val fingerprintSizeScale: Float = 1.0f,
    val fingerprintVerticalPosition: Float = 0.54f,
    val colorEffectMode: ColorEffectMode = ColorEffectMode.RAINBOW_MULTICOLOR,
    val fingerprintHue: Float = 192f,
    val fingerprintSecondaryHue: Float = 308f,
    val backgroundLightingTheme: BackgroundLightingTheme = BackgroundLightingTheme.COSMIC_VIOLET,
    val backgroundHue: Float = 272f,
    val currentPatternId: Int = 0,
    val currentWallpaperId: Int = 0,
    val showFingerprintOverlay: Boolean = true,
    val showDgAiBranding: Boolean = true,
    val batteryOptimizationEnabled: Boolean = false,
    val wallpaperEpoch: Long = 1L,
    val wallpaper3DSceneEnabled: Boolean = true,
    val wallpaper3DRotationEnabled: Boolean = true
)

/**
 * Procedural library of 120 distinct artistic fingerprint patterns across 6 visual families.
 * Strictly visual design art — completely separate from Android biometric authentication.
 */
object FingerprintPatternCatalog {

    val PATTERNS: List<FingerprintPatternSpec> by lazy {
        val prefixes = listOf(
            "Nova", "Aether", "Prism", "Nebula", "Quantum",
            "Aurora", "Celestial", "Kinetix", "Vortex", "Solstice",
            "Mirage", "Zenith", "Lumina", "Astral", "Spectra",
            "Velvet", "Orion", "Pulse", "Seraph", "Eclipse"
        )
        val families = FingerprintFamily.entries
        (0 until 120).map { index ->
            val family = families[index % families.size]
            val prefix = prefixes[(index / families.size) % prefixes.size]
            val variantNum = (index / (families.size * prefixes.size)) + 1
            val seed = index * 37 + 13
            FingerprintPatternSpec(
                id = index,
                name = "$prefix ${family.label} #$variantNum",
                family = family,
                ridgeCount = 13 + (seed % 11),
                symmetryFold = when (family) {
                    FingerprintFamily.RADIAL_LOOP -> 1 + (index % 2)
                    FingerprintFamily.SACRED_MANDALA -> listOf(5, 6, 8)[index % 3]
                    FingerprintFamily.CYBER_CIRCUIT -> listOf(4, 6, 8)[index % 3]
                    FingerprintFamily.COSMIC_VORTEX -> listOf(2, 3, 5)[index % 3]
                    FingerprintFamily.AURORA_RIBBON -> listOf(2, 3, 4)[index % 3]
                    FingerprintFamily.PRISM_GEOMETRY -> listOf(3, 4, 6)[index % 3]
                },
                whorlTwist = 0.35f + ((seed % 19) / 19f) * 1.45f,
                harmonicFreqA = 1.5f + ((index * 5) % 7) * 0.6f,
                harmonicFreqB = 2.0f + ((index * 3) % 9) * 0.5f,
                ridgeBreakDensity = 0.18f + ((seed % 11) / 20f),
                eccentricity = 1.18f + ((seed % 7) * 0.05f),
                particleOrbitStyle = index % 4,
                haloRingStyle = (index / 3) % 5
            )
        }
    }

    fun getPattern(id: Int): FingerprintPatternSpec {
        val safeIdx = ((id % PATTERNS.size) + PATTERNS.size) % PATTERNS.size
        return PATTERNS[safeIdx]
    }

    /**
     * Randomly selects a design without a fixed serial sequence and avoids repeating recently
     * displayed designs whenever possible.
     */
    fun pickNextPatternId(
        currentId: Int,
        recentHistory: List<Int>,
        randomMode: Boolean,
        random: Random = Random.Default
    ): Int {
        if (!randomMode) {
            return (currentId + 1) % PATTERNS.size
        }
        val excluded = recentHistory.toSet() + currentId
        val freshCandidates = PATTERNS.indices.filter { it !in excluded }
        if (freshCandidates.isNotEmpty()) {
            return freshCandidates[random.nextInt(freshCandidates.size)]
        }
        val fallbackCandidates = PATTERNS.indices.filter { it != currentId }
        return if (fallbackCandidates.isNotEmpty()) {
            fallbackCandidates[random.nextInt(fallbackCandidates.size)]
        } else {
            abs(currentId + 1) % PATTERNS.size
        }
    }

    fun pickNextColorCombo(
        current: FingerprintWallpaperConfig,
        random: Random = Random.Default
    ): FingerprintWallpaperConfig {
        val primaryHue = random.nextFloat() * 360f
        val secondaryHue = (primaryHue + 55f + random.nextFloat() * 140f) % 360f
        val bgThemes = BackgroundLightingTheme.entries
        val nextTheme = bgThemes.filter { it != current.backgroundLightingTheme }
            .randomOrNull(random) ?: BackgroundLightingTheme.COSMIC_VIOLET
        val bgHue = if (nextTheme == BackgroundLightingTheme.CUSTOM_HUE) {
            (primaryHue + 180f) % 360f
        } else {
            nextTheme.baseHue
        }
        return current.copy(
            fingerprintHue = primaryHue,
            fingerprintSecondaryHue = secondaryHue,
            backgroundLightingTheme = nextTheme,
            backgroundHue = bgHue
        )
    }
}
