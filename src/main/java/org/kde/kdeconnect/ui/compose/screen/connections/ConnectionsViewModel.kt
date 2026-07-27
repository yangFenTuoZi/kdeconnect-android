/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose.screen.connections

import android.app.Application
import android.preference.PreferenceManager
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.kde.kdeconnect.DeviceHost
import org.kde.kdeconnect.helpers.CustomDeviceHelper
import org.kde.kdeconnect.helpers.TrustedNetworkHelper

class ConnectionsViewModel(application: Application) : AndroidViewModel(application) {

    private val trustedNetworkHelper = TrustedNetworkHelper(application)

    private val _uiState = MutableStateFlow(ConnectionsUiState())
    val uiState: StateFlow<ConnectionsUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        val trustedNetworks = trustedNetworkHelper.trustedNetworks
        val whitelistEnabled = !trustedNetworkHelper.allNetworksAllowed
        val customDevices = CustomDeviceHelper.getCustomDeviceList(getApplication())

        _uiState.update {
            it.copy(
                networkWhitelistEnabled = whitelistEnabled,
                trustedNetworks = trustedNetworks,
                customDevices = customDevices
            )
        }

        customDevices.forEach { host ->
            host.checkReachable {
                viewModelScope.launch(Dispatchers.Main) {
                    _uiState.update { state ->
                        state.copy(customDevices = state.customDevices.toList())
                    }
                }
            }
        }
    }

    fun onWhitelistToggle(enabled: Boolean) {
        trustedNetworkHelper.allNetworksAllowed = !enabled
        _uiState.update { it.copy(networkWhitelistEnabled = enabled) }
    }

    fun onSsidInputChange(input: String) {
        _uiState.update { it.copy(ssidInput = input) }
    }

    fun addSsid() {
        val ssid = _uiState.value.ssidInput.trim()
        if (ssid.isNotEmpty() && ssid !in _uiState.value.trustedNetworks) {
            val newList = _uiState.value.trustedNetworks + ssid
            trustedNetworkHelper.trustedNetworks = newList
            _uiState.update { it.copy(trustedNetworks = newList, ssidInput = "") }
        }
    }

    fun removeSsid(ssid: String) {
        val newList = _uiState.value.trustedNetworks.filter { it != ssid }
        trustedNetworkHelper.trustedNetworks = newList
        _uiState.update { it.copy(trustedNetworks = newList) }
    }

    fun onDeviceInputChange(input: String) {
        _uiState.update { it.copy(deviceInput = input) }
    }

    fun addCustomDevice() {
        val input = _uiState.value.deviceInput.trim()
        val host = DeviceHost.toDeviceHostOrNull(input) ?: return

        if (_uiState.value.customDevices.none { it.toString() == host.toString() }) {
            val newList = (_uiState.value.customDevices + host).sortedBy { it.toString() }
            CustomDeviceHelper.saveCustomDeviceList(getApplication(), newList)
            _uiState.update { it.copy(customDevices = newList, deviceInput = "") }
            
            host.checkReachable {
                viewModelScope.launch(Dispatchers.Main) {
                    _uiState.update { state ->
                        state.copy(customDevices = state.customDevices.toList())
                    }
                }
            }
        }
    }

    fun removeCustomDevice(host: DeviceHost) {
        val newList = _uiState.value.customDevices.filter { it.toString() != host.toString() }
        CustomDeviceHelper.saveCustomDeviceList(getApplication(), newList)
        _uiState.update { it.copy(customDevices = newList) }
    }
}
