/*
 * SPDX-FileCopyrightText: 2023 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */


package org.kde.kdeconnect.Backends.MulticastBackend;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdManager.RegistrationListener;
import android.net.nsd.NsdServiceInfo;
import android.util.Log;

import org.kde.kdeconnect.Backends.BaseLink;
import org.kde.kdeconnect.Backends.BaseLinkProvider;
import org.kde.kdeconnect.Backends.LanBackend.LanLink;
import org.kde.kdeconnect.Backends.LanBackend.LanLinkProvider;
import org.kde.kdeconnect.Device;
import org.kde.kdeconnect.Helpers.DeviceHelper;
import org.kde.kdeconnect.NetworkPacket;

import java.io.UnsupportedEncodingException;
import java.net.InetAddress;
import java.net.Socket;
import java.security.cert.CertificateEncodingException;
import java.util.HashMap;
import java.util.Map;

/**
 * This BaseLinkProvider creates {@link LanLink}s to other devices on the same
 * WiFi network. The first packet sent over a socket must be an
 * {@link NetworkPacket#createIdentityPacket(Context)}.
 *
 * @see #identityPacketReceived(NetworkPacket, Socket, LanLink.ConnectionStarted)
 */
public class MulticastLinkProvider extends BaseLinkProvider {

    static final String LOG_TAG = "MulticastLink";

    static final String SERVICE_TYPE = "_kdeconnect._tcp";

    private final LanLinkProvider lanLinkProvider;

    private NsdManager mNsdManager;

    private final Context context;

    private boolean listening = false;

    private final HashMap<String, MulticastLink> visibleDevices = new HashMap<>();  //Links by device id
    @Override
    public void connectionLost(BaseLink link) {
        String deviceId = link.getDeviceId();
        visibleDevices.remove(deviceId);
        super.connectionLost(link);
    }

    public MulticastLinkProvider(Context context, LanLinkProvider lanLinkProvider) {
        this.context = context;
        this.lanLinkProvider = lanLinkProvider;
    }

    NsdManager.RegistrationListener mRegistrationListener = new NsdManager.RegistrationListener() {

        @Override
        public void onServiceRegistered(NsdServiceInfo NsdServiceInfo) {
            // Save the service name. Android may have changed it in order to
            // resolve a conflict, so update the name you initially requested
            // with the name Android actually used.
            Log.i(LOG_TAG, "Registered " + NsdServiceInfo.getServiceName());
        }

        @Override
        public void onRegistrationFailed(NsdServiceInfo serviceInfo, int errorCode) {
            // Registration failed! Put debugging code here to determine why.
            Log.e(LOG_TAG, "Registration failed");
        }

        @Override
        public void onServiceUnregistered(NsdServiceInfo arg0) {
            // Service has been unregistered. This only happens when you call
            // NsdManager.unregisterService() and pass in this listener.
            Log.w(LOG_TAG, "Service unregistered: " + arg0);
        }

        @Override
        public void onUnregistrationFailed(NsdServiceInfo serviceInfo, int errorCode) {
            // Unregistration failed. Put debugging code here to determine why.
            Log.e(LOG_TAG, "Unregister of " + serviceInfo + " failed with: " + errorCode);
        }
    };

