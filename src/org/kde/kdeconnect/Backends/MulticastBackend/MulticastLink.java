/*
 * SPDX-FileCopyrightText: 2023 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.Backends.MulticastBackend;

import android.content.Context;

import org.kde.kdeconnect.Backends.LanBackend.LanLink;

import java.io.IOException;

import javax.net.ssl.SSLSocket;

public class MulticastLink extends LanLink {
    public MulticastLink(Context context, String deviceId, MulticastLinkProvider linkProvider, SSLSocket socket) throws IOException {
        super(context, deviceId, linkProvider, linkProvider, socket);
    }
}
