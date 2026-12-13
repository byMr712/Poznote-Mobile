package com.poznote.mobile.util

/** -1 removed, 0 unchanged, 1 added. */
data class DiffLine(val kind: Int, val text: String)

/** A line-by-line LCS diff, bounded so a very large note still renders. */
fun diffLines(oldText: String, newText: String): List<DiffLine> {
    val old = oldText.lines().take(1200)
    val new = newText.lines().take(1200)
    val n = old.size
    val m = new.size
    val dp = Array(n + 1) { IntArray(m + 1) }
    for (i in n - 1 downTo 0) {
        for (j in m - 1 downTo 0) {
            dp[i][j] = if (old[i] == new[j]) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
        }
    }
    val result = mutableListOf<DiffLine>()
    var i = 0
    var j = 0
    while (i < n && j < m) {
        when {
            old[i] == new[j] -> {
                result += DiffLine(0, old[i])
                i++
                j++
            }
            dp[i + 1][j] >= dp[i][j + 1] -> {
                result += DiffLine(-1, old[i])
                i++
            }
            else -> {
                result += DiffLine(1, new[j])
                j++
            }
        }
    }
    while (i < n) {
        result += DiffLine(-1, old[i])
        i++
    }
    while (j < m) {
        result += DiffLine(1, new[j])
        j++
    }
    return result
}
