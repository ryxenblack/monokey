package dev.kbd01.ime.engine

import kotlin.math.hypot

/**
 * Physical staggered QWERTY key coordinates for spatial typo re-ranking.
 * Adjacent substitutions (e.g. g<->h in "tge" -> "the") score significantly cheaper
 * than distant substitutions (e.g. t<->a in "tge" -> "age").
 */
object QwertyGeometry {
    private data class Pos(val x: Float, val y: Float)

    private val coords: Map<Char, Pos> = buildMap {
        "qwertyuiop".forEachIndexed { i, c -> put(c, Pos(i.toFloat(), 0f)) }
        "asdfghjkl".forEachIndexed { i, c -> put(c, Pos(i + 0.45f, 1f)) }
        "zxcvbnm".forEachIndexed { i, c -> put(c, Pos(i + 1.15f, 2f)) }
        put('\'', Pos(9.5f, 1f))
    }

    fun distance(a: Char, b: Char): Float {
        val ca = a.lowercaseChar()
        val cb = b.lowercaseChar()
        if (ca == cb) return 0f
        val pa = coords[ca] ?: return 1.6f
        val pb = coords[cb] ?: return 1.6f
        return hypot(pa.x - pb.x, pa.y - pb.y)
    }

    /**
     * Weighted keyboard-aware edit cost between typed input and dictionary candidate.
     * Lower is better. Rewards nearby key substitutions and adjacent transpositions.
     */
    fun spatialEditCost(typed: String, candidate: String): Float {
        val a = typed.lowercase()
        val b = candidate.lowercase()
        if (a == b) return 0f
        val n = a.length
        val m = b.length
        val dp = Array(n + 1) { FloatArray(m + 1) }

        for (i in 0..n) dp[i][0] = i * 1.0f
        for (j in 0..m) dp[0][j] = j * 1.0f

        for (i in 1..n) {
            for (j in 1..m) {
                val chA = a[i - 1]
                val chB = b[j - 1]
                val subCost = when {
                    chA == chB -> 0f
                    chB == '\'' || chA == '\'' -> 0.18f // forgiving missing/extra apostrophes
                    else -> {
                        val d = distance(chA, chB)
                        when {
                            d <= 1.25f -> 0.42f
                            d <= 2.1f -> 0.85f
                            else -> 1.25f
                        }
                    }
                }
                var best = minOf(
                    dp[i - 1][j] + 0.92f, // deletion
                    dp[i][j - 1] + 0.92f, // insertion
                    dp[i - 1][j - 1] + subCost, // substitution
                )
                if (i > 1 && j > 1 && chA == b[j - 2] && a[i - 2] == chB) {
                    best = minOf(best, dp[i - 2][j - 2] + 0.55f) // adjacent transposition
                }
                dp[i][j] = best
            }
        }
        return dp[n][m]
    }
}
