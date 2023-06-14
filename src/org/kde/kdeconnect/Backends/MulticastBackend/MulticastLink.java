/*
 * SPDX-FileCopyrightText: 2023 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.Backends.MulticastBackend;

import android.content.Context;

import androidx.annotation.NonNull;

import org.kde.kdeconnect.Backends.BaseLink;
import org.kde.kdeconnect.Backends.LanBackend.LanLink;
import org.kde.kdeconnect.Device;
import org.kde.kdeconnect.NetworkPacket;

import java.io.IOException;
import java.net.InetAddress;

public class MulticastLink extends BaseLink {

    static class ResolvedDeviceInfo {
        public InetAddress remoteAddress;
        public int remotePort;
        String deviceName;
        String deviceId;
        Device.DeviceType deviceType;
        int protocolVersion;
    }

    ResolvedDeviceInfo resolvedDeviceInfo;

    LanLink lanLink;

    public MulticastLink(Context context, MulticastLinkProvider linkProvider, ResolvedDeviceInfo resolvedDeviceInfo) {
        super(context, resolvedDeviceInfo.deviceId, linkProvider);
        this.resolvedDeviceInfo = resolvedDeviceInfo;
    }

    @Override
    public String getName() {
        return "MulticastLink";
    }

    @Override
    public boolean sendPacket(@NonNull NetworkPacket np, @NonNull Device.SendPacketStatusCallback callback, boolean sendPayloadFromSameThread) throws IOException {
        return false;
    }
}
