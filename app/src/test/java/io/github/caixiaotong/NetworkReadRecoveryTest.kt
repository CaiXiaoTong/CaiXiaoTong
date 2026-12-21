package io.github.caixiaotong

import android.net.ConnectivityManager
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import io.github.caixiaotong.data.NetworkState
import io.github.caixiaotong.ui.ForegroundState
import io.github.caixiaotong.ui.rememberForegroundState
import io.github.caixiaotong.ui.rememberNetworkState
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NetworkReadRecoveryTest {
    @get:Rule val compose = createAndroidComposeRule<HiltUiTestActivity>()

    private fun connect(manager: ConnectivityManager) {
        manager.setTestInternetAvailable(true)
    }

    @Test fun reconnectIncrementsTheEpochAndForegroundNeverDoes() {
        val manager = compose.activity.getSystemService(ConnectivityManager::class.java)
        manager.setTestInternetAvailable(false)
        var show by mutableStateOf(true)
        var network: NetworkState? = null
        var foreground: ForegroundState? = null
        compose.setContent {
            if (show) {
                network = rememberNetworkState(preview = false).value
                foreground = rememberForegroundState().value
            }
        }
        var firstResume = 0L
        compose.runOnIdle {
            val currentNetwork = requireNotNull(network)
            val currentForeground = requireNotNull(foreground)
            assertFalse(currentNetwork.online == true)
            assertEquals(0L, currentNetwork.epoch)
            assertTrue(currentForeground.active)
            firstResume = currentForeground.epoch
        }
        val callbacks = shadowOf(manager).networkCallbacks.toList()
        assertEquals(1, callbacks.size)

        compose.runOnIdle {
            connect(manager)
            callbacks.single().onAvailable(manager.activeNetwork!!)
            callbacks.single().onCapabilitiesChanged(manager.activeNetwork!!, manager.getNetworkCapabilities(manager.activeNetwork)!!)
            shadowOf(Looper.getMainLooper()).idleFor(400, TimeUnit.MILLISECONDS)
        }
        compose.runOnIdle {
            val currentNetwork = requireNotNull(network)
            assertTrue(currentNetwork.online == true)
            assertEquals(1L, currentNetwork.epoch)
        }

        // Returning from the background is a lifecycle event, not a reconnect.
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.runOnIdle {
            assertFalse(requireNotNull(foreground).active)
            assertEquals(1L, requireNotNull(network).epoch)
        }
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.runOnIdle {
            val currentNetwork = requireNotNull(network)
            val currentForeground = requireNotNull(foreground)
            assertTrue(currentForeground.active)
            assertEquals(1L, currentNetwork.epoch)
            assertTrue(currentForeground.epoch > firstResume)
        }

        compose.runOnIdle { show = false }
        compose.runOnIdle { assertTrue(shadowOf(manager).networkCallbacks.isEmpty()) }
    }

    @Test fun previewIsAlwaysOnlineAndNeverRegistersAListener() {
        val manager = compose.activity.getSystemService(ConnectivityManager::class.java)
        manager.setTestInternetAvailable(false)
        var network: NetworkState? = null
        compose.setContent { network = rememberNetworkState(preview = true).value }
        compose.runOnIdle {
            assertEquals(NetworkState(online = true), network)
            assertTrue(shadowOf(manager).networkCallbacks.isEmpty())
        }
    }

    @Test fun remountingTheShellKeepsConnectionEpochsAndRegistersOnlyOneListener() {
        val manager = compose.activity.getSystemService(ConnectivityManager::class.java)
        manager.setTestInternetAvailable(false)
        var show by mutableStateOf(true)
        var network: NetworkState? = null
        compose.setContent { if (show) network = rememberNetworkState(preview = false).value }
        compose.runOnIdle {
            connect(manager)
            shadowOf(manager).networkCallbacks.single().onAvailable(manager.activeNetwork!!)
            shadowOf(manager).networkCallbacks.single().onCapabilitiesChanged(manager.activeNetwork!!,
                manager.getNetworkCapabilities(manager.activeNetwork)!!)
            shadowOf(Looper.getMainLooper()).idleFor(400, TimeUnit.MILLISECONDS)
        }
        compose.runOnIdle { assertEquals(NetworkState(true, 1), network); show = false }
        compose.runOnIdle { assertTrue(shadowOf(manager).networkCallbacks.isEmpty()); show = true }
        compose.runOnIdle {
            assertEquals(NetworkState(true, 1), network)
            assertEquals(1, shadowOf(manager).networkCallbacks.size)
        }
    }

    @Test fun foregroundResumeRefreshesTheNetworkSnapshotEvenWithoutACallback() {
        val manager = compose.activity.getSystemService(ConnectivityManager::class.java)
        connect(manager)
        var network: NetworkState? = null
        compose.setContent { network = rememberNetworkState(preview = false).value }
        compose.runOnIdle { assertEquals(NetworkState(true, 0), network) }
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.runOnIdle { manager.setTestInternetAvailable(false) }
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.runOnIdle { assertEquals(NetworkState(false, 0), network) }
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.runOnIdle { connect(manager) }
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.runOnIdle { assertEquals(NetworkState(true, 1), network) }
    }

    @Test fun activeNetworkWithoutInternetCapabilityIsOffline() {
        val manager = compose.activity.getSystemService(ConnectivityManager::class.java)
        manager.setTestInternetAvailable(false)
        var network: NetworkState? = null
        compose.setContent { network = rememberNetworkState(preview = false).value }
        compose.runOnIdle {
            val currentNetwork = requireNotNull(network)
            assertEquals(false, currentNetwork.online)
            assertEquals(0L, currentNetwork.epoch)
        }
    }
}
