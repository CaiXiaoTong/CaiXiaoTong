package io.github.caixiaotong

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetworkCapabilities

internal fun ConnectivityManager.setTestInternetAvailable(available: Boolean) {
    shadowOf(this).setActiveNetworkInfo(
        if (available) {
            org.robolectric.shadows.ShadowNetworkInfo.newInstance(
                android.net.NetworkInfo.DetailedState.CONNECTED,
                ConnectivityManager.TYPE_WIFI,
                0,
                true,
                true,
            )
        } else {
            null
        },
    )
    val network = activeNetwork ?: return
    val capabilities = ShadowNetworkCapabilities.newInstance()
    if (available) shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    shadowOf(this).setNetworkCapabilities(network, capabilities)
}
