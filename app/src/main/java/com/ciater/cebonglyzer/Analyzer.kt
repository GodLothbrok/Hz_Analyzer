package com.ciater.cebonglyzer

import kotlin.math.*

data class Ap(val name: String, val freq: Int, val level: Int, val center: Int,
              val width: Int, val center2: Int, val mine: Boolean) {
    fun overlap(f: Int): Double {
        fun part(c: Int, w: Int) = max(0, min(f + 10, c + w / 2) - max(f - 10, c - w / 2)) / 20.0
        return min(1.0, part(center, width) + if (center2 > 0) part(center2, 80) else 0.0)
    }
}

enum class Band(val label: String, val range: IntRange, val axis: IntRange) {
    G24("2.4 GHz", 2400..2500, 2400..2495),
    G5("5 GHz", 4900..5895, 5150..5895),
    G6("6 GHz", 5925..7125, 5925..7125),
    G60("60 GHz", 57000..71000, 57000..71000);

    fun channel(f: Int) = when (this) {
        G24 -> if (f == 2484) 14 else (f - 2407) / 5
        G5 -> (f - 5000) / 5
        G6 -> if (f == 5935) 2 else (f - 5950) / 5
        G60 -> (f - 56160) / 2160
    }

    private fun candidates(): List<Int> = when (this) {
        G24 -> listOf(1, 6, 11).map { 2407 + it * 5 }
        G5 -> listOf(36, 40, 44, 48, 52, 56, 60, 64, 149, 153, 157, 161).map { 5000 + it * 5 }
        G6 -> listOf(5, 21, 37, 53, 69, 85).map { 5950 + it * 5 }
        G60 -> emptyList()
    }

    /** Skor = jumlah daya (relatif) AP lain yang menimpa kanal 20 MHz. Makin kecil makin baik. */
    fun rank(aps: List<Ap>): List<Pair<Int, Double>> = candidates().map { f ->
        f to aps.filter { !it.mine }.sumOf { it.overlap(f) * 10.0.pow((it.level + 90) / 10.0) }
    }.sortedBy { it.second }
}
