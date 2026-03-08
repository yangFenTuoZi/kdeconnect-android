package org.kde.kdeconnect.plugins.remotekeyboard

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.kde.kdeconnect.KdeConnect.Companion.getInstance

@SuppressLint("AccessibilityPolicy")
class RemoteKeyboardAccessibilityService  : AccessibilityService() {
    override fun onCreate() {
        super.onCreate()
    }


    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        RemoteKeyboardInputService.window = rootInActiveWindow
        RemoteKeyboardInputService.moveCursor = 0
        val devices = getInstance().devices
        for (device in devices.values) {
            if (device.isReachable && device.isPaired) {
                val plugin = device.getPlugin(RemoteKeyboardPlugin::class.java)
                plugin?.sendState()
            }
        }
    }
}

object RemoteKeyboardInputService {
    var moveCursor: Int = 0
    var window : AccessibilityNodeInfo? = null
}
