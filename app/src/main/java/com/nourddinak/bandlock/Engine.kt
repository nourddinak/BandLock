package com.nourddinak.bandlock

import android.content.Context
import android.util.Log
import com.nourddinak.bandlock.core.Action
import com.nourddinak.bandlock.core.BandSwitch
import com.nourddinak.bandlock.core.Link
import com.nourddinak.bandlock.core.LockPolicy
import com.nourddinak.bandlock.core.PolicyConfig
import com.nourddinak.bandlock.core.Status
import com.nourddinak.bandlock.core.Why
import com.nourddinak.bandlock.core.activeLink
import com.nourddinak.bandlock.core.bandOf
import com.nourddinak.bandlock.core.securityFor
import com.nourddinak.bandlock.core.statusOf
import com.nourddinak.bandlock.data.Store
import com.nourddinak.bandlock.wifi.Pinner
import com.nourddinak.bandlock.wifi.Shizuku
import com.nourddinak.bandlock.wifi.WifiReader

/** One pass over every locked network: read Wi-Fi state, decide, apply. Cheap; no scan. */
object Engine {
    private const val TAG = "BandLock"
    private const val FORCE_EVERY_MS = 60_000L
    private val lastForce = mutableMapOf<String, Long>()
    /** When the phone got stuck off the pin, and which pin the user was already asked about. */
    private val stuckSince = mutableMapOf<String, Long>()
    private val asked = mutableMapOf<String, String>()
    /** For the switch log: the band each network was last seen on, and why BandLock last moved it. */
    private val lastLink = java.util.concurrent.ConcurrentHashMap<String, Link>()
    private val lastWhy = java.util.concurrent.ConcurrentHashMap<String, Why>()

    /** The lock was turned on or off: what happened in between isn't a switch to log. */
    fun forgetLinks() { lastLink.clear(); lastWhy.clear() }

    @Synchronized
    fun resetStuck(ssid: String) {
        lastForce.remove(ssid)
        stuckSince.remove(ssid)
        asked.remove(ssid)
    }

