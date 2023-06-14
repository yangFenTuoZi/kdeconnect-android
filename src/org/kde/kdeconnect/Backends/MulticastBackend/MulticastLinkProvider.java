/*
 * SPDX-FileCopyrightText: 2023 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */


package org.kde.kdeconnect.Backends.MulticastBackend;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdManager.RegistrationListener;
import android.net.nsd.NsdServiceInfo;
import android.util.Log;

import org.json.JSONException;
import org.kde.kdeconnect.Backends.BaseLinkProvider;
import org.kde.kdeconnect.Backends.LanBackend.LanLink;
import org.kde.kdeconnect.Device;
import org.kde.kdeconnect.Helpers.DeviceHelper;
import org.kde.kdeconnect.Helpers.SecurityHelpers.SslHelper;
import org.kde.kdeconnect.KdeConnect;
import org.kde.kdeconnect.NetworkPacket;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.util.Arrays;
import java.util.HashMap;

import javax.net.SocketFactory;
import javax.net.ssl.SSLSocket;

/**
 * This BaseLinkProvider creates {@link LanLink}s to other devices on the same
 * WiFi network. The first packet sent over a socket must be an
 * {@link NetworkPacket#createIdentityPacket(Context)}.
 *
 * @see #identityPacketReceived(NetworkPacket, Socket, LanLink.ConnectionStarted)
 */
public class MulticastLinkProvider extends BaseLinkProvider implements LanLink.LinkDisconnectedCallback {

    static final String LOG_TAG = "MulticastLink";

    static final String SERVICE_TYPE = "_kdeconnect._tcp";

    private NsdManager mNsdManager;

    private final static int MIN_PORT = 1716;
    private final static int MAX_PORT = 1764;
    final static int PAYLOAD_TRANSFER_MIN_PORT = 1739;

    private final Context context;

    private final HashMap<String, MulticastLink> visibleComputers = new HashMap<>();  //Links by device id

    private ServerSocket tcpServer;

    private boolean listening = false;

    @Override // SocketClosedCallback
    public void linkDisconnected(LanLink brokenLink) {
        String deviceId = brokenLink.getDeviceId();
        visibleComputers.remove(deviceId);
        connectionLost(brokenLink);
    }

    // They received my mDNS broadcast and are connecting to me. The first thing they send should be their identity.
    private void tcpPacketReceived(Socket socket) {

        writeIdentity(socket);
        NetworkPacket otherIdentity = readIdentity(socket);

        if (!otherIdentity.getType().equals(NetworkPacket.PACKET_TYPE_IDENTITY)) {
            Log.e(LOG_TAG, "Expecting an identity package instead of " + otherIdentity.getType());
            return;
        }

        Log.i(LOG_TAG, "Identity package received from a TCP connection from " + otherIdentity.getString("deviceName"));
        identityPacketReceived(otherIdentity, socket, LanLink.ConnectionStarted.Locally);
    }

    private void configureSocket(Socket socket) {
        try {
            socket.setKeepAlive(true);
        } catch (SocketException e) {
            Log.e(LOG_TAG, "Exception", e);
        }
    }

