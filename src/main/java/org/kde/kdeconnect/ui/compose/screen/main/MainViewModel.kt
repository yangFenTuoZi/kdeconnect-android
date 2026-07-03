/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose.screen.main

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import org.kde.kdeconnect.DeviceMonitor
import org.kde.kdeconnect.KdeConnect
import org.kde.kdeconnect.helpers.DeviceHelper
import org.kde.kdeconnect.ui.compose.extensions.device.toUiModel
import org.kde.kdeconnect.ui.compose.model.device.DeviceUiModel
import org.kde.kdeconnect.ui.compose.navigation.Destination

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val deviceMonitor = DeviceMonitor.getInstance()

    private val _backstack =
        MutableStateFlow<List<Destination>>(value = listOf(Destination.Pairing))

    val currentDestination: StateFlow<Destination> = _backstack
        .map { it.last() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5000),
            initialValue = Destination.Pairing
        )

    private var lastObservedPairedState: Boolean? = null

    init {
        deviceMonitor.devicesFlow.onEach { devices ->
            val dest = _backstack.value.lastOrNull()
            if (dest is Destination.Device) {
                val device = devices.find { device -> device.deviceId == dest.deviceId }
                val isPaired = device?.isPaired == true
                if (lastObservedPairedState == true && !isPaired) {
                    popBackstack()
                }
                lastObservedPairedState = isPaired
            } else {
                lastObservedPairedState = null
            }
        }.launchIn(viewModelScope)
    }

    private val _localDeviceName = MutableStateFlow(value = "")
    val localDeviceName: StateFlow<String> = _localDeviceName.asStateFlow()

    private val _localDeviceIcon = MutableStateFlow(value = 0)
    val localDeviceIcon: StateFlow<Int> = _localDeviceIcon.asStateFlow()

    /**
     * All devices discovered or remembered.
     */
    val allDevices: StateFlow<List<DeviceUiModel>> = deviceMonitor.devicesFlow
        .map { devices ->
            DeviceMonitor.ReactiveDeviceList(delegate = devices.map { device -> device.toUiModel() })
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5000),
            initialValue = emptyList()
        )

    /**
     * Devices to be displayed in the navigation drawer.
     * Only paired and reachable devices are shown here.
     */
    val drawerDevices: StateFlow<List<DeviceUiModel>> = deviceMonitor.devicesFlow
        .map { devices ->
            DeviceMonitor.ReactiveDeviceList(
                delegate = devices
                    .filter { device -> device.isPaired && device.isReachable }
                    .map { device -> device.toUiModel() }
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5000),
            initialValue = emptyList()
        )

    fun navigateTo(destination: Destination) {
        if (_backstack.value.lastOrNull() == destination) return
        if (destination is Destination.Device) {
            val device = KdeConnect.getInstance().getDevice(id = destination.deviceId)
            lastObservedPairedState = device?.isPaired == true

            getApplication<Application>().getSharedPreferences(
                "stored_menu_selection",
                Context.MODE_PRIVATE
            ).edit {
                putString(Destination.STATE_SELECTED_DEVICE, destination.deviceId)
            }
        } else if (destination is Destination.Pairing) {
            getApplication<Application>().getSharedPreferences(
                "stored_menu_selection",
                Context.MODE_PRIVATE
            ).edit {
                remove(Destination.STATE_SELECTED_DEVICE)
            }
        }
        _backstack.value += destination
    }

    fun popBackstack(): Boolean {
        if (_backstack.value.size > 1) {
            _backstack.value = _backstack.value.dropLast(1)
            return true
        }
        return false
    }

    fun updateLocalDeviceInfo() {
        _localDeviceName.value =
            DeviceHelper.getDeviceName(context = application.applicationContext)
        _localDeviceIcon.value = DeviceHelper.deviceType.toDrawableId()
    }

    fun setInitialDestination(deviceId: String?, forceOverview: Boolean) {
        val stack = mutableListOf<Destination>(Destination.Pairing)
        if (!forceOverview && deviceId != null) {
            stack.add(Destination.Device(deviceId = deviceId))

            val device = KdeConnect.getInstance().getDevice(id = deviceId)
            lastObservedPairedState = device?.isPaired == true
        }
        _backstack.value = stack
    }
}