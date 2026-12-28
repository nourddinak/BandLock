package com.nourddinak.bandlock.core

import org.json.JSONArray
import org.json.JSONObject

/** Response times in ms; null: no answer. */
data class Health(val routerMs: Long?, val internetMs: Long?, val dnsMs: Long?)

enum class Verdict { OK, SLOW_ROUTER, SLOW_INTERNET, SLOW_DNS }

/** What to tell the user, from the slowest hop outwards. */
fun verdict(h: Health): Verdict = when {
    h.routerMs == null || h.routerMs > 100 -> Verdict.SLOW_ROUTER
    h.internetMs == null || h.internetMs > 400 -> Verdict.SLOW_INTERNET
    h.dnsMs == null || h.dnsMs > 200 -> Verdict.SLOW_DNS
    else -> Verdict.OK
}

/** "212" from 26.5 MB/s, for the speed-by-band card. */
fun mbits(bytesPerSec: Double) = (bytesPerSec * 8 / 1e6).toInt()

/** "6h 12m", "12m". */
fun duration(ms: Long): String {
    val m = ms / 60_000
    return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
}

data class BackupNetwork(val net: LockedNetwork, val password: String?)
data class Backup(val fallback: Fallback, val networks: List<BackupNetwork>, val limits: Limits? = null)

/** The backup file: networks (with passwords) and the fallback setting. Never lock state. */
fun backupJson(b: Backup): String = JSONObject()
    .put("bandlock", 1)
    .put("fallback", b.fallback.name)
    .put("limits", b.limits?.let(::limitsJson))
    .put("networks", JSONArray(b.networks.map { (n, pw) ->
        JSONObject().put("ssid", n.ssid).put("security", n.security.name).put("target", n.target.name)
            .put("ap", n.ap).put("password", pw)
    }))
    .toString(2)

/** Null if it isn't a BandLock backup. */
fun parseBackup(text: String): Backup? = runCatching {
    val o = JSONObject(text)
    require(o.getInt("bandlock") == 1)
    val arr = o.getJSONArray("networks")
    Backup(
        runCatching { Fallback.valueOf(o.getString("fallback")) }.getOrDefault(Fallback.NEVER_LOSE),
        (0 until arr.length()).map { i ->
            val n = arr.getJSONObject(i)
            BackupNetwork(
                LockedNetwork(
                    n.getString("ssid"), Security.valueOf(n.getString("security")),
                    runCatching { Target.valueOf(n.getString("target")) }.getOrDefault(Target.G5),
                    ap = n.optString("ap").ifEmpty { null },
                ),
                n.optString("password").ifEmpty { null },
            )
        }.filter { it.net.ssid.isNotEmpty() && it.net.security != Security.UNSUPPORTED },
        o.optJSONObject("limits")?.let(::parseLimits),
    )
}.getOrNull()

fun limitsJson(l: Limits): JSONObject = JSONObject().put("min6", l.min6).put("min5", l.min5).put("max5", l.max5).put("max24", l.max24)

fun parseLimits(o: JSONObject): Limits = Limits().let { d ->
    Limits(o.optInt("min6", d.min6), o.optInt("min5", d.min5), o.optInt("max5", d.max5), o.optInt("max24", d.max24)).valid()
}

/** One real change of band on a locked network. [why] null: Android did it, not BandLock. */
data class BandSwitch(val at: Long, val ssid: String, val from: Band, val to: Band, val fromRssi: Int, val toRssi: Int, val why: Why?)

/** The band the phone is really on. Wi-Fi 7 reports any of its links: the pinned band wins if it is one of them. */
fun activeLink(conn: Connection, pinFreq: Int?): Link {
    val pin = pinFreq?.let(::bandOf)
    return conn.links.find { it.band == pin && it.rssi >= MIN_VALID_RSSI } ?: Link(bandOf(conn.freqMhz), conn.rssi)
}

fun switchesJson(l: List<BandSwitch>): String = JSONArray(l.map {
    JSONObject().put("at", it.at).put("ssid", it.ssid).put("from", it.from.name).put("to", it.to.name)
        .put("fromRssi", it.fromRssi).put("toRssi", it.toRssi).put("why", it.why?.name)
}).toString()

fun parseSwitches(text: String): List<BandSwitch> = runCatching {
    val a = JSONArray(text)
    (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        BandSwitch(o.getLong("at"), o.getString("ssid"), Band.valueOf(o.getString("from")), Band.valueOf(o.getString("to")),
            o.getInt("fromRssi"), o.getInt("toRssi"), Why.entries.find { it.name == o.optString("why") })
    }
}.getOrDefault(emptyList())

/** The exported log (issue #9). Times are local, with the UTC offset. */
fun switchesCsv(l: List<BandSwitch>): String {
    val f = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US)
    return "time,network,from,to,from_dbm,to_dbm,reason\n" + l.joinToString("") {
        "${f.format(java.util.Date(it.at))},\"${it.ssid.replace("\"", "\"\"")}\",${it.from.short},${it.to.short}," +
            "${it.fromRssi},${it.toRssi},${it.why?.name?.lowercase() ?: "android"}\n"
    }
}

/** Standard Wi-Fi QR text ("WIFI:T:WPA;S:Home;P:pw;;") that phone cameras offer to join. */
fun wifiQr(ssid: String, security: Security, password: String?): String {
    fun esc(s: String) = Regex("""[\\;,:"]""").replace(s) { "\\" + it.value }
    val pw = password?.takeIf { security.needsPassword && it.isNotEmpty() }
    // shortcut: WPA3-only and Enhanced Open are written as WPA/nopass, which every scanner reads; use SAE if a phone refuses.
    return if (pw == null) "WIFI:T:nopass;S:${esc(ssid)};;" else "WIFI:T:WPA;S:${esc(ssid)};P:${esc(pw)};;"
}