    /**
     * Called when a new 'identity' packet is received. Those are passed here by
     * {@link #tcpPacketReceived(Socket)}
     * <p>
     * If the remote device should be connected, this calls {@link #addLink}.
     * Otherwise, if there was an Exception, we unpair from that device.
     * </p>
     *
     * @param identityPacket    identity of a remote device
     * @param socket            a new Socket, which should be used to receive packets from the remote device
     * @param connectionStarted which side started this connection
     */
    private void identityPacketReceived(final NetworkPacket identityPacket, final Socket socket, final LanLink.ConnectionStarted connectionStarted) {

        String myId = DeviceHelper.getDeviceId(context);
        final String deviceId = identityPacket.getString("deviceId");
        if (deviceId.equals(myId)) {
            Log.e(LOG_TAG, "Somehow I'm connected to myself, ignoring. This should not happen.");
            return;
        }

        // If I'm the TCP server I will be the SSL client and viceversa.
        final boolean clientMode = (connectionStarted == LanLink.ConnectionStarted.Locally);

        // Do the SSL handshake
        try {
            SharedPreferences preferences = context.getSharedPreferences("trusted_devices", Context.MODE_PRIVATE);
            boolean isDeviceTrusted = preferences.getBoolean(deviceId, false);

            if (isDeviceTrusted && !SslHelper.isCertificateStored(context, deviceId)) {
                //Device paired with and old version, we can't use it as we lack the certificate
                Device device = KdeConnect.getInstance().getDevice(deviceId);
                if (device == null) {
                    return;
                }
                device.unpair();
                //Retry as unpaired
                identityPacketReceived(identityPacket, socket, connectionStarted);
            }

            Log.i(LOG_TAG, "Starting SSL handshake with " + identityPacket.getString("deviceName") + " trusted:" + isDeviceTrusted);

            final SSLSocket sslsocket = SslHelper.convertToSslSocket(context, socket, deviceId, isDeviceTrusted, clientMode);
            sslsocket.addHandshakeCompletedListener(event -> {
                String mode = clientMode ? "client" : "server";
                try {
                    Certificate certificate = event.getPeerCertificates()[0];
                    Log.i(LOG_TAG, "Handshake as " + mode + " successful with " + identityPacket.getString("deviceName") + " secured with " + event.getCipherSuite());
                    addLink(deviceId, certificate, identityPacket, sslsocket);
                } catch (Exception e) {
                    Log.e(LOG_TAG, "Handshake as " + mode + " failed with " + identityPacket.getString("deviceName"), e);
                    Device device = KdeConnect.getInstance().getDevice(deviceId);
                    if (device == null) {
                        return;
                    }
                    device.unpair();
                }
            });
            //Handshake is blocking, so do it on another thread and free this thread to keep receiving new connection
            new Thread(() -> {
                try {
                    synchronized (this) {
                        sslsocket.startHandshake();
                    }
                } catch (Exception e) {
                    Log.e(LOG_TAG, "Handshake failed with " + identityPacket.getString("deviceName"), e);

                    //String[] ciphers = sslsocket.getSupportedCipherSuites();
                    //for (String cipher : ciphers) {
                    //    Log.i("SupportedCiphers","cipher: " + cipher);
                    //}
                }
            }).start();
        } catch (Exception e) {
            Log.e(LOG_TAG, "Exception", e);
        }

    }

    /**
     * Add or update a link in the {@link #visibleComputers} map.
     */
    private void addLink(String deviceId, Certificate certificate, final NetworkPacket identityPacket, SSLSocket socket) throws IOException {
        MulticastLink currentLink = visibleComputers.get(deviceId);
        if (currentLink != null) {
            //Update old link
            Log.i(LOG_TAG, "Reusing same link for device " + deviceId);
            final Socket oldSocket = currentLink.reset(socket);
            //Log.e(LOG_TAG, "Replacing socket. old: "+ oldSocket.hashCode() + " - new: "+ socket.hashCode());
        } else {
            Log.i(LOG_TAG, "Creating a new link for device " + deviceId);
            //Let's create the link
            MulticastLink link = new MulticastLink(context, deviceId, this, socket);
            visibleComputers.put(deviceId, link);
            connectionAccepted(deviceId, certificate, identityPacket, link);
        }
    }

    public MulticastLinkProvider(Context context) {
        this.context = context;
    }

    private void writeIdentity(Socket socket) {
        try {
            OutputStream out = socket.getOutputStream();
            NetworkPacket myIdentity = NetworkPacket.createIdentityPacket(context);
            out.write(myIdentity.serialize().getBytes());
            out.flush();
        } catch (IOException e) {
            Log.e(LOG_TAG, "Unable to get stream from socket", e);
            return;
        } catch (JSONException e) {
            Log.e(LOG_TAG, "Unable to deserialize JSON", e);
        }
    }

