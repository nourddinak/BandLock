package com.nourddinak.bandlock.core

/** True if dotted version [a] (e.g. "2.10.0") is newer than [b]. Suffixes like "-beta" are ignored. */
fun isNewer(a: String, b: String): Boolean {
    fun parts(v: String) = v.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val x = parts(a); val y = parts(b)
    for (i in 0 until maxOf(x.size, y.size)) {
        val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
        if (d != 0) return d > 0
    }
    return false
}

private val mdMarks = Regex("""\*\*|__|`""")
private val mdLink = Regex("""\[([^\]]+)]\([^)]*\)""")

/** GitHub release notes are Markdown; show them as plain text with bullets. */
fun plainNotes(md: String): String = md.lines().map { it.trim() }.filter { it.isNotBlank() }.take(40).joinToString("\n") { line ->
    val l = line.trimStart('#', ' ').replace(mdMarks, "").replace(mdLink, "\$1")
    if (l.startsWith("- ") || l.startsWith("* ")) "•  " + l.drop(2) else l
}

/** "98 Mbit/s" */
fun speedLabel(bytesPerSec: Double) = "%.0f Mbit/s".format(bytesPerSec * 8 / 1e6)

/** A WPA passphrase is 8-63 characters (or 64 hex digits). */
fun validPassword(security: Security, pw: String): Boolean = when {
    !security.needsPassword -> true
    pw.length in 8..63 -> true
    pw.length == 64 -> pw.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
    else -> false
}
