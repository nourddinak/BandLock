package com.nourddinak.bandlock.core

/** True if dotted version [a] (e.g. "1.10.0") is newer than [b]. Suffixes like "-beta" are ignored. */
fun isNewer(a: String, b: String): Boolean {
    fun parts(v: String) = v.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val x = parts(a); val y = parts(b)
    for (i in 0 until maxOf(x.size, y.size)) {
        val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
        if (d != 0) return d > 0
    }
    return false
}