    public void initializeNsdManager(RegistrationListener registrationListener) throws CertificateEncodingException, UnsupportedEncodingException {
        mNsdManager = (NsdManager) context.getSystemService(Context.NSD_SERVICE);
        try {
            mNsdManager.unregisterService(registrationListener);
        } catch (java.lang.IllegalArgumentException e) {
            // not yet registered, this is fine
        }

        NsdServiceInfo serviceInfo = new NsdServiceInfo();

        InetAddress address = lanLinkProvider.tcpServer.getInetAddress();
        int port = lanLinkProvider.tcpServer.getLocalPort();
        serviceInfo.setHost(address);
        serviceInfo.setPort(port);

        // Each field (key + value) needs to be < 255 bytes. All the fields combined need to be < 1300 bytes.
        String deviceName = DeviceHelper.getDeviceName(context);
        String deviceId = DeviceHelper.getDeviceId(context);
        String deviceType = DeviceHelper.getDeviceType(context).toString();
        String protocolVersion = Integer.toString(DeviceHelper.ProtocolVersion);
        serviceInfo.setAttribute("name", deviceName);
        serviceInfo.setAttribute("id", deviceId);
        serviceInfo.setAttribute("type", deviceType);
        serviceInfo.setAttribute("version", protocolVersion);

        // The name is subject to change based on conflicts with other services advertised on the same network.
        serviceInfo.setServiceName("KDE Connect on " + deviceName);
        serviceInfo.setServiceType(SERVICE_TYPE);

        //Log.d(LOG_TAG, "service: " + serviceInfo.toString());

        mNsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener);
    }

    NsdManager.DiscoveryListener discoveryListener = new NsdManager.DiscoveryListener() {

        @Override
        public void onDiscoveryStarted(String regType) {
            Log.d(LOG_TAG, "Service discovery started");
        }

        @Override
        public void onServiceFound(NsdServiceInfo service) {
            Log.d(LOG_TAG, "Service discovery success " + service);
            mNsdManager.resolveService(service, createResolveListener());
        }

        @Override
        public void onServiceLost(NsdServiceInfo service) {
            // When the network service is no longer available.
            Log.e(LOG_TAG, "service lost: " + service);
        }

        @Override
        public void onDiscoveryStopped(String serviceType) {
            Log.i(LOG_TAG, "Discovery stopped: " + serviceType);
            listening = false;
        }

        @Override
        public void onStartDiscoveryFailed(String serviceType, int errorCode) {
            Log.e(LOG_TAG, "Discovery failed: Error code:" + errorCode);
            listening = false;
        }

        @Override
        public void onStopDiscoveryFailed(String serviceType, int errorCode) {
            Log.e(LOG_TAG, "Discovery failed: Error code:" + errorCode);
            listening = false;
        }
    };


    /***
     * Returns a new listener instance since NsdManager wants a different listener each time you call resolveService
     */
    NsdManager.ResolveListener createResolveListener() {
        return new NsdManager.ResolveListener() {
            @Override
            public void onResolveFailed(NsdServiceInfo serviceInfo, int i) {
                Log.e(LOG_TAG, "Could not resolve service: " + serviceInfo);
            }

            @Override
            public void onServiceResolved(NsdServiceInfo serviceInfo) {
                Log.i(LOG_TAG, "Successfully resolved " + serviceInfo);

                MulticastLink.ResolvedDeviceInfo resolvedDeviceInfo = new MulticastLink.ResolvedDeviceInfo();
                resolvedDeviceInfo.remoteAddress = serviceInfo.getHost();
                resolvedDeviceInfo.remotePort = serviceInfo.getPort();

                Map<String, byte[]> attributes = serviceInfo.getAttributes();
                resolvedDeviceInfo.deviceName = new String(attributes.get("name"));
                resolvedDeviceInfo.deviceId = new String(attributes.get("id"));
                resolvedDeviceInfo.deviceType = Device.DeviceType.FromString(new String(attributes.get("type")));
                resolvedDeviceInfo.protocolVersion = Integer.parseInt(new String(attributes.get("version")));

                MulticastLink link = new MulticastLink(context, MulticastLinkProvider.this, resolvedDeviceInfo);
                visibleDevices.put(resolvedDeviceInfo.deviceId, link);
                //connectionAccepted(resolvedDeviceInfo.deviceId, null, null, link);
            }
        };
    }

    @Override
    public void onStart() {
        if (!listening) {
            listening = true;

            try {
                initializeNsdManager(mRegistrationListener);
            } catch (CertificateEncodingException | UnsupportedEncodingException e) {
                throw new RuntimeException(e);
            }

            mNsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener);
        }
    }

    @Override
    public void onNetworkChange() {
        // TODO: Ping all existing connections. They might not be reachable anymore.
//        onStop();
//        onStart();
    }

    @Override
    public void onStop() {
        //Log.i(LOG_TAG, "onStop");
        listening = false;
        mNsdManager.unregisterService(mRegistrationListener);
    }

    @Override
    public String getName() {
        return "MulticastLinkProvider";
    }

}