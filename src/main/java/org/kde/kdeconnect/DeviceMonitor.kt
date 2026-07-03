/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.stateIn
import org.kde.kdeconnect.PairingHandler.PairingCallback
import java.util.concurrent.ConcurrentHashMap

/**
 * Monitors the KDE Connect device list and exposes updates as a reactive stream.
 * 
 * This class acts as a bridge between the legacy callback-based system and the modern
 * Compose UI. It compensates for the lack of granular notifications in the core classes
 * by observing pairing and plugin events individually for each device.
 */
class DeviceMonitor private constructor() {

    private val kdeConnect = KdeConnect.getInstance()
    private val scope = CoroutineScope(context = SupervisorJob() + Dispatchers.Default)

    // Cache for callbacks to ensure we don't attach multiple listeners to the same device
    private val devicePairingCallbacks = ConcurrentHashMap<String, PairingCallback>()
    private val devicePluginsListeners = ConcurrentHashMap<String, Device.PluginsChangedListener>()

    /**
     * A [kotlinx.coroutines.flow.StateFlow] that emits the list of devices.
     * 
     * It triggers a new emission whenever:
     * 1. A device is added or removed from KDE Connect.
     * 2. A device's pairing state changes (requested, paired, unpaired).
     * 3. A device's plugins are reloaded or updated (e.g., battery info received).
     * 4. System events occur (like battery plugging/unplugging).
     */
    val devicesFlow: StateFlow<List<Device>> = callbackFlow {
        fun syncAndEmit() {
            val devices = kdeConnect.devices.values
            devices.forEach { device ->
                // Attach pairing observers if not already present
                if (!devicePairingCallbacks.containsKey(device.deviceId)) {
                    val pairingCallback = object : PairingCallback {
                        override fun incomingPairRequest() {
                            syncAndEmit()
                        }

                        override fun pairingSuccessful() {
                            syncAndEmit()
                        }

                        override fun pairingFailed(error: String) {
                            syncAndEmit()
                        }

                        override fun unpaired(device: Device) {
                            syncAndEmit()
                        }
                    }
                    device.addPairingCallback(pairingCallback)
                    devicePairingCallbacks[device.deviceId] = pairingCallback
                }

                // Attach plugin observers to catch battery/connectivity updates
                if (!devicePluginsListeners.containsKey(device.deviceId)) {
                    val pluginsListener = Device.PluginsChangedListener {
                        syncAndEmit()
                    }
                    device.addPluginsChangedListener(pluginsListener)
                    devicePluginsListeners[device.deviceId] = pluginsListener
                }
            }

            // Emit using a wrapper to force UI recomposition even if the list reference is the same
            trySend(element = ReactiveDeviceList(delegate = devices.toList()))
        }

        val deviceListChangedCallback = KdeConnect.DeviceListChangedCallback {
            syncAndEmit()
        }

        kdeConnect.addDeviceListChangedCallback(
            key = TAG,
            callback = deviceListChangedCallback
        )

        // Monitor system battery changes to refresh UI (e.g., charging icon in drawer/header)
        val batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                syncAndEmit()
            }
        }
        val intentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ContextCompat.registerReceiver(
            kdeConnect,
            batteryReceiver,
            intentFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        syncAndEmit()

        awaitClose {
            kdeConnect.removeDeviceListChangedCallback(key = TAG)
            kdeConnect.unregisterReceiver(batteryReceiver)
            // Cleanup to prevent memory leaks when the flow is no longer observed
            devicePairingCallbacks.forEach { (id, callback) ->
                kdeConnect.getDevice(id)?.removePairingCallback(callback)
            }
            devicePairingCallbacks.clear()
            devicePluginsListeners.forEach { (id, listener) ->
                kdeConnect.getDevice(id)?.removePluginsChangedListener(listener)
            }
            devicePluginsListeners.clear()
        }
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5000),
        initialValue = kdeConnect.devices.values.toList()
    )

    /**
     * A list wrapper that always returns false for equality.
     * 
     * StateFlow is conflated by default, meaning it won't emit if the new value is "equal" to the old one.
     * Since the device list often contains the same Device objects (just with updated internal state),
     * this wrapper forces an emission every time, ensuring the UI always reflects the latest state.
     */
    class ReactiveDeviceList<T>(private val delegate: List<T>) : List<T> {

        override val size: Int get() = delegate.size
        override fun get(index: Int): T = delegate[index]
        override fun isEmpty(): Boolean = delegate.isEmpty()
        override fun iterator(): Iterator<T> = delegate.iterator()
        override fun listIterator(): ListIterator<T> = delegate.listIterator()
        override fun listIterator(index: Int): ListIterator<T> = delegate.listIterator(index)
        override fun subList(fromIndex: Int, toIndex: Int): List<T> =
            delegate.subList(fromIndex, toIndex)

        override fun contains(element: @UnsafeVariance T): Boolean = delegate.contains(element)
        override fun containsAll(elements: Collection<@UnsafeVariance T>): Boolean =
            delegate.containsAll(elements)

        override fun indexOf(element: @UnsafeVariance T): Int = delegate.indexOf(element)
        override fun lastIndexOf(element: @UnsafeVariance T): Int = delegate.lastIndexOf(element)

        override fun equals(other: Any?): Boolean = false
        override fun hashCode(): Int = System.identityHashCode(this)
    }

    companion object {

        private const val TAG = "DeviceMonitor"

        @Volatile
        private var instance: DeviceMonitor? = null

        fun getInstance(): DeviceMonitor {
            return instance ?: synchronized(lock = this) {
                instance ?: DeviceMonitor().also { deviceMonitor -> instance = deviceMonitor }
            }
        }
    }
}
