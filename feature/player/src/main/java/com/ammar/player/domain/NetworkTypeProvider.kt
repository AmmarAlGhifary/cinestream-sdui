package com.ammar.player.domain

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * What kind of network playback would use right now. When that cannot be told (no network, no
 * capabilities, or the system refuses to say), the answer is the careful one: metered, "cellular".
 */
class NetworkTypeProvider internal constructor(
    private val connectivity: () -> ConnectivityManager?
) {

    @Inject
    constructor(@ApplicationContext context: Context) :
        this({ context.getSystemService(ConnectivityManager::class.java) })

    fun isMetered(): Boolean =
        activeCapabilities()?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) != true

    /**
     * "wifi" or "cellular", the two the playback API knows. Ethernet counts as "wifi"; anything
     * else, including a connection that also runs over cellular, as "cellular". It says nothing
     * about cost: a metered hotspot is "wifi", so ask [isMetered] for that.
     */
    fun currentNetworkLabel(): String {
        val capabilities = activeCapabilities() ?: return CELLULAR
        val local = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        val cellular = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        return if (local && !cellular) WIFI else CELLULAR
    }

    /** Asked every time, because the network changes under a running app. */
    private fun activeCapabilities(): NetworkCapabilities? =
        try {
            connectivity()?.let { manager ->
                manager.activeNetwork?.let { manager.getNetworkCapabilities(it) }
            }
        } catch (e: RuntimeException) {
            // SecurityException above all: some devices throw it although the permission is held.
            null
        }

    private companion object {
        const val WIFI = "wifi"
        const val CELLULAR = "cellular"
    }
}
