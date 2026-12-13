package com.example.wallpaper

import kotlin.math.abs
import kotlin.random.Random

enum class WallpaperStyleFamily(val label: String) {
    COSMIC_NEON_BLOSSOM("Cosmic Neon Blossom"),
    CYBER_HORIZON_GRID("Cyber Horizon Grid"),
    QUANTUM_AURORA_WAVES("Quantum Aurora Waves"),
    HOLOGRAPHIC_NEURAL_CORE("Holographic Neural Core"),
    PRISM_BEAM_MATRIX("Prism Beam Matrix"),
    GALAXY_HYPER_ORBIT("Galaxy Hyper Orbit")
}

data class DgAiWallpaperSpec(
    val id: Int,
    val name: String,
    val family: WallpaperStyleFamily,
    val primaryHue: Float,
    val secondaryHue: Float,
    val accentHue: Float,
    val motionSpeed: Float,
    val beamCount: Int,
    val particleCount: Int,
    val waveFreq: Float,
    val horizonHeightFrac: Float,
    val moonScale: Float
)

/**
 * Library of 120 distinct animated futuristic DG AI wallpapers across 6 visual themes
 * inspired by neon purple-pink moonlit cyber fantasy & glowing holographic geometry.
 * Strictly separate from fingerprint design & biometric unlock.
 */
object DgAiWallpaperCatalog {

    val WALLPAPERS: List<DgAiWallpaperSpec> by lazy {
        val prefixes = listOf(
            "Cyber", "Nebula", "Quantum", "Aurora", "Velvet",
            "Hyper", "Astral", "Prism", "Lumina", "Photon",
            "Mirage", "Zenith", "Nova", "Eclipse", "Pulse",
            "Vortex", "Kinetix", "Celestial", "Solstice", "Infinity"
        )
        // Rich futuristic neon hue pairs inspired by purple/pink/cyan/magenta/cobalt themes
        val hueSeeds = listOf(
            floatArrayOf(276f, 326f, 190f), // Neon Purple + Magenta + Cyan
            floatArrayOf(292f, 338f, 45f),  // Violet Blossom + Rose + Warm Gold
            floatArrayOf(212f, 272f, 178f), // Electric Cobalt + Violet + Aqua
            floatArrayOf(316f, 258f, 188f), // Neon Pink + Deep Indigo + Cyan
            floatArrayOf(245f, 195f, 315f), // Cyber Midnight + Cyan + Neon Pink
            floatArrayOf(188f, 268f, 332f), // Cyan Pulse + Purple + Rose
            floatArrayOf(262f, 308f, 162f), // Galaxy Plum + Orchid + Emerald Neon
            floatArrayOf(336f, 282f, 200f)  // Sunset Magenta + Violet + Ice Blue
        )
        val families = WallpaperStyleFamily.entries
        (0 until 120).map { index ->
            val family = families[index % families.size]
            val prefix = prefixes[(index / families.size) % prefixes.size]
            val series = (index / (families.size * prefixes.size)) + 1
            val palette = hueSeeds[index % hueSeeds.size]
            val hueDrift = ((index * 11) % 24) - 12f
            DgAiWallpaperSpec(
                id = index,
                name = "$prefix ${family.label.substringBefore(' ')} #$series-${index + 1}",
                family = family,
                primaryHue = (palette[0] + hueDrift + 360f) % 360f,
                secondaryHue = (palette[1] - hueDrift * 0.7f + 360f) % 360f,
                accentHue = (palette[2] + hueDrift * 0.5f + 360f) % 360f,
                motionSpeed = 0.75f + ((index % 7) * 0.11f),
                beamCount = 3 + (index % 5),
                particleCount = 26 + ((index * 5) % 22),
                waveFreq = 1.6f + ((index % 6) * 0.45f),
                horizonHeightFrac = 0.58f + ((index % 5) * 0.03f),
                moonScale = 0.85f + ((index % 4) * 0.12f)
            )
        }
    }

    fun getWallpaper(id: Int): DgAiWallpaperSpec {
        val safe = ((id % WALLPAPERS.size) + WALLPAPERS.size) % WALLPAPERS.size
        return WALLPAPERS[safe]
    }

    /**
     * Picks a fresh animated wallpaper while avoiding recently displayed wallpapers
     * (recent history up to 40 entries out of 120) so repeats stay rare.
     */
    fun pickNextWallpaperId(
        currentId: Int,
        recentHistory: List<Int>,
        randomMode: Boolean,
        random: Random = Random.Default
    ): Int {
        if (!randomMode) {
            return (currentId + 1) % WALLPAPERS.size
        }
        val excluded = recentHistory.toSet() + currentId
        val fresh = WALLPAPERS.indices.filter { it !in excluded }
        if (fresh.isNotEmpty()) {
            return fresh[random.nextInt(fresh.size)]
        }
        val fallback = WALLPAPERS.indices.filter { it != currentId }
        return if (fallback.isNotEmpty()) {
            fallback[random.nextInt(fallback.size)]
        } else {
            abs(currentId + 1) % WALLPAPERS.size
        }
    }
}