    @Synchronized
    fun tick(ctx: Context) {
        val store = Store.get(ctx)
        val snap = store.now
        if (!snap.lockOn) return
        val aps = WifiReader.accessPoints(ctx)
        val conn = WifiReader.connection(ctx)
        val now = System.currentTimeMillis()
        val pinner = Pinner(ctx)
        val shizuku = Shizuku.ready(ctx)
        // Phone MAC: suggestions always use a random MAC, so the network lives only in Android's
        // saved list, written through Shizuku with the real MAC. Without Shizuku the suggestion
        // comes back, so the lock keeps working.
        val useSaved = snap.phoneMac && shizuku

        var switches = 0; var fallbacks = 0
        for (net in snap.networks) {
            val mine = aps.filter { it.ssid == net.ssid }
            val cfg = PolicyConfig(target = net.target, fallback = snap.fallback, onlyBssid = net.ap, limits = snap.activeLimits)
            val d = LockPolicy.decide(net.ssid, net.state, mine, conn, now, cfg)
            d.why?.let { lastWhy[net.ssid] = it }
            if (conn?.ssid == net.ssid) {
                val link = activeLink(conn, d.state.freq)
                val before = lastLink.put(net.ssid, link)
                if (before != null && before.band != link.band) {
                    // BandLock's doing only if the phone landed where it was sent (a fallback allows any band).
                    val ours = d.state.fallbackSince != null || d.state.freq?.let(::bandOf) == link.band
                    store.addSwitch(BandSwitch(now, net.ssid, before.band, link.band, before.rssi, link.rssi, if (ours) lastWhy.remove(net.ssid) else null))
                    switches++
                }
            }
            val pw = store.password(net.ssid)
            // Only force a switch when it can't pull the phone off a different network.
            val mayForce = shizuku && (conn == null || conn.ssid == net.ssid)
            var saved = net.shizukuSaved
            var realMac = net.realMac
            val hasSuggestion = pinner.has(net.ssid)
            val pin = (d.action as? Action.Pin)?.bssid ?: d.state.pinned
            val pinAp = mine.find { it.bssid.equals(pin, ignoreCase = true) }
            val pinFreq = pinAp?.freqMhz
                ?: conn?.takeIf { it.bssid.equals(pin, ignoreCase = true) }?.freqMhz
            val sec = securityFor(net.security, pinAp?.security, pinFreq)

            when (val a = d.action) {
                is Action.Pin -> {
                    Log.i(TAG, "pin ${net.ssid} ${net.target.short}")
                    stuckSince.remove(net.ssid)
                    asked.remove(net.ssid)
                    Notices.cancelFallback(ctx)
                    // Back from a fallback (or a hold): say so, on the band it is actually going to.
                    if (net.state.fallbackSince != null || net.state.holding)
                        Notices.back(ctx, net.ssid, pinFreq?.let { bandOf(it).short } ?: net.target.short)
                    if (useSaved) {
                        saved = true; realMac = true
                        if (mayForce) { lastForce[net.ssid] = now; Shizuku.connect(net.ssid, sec, pw, a.bssid, phoneMac = true, fresh = !net.realMac) }
                        else Shizuku.save(net.ssid, sec, pw, a.bssid)
                    } else {
                        pinner.set(net.ssid, sec, pw, a.bssid)
                        // Keep the phone on BandLock's own network ("via BandLock"): never connect
                        // through a shell-made saved entry, only clear the saved copy in the way.
                        if (shizuku && clearSavedCopy(net.ssid, conn)) { saved = true; lastForce[net.ssid] = now }
                    }
                }
                Action.Release -> {
                    Log.i(TAG, "fallback ${net.ssid}")
                    if (mine.isNotEmpty()) fallbacks++
                    if (useSaved) { saved = true; realMac = true; Shizuku.save(net.ssid, sec, pw, null) }
                    else pinner.set(net.ssid, sec, pw, null)
                    if (mine.isNotEmpty()) Notices.fallback(ctx, net.ssid, net.target.short, keep = false)
                }
                Action.Hold -> {
                    Log.i(TAG, "hold ${net.ssid}")
                    pinner.remove(net.ssid)
                    if (shizuku && net.shizukuSaved) { Shizuku.forget(net.ssid); realMac = false }
                    if (mine.isNotEmpty()) Notices.fallback(ctx, net.ssid, net.target.short, keep = true)
                }
                Action.None -> {
                    if (!d.state.stuck || pin == null || conn?.ssid != net.ssid) {
                        if (stuckSince.remove(net.ssid) != null && asked.remove(net.ssid) != null) Notices.cancelSwitch(ctx)
                    } else {
                        val since = stuckSince.getOrPut(net.ssid) { now }
                        val band = pinFreq?.let { bandOf(it).short } ?: net.target.short
                        if (!shizuku) askToSwitch(ctx, net.ssid, pin, conn, band, now, since)
                        val cooldownOk = now - (lastForce[net.ssid] ?: 0) > FORCE_EVERY_MS
                        if (mayForce && cooldownOk) {
                            if (useSaved) {
                                lastForce[net.ssid] = now
                                saved = true; realMac = true
                                Shizuku.connect(net.ssid, sec, pw, pin, phoneMac = true, fresh = !net.realMac)
                            } else if (clearSavedCopy(net.ssid, conn)) {
                                lastForce[net.ssid] = now
                                saved = true
                            } else if (now - since >= com.nourddinak.bandlock.core.PATIENCE_MS) {
                                // On BandLock's network but the wrong access point: disconnect & re-suggest
                                // so Android rejoins it on the pinned one.
                                lastForce[net.ssid] = now
                                Log.i(TAG, "re-suggest ${net.ssid}")
                                pinner.forceReapply(net.ssid, sec, pw, pin)
                            }
                        } else if (!shizuku && !useSaved && conn.viaBandLock == true &&
                            now - since >= com.nourddinak.bandlock.core.PATIENCE_MS && cooldownOk
                        ) {
                            // Without Shizuku, if already on BandLock's suggestion on the wrong BSSID,
                            // retry with disconnect + re-add instead of leaving it stuck forever.
                            lastForce[net.ssid] = now
                            Log.i(TAG, "re-suggest ${net.ssid}")
                            pinner.forceReapply(net.ssid, sec, pw, pin)
                        }
                    }
                    if (useSaved && (hasSuggestion || !net.realMac) && !d.state.holding) {
                        // Hand over to the saved real-MAC entry before dropping the suggestion.
                        Log.i(TAG, "phone MAC: ${net.ssid} moves to the saved entry")
                        saved = true; realMac = true
                        if (pin != null && mayForce) Shizuku.connect(net.ssid, sec, pw, pin, phoneMac = true, fresh = true)
                        else Shizuku.save(net.ssid, sec, pw, pin)
                    }
                    // Shizuku gone, or phone MAC off: bring the suggestion back.
                    if (!useSaved && !hasSuggestion && !d.state.holding) pinner.set(net.ssid, sec, pw, pin)
                }
            }
            if (useSaved && hasSuggestion) pinner.remove(net.ssid)
            if (d.state != net.state || saved != net.shizukuSaved || realMac != net.realMac)
                store.updateNetwork(net.ssid) { it.copy(state = d.state, shizukuSaved = saved, realMac = realMac) }
        }
        // Today's stats: time on a locked band (gaps over 5 min don't count: the phone slept or Wi-Fi was off).
        val locked = store.now.networks.any { statusOf(true, it.ssid, it.state, it.authFailed, conn, it.target) == Status.LOCKED }
        val gap = (now - lastTick).takeIf { lastTick > 0 && it in 0..300_000 } ?: 0
        lastTick = now
        if (switches > 0 || fallbacks > 0 || (locked && gap > 0))
            store.addStats(today(now), lockedMs = if (locked) gap else 0, switches = switches, fallbacks = fallbacks)
    }

    private var lastTick = 0L

    private fun askToSwitch(
        ctx: Context,
        ssid: String,
        pin: String,
        conn: com.nourddinak.bandlock.core.Connection,
        band: String,
        now: Long,
        since: Long,
    ) {
        if (now - since < com.nourddinak.bandlock.core.PATIENCE_MS || asked[ssid] == pin) return
        asked[ssid] = pin
        Notices.switchYourself(ctx, ssid, band, savedCopy = conn.viaBandLock == false)
    }

    fun today(now: Long = System.currentTimeMillis()): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(now))

    /**
     * The phone sits on a saved copy of [ssid] (its own, or one an older BandLock made). Removing
     * it lets Android join BandLock's network instead. BandLock puts a normal copy back when the
     * network is removed from the app. Returns true if it removed one.
     */
    private fun clearSavedCopy(ssid: String, conn: com.nourddinak.bandlock.core.Connection?): Boolean {
        if (conn?.ssid != ssid || conn.viaBandLock != false || !Shizuku.hasSaved(ssid)) return false
        Log.i(TAG, "saved copy of $ssid in the way: removed")
        Shizuku.forget(ssid)
        return true
    }
}
