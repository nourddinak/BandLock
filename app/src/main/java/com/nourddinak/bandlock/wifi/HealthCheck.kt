package com.nourddinak.bandlock.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.nourddinak.bandlock.core.Health
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.UnknownHostException

/** Times the router, the internet and DNS over Wi-Fi only. */
object HealthCheck {
    private const val TIMEOUT = 2000

    suspend fun run(ctx: Context): Health = withContext(Dispatchers.IO) {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        @Suppress("DEPRECATION")
        val wifi = cm.allNetworks.firstOrNull { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
            ?: return@withContext Health(null, null, null)
        Health(router(cm, wifi), internet(wifi), dns(wifi))
    }

    /** A TCP connect to the gateway: refused or accepted, either way it's one round trip. */
    private fun router(cm: ConnectivityManager, net: Network): Long? {
        val gw = cm.getLinkProperties(net)?.routes?.firstOrNull { it.isDefaultRoute && it.gateway != null }?.gateway ?: return null
        return timed {
            try {
                net.socketFactory.createSocket().use { s: Socket -> s.connect(InetSocketAddress(gw, 53), TIMEOUT) }
            } catch (_: ConnectException) { /* refused: the router answered */ }
        }
    }

    private fun internet(net: Network): Long? = timed {
        val c = net.openConnection(URL("https://www.gstatic.com/generate_204")) as HttpURLConnection
        c.connectTimeout = TIMEOUT; c.readTimeout = TIMEOUT; c.useCaches = false
        try { c.responseCode } finally { c.disconnect() }
    }

    /** A name nobody has looked up, so no cache answers it. */
    private fun dns(net: Network): Long? = timed {
        try { net.getAllByName("bl${System.nanoTime()}.example.com") } catch (_: UnknownHostException) { /* answered: no such name */ }
    }

    private fun timed(f: () -> Unit): Long? {
        val t0 = System.nanoTime()
        return runCatching { f() }.map { (System.nanoTime() - t0) / 1_000_000 }.getOrNull()
    }
}