    private NetworkPacket readIdentity(Socket socket) {
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            String message = reader.readLine();
            return NetworkPacket.unserialize(message);
            //Log.e(LOG_TAG, "Received TCP packet: "+networkPacket.serialize());
        } catch (Exception e) {
            Log.e(LOG_TAG, "Exception while receiving TCP packet", e);
            return null;
        }
    }

    private void setupTcpListener() {
        try {
            tcpServer = openServerSocketOnFreePort(MIN_PORT);
        } catch (Exception e) {
            Log.e(LOG_TAG, "Error creating tcp server", e);
            return;
        }
        new Thread(() -> {
            while (listening) {
                try {
                    Socket socket = tcpServer.accept();
                    configureSocket(socket);
                    tcpPacketReceived(socket);
                } catch (Exception e) {
                    Log.e(LOG_TAG, "TcpReceive exception", e);
                }
            }
            Log.w(LOG_TAG, "Stopping TCP listener");
        }).start();

    }

    static ServerSocket openServerSocketOnFreePort(int minPort) throws IOException {
        int tcpPort = minPort;
        while (tcpPort <= MAX_PORT) {
            try {
                ServerSocket candidateServer = new ServerSocket();
                candidateServer.bind(new InetSocketAddress(tcpPort));
                Log.i(LOG_TAG, "Using port " + tcpPort);
                return candidateServer;
            } catch (IOException e) {
                tcpPort++;
                if (tcpPort == MAX_PORT) {
                    Log.e(LOG_TAG, "No ports available");
                    throw e; //Propagate exception
                }
            }
        }
        throw new RuntimeException("This should not be reachable");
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

        InetAddress address = this.tcpServer.getInetAddress();
        int port = this.tcpServer.getLocalPort();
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

        // Called as soon as service discovery begins.
        @Override
        public void onDiscoveryStarted(String regType) {
            Log.d(LOG_TAG, "Service discovery started");
        }

        @Override
        public void onServiceFound(NsdServiceInfo service) {
            Log.d(LOG_TAG, "Service discovery success" + service);
            mNsdManager.resolveService(service, resolveListener);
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

    NsdManager.ResolveListener resolveListener = new NsdManager.ResolveListener() {
        @Override
        public void onResolveFailed(NsdServiceInfo serviceInfo, int i) {
            Log.e(LOG_TAG, "Could not resolve service: " + serviceInfo);
        }

        @Override
        public void onServiceResolved(NsdServiceInfo serviceInfo) {
            Log.i(LOG_TAG, "Successfully resolved " + serviceInfo);

            InetAddress hostname = serviceInfo.getHost();
            int remotePort = serviceInfo.getPort();
            Log.e("ASDASDASD", hostname.toString());
            Log.e("ASDASDASD", Arrays.toString(serviceInfo.getAttributes().keySet().toArray()));

            SocketFactory socketFactory = SocketFactory.getDefault();
            Socket socket;
            try {
                socket = socketFactory.createSocket(hostname, remotePort);
            } catch (IOException e) {
                Log.e(LOG_TAG, "Unable to open socket to mDNS remote: " + serviceInfo, e);
                return;
            }

            writeIdentity(socket);
            NetworkPacket otherIdentity = readIdentity(socket);

            try {
                Log.i(LOG_TAG, "Got identity: " + otherIdentity.serialize());
            } catch (JSONException e) {
                Log.e(LOG_TAG, "Got identity, but unable to serialize!", e);
                return;
            }
        }
    };

    @Override
    public void onStart() {
        if (!listening) {
            listening = true;

            // Need to set up TCP before setting up mDNS because we need to know the TCP listening
            // address and port
            setupTcpListener();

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
//        onStop();
//        onStart();
    }

    @Override
    public void onStop() {
        //Log.i(LOG_TAG, "onStop");
        listening = false;
        try {
            tcpServer.close();
        } catch (Exception e) {
            Log.e(LOG_TAG, "Exception", e);
        }
        mNsdManager.unregisterService(mRegistrationListener);
    }

    @Override
    public String getName() {
        return "MulticastLinkProvider";
    }

}