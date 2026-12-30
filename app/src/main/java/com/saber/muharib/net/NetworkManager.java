package com.saber.muharib.net;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

public class NetworkManager {
    public interface Listener {
        void onConnected(boolean host, String selfId);
        void onMessage(JSONObject msg, String fromId);
        void onDisconnected(String reason);
        void onLog(String text);
    }

    private static final String TAG = "SaberNet";
    private final Listener listener;
    private final Context ctx;
    private volatile boolean running = false;
    private volatile boolean isHost = false;
    private String selfId = "";
    private ServerSocket server;
    private Socket relaySocket;
    private final List<Peer> peers = Collections.synchronizedList(new ArrayList<Peer>());
    private final ConcurrentLinkedQueue<String> outbox = new ConcurrentLinkedQueue<>();
    private Thread acceptThread, readerThread, writerThread;
    private int peerSeq = 1;

    private static final class Peer {
        Socket socket;
        BufferedWriter writer;
        BufferedReader reader;
        String id;
        String name = "محارب";
        boolean relayPeer = false;
        volatile boolean closed = false;
    }

    public NetworkManager(Context ctx, Listener listener) {
        this.ctx = ctx;
        this.listener = listener;
    }

    public boolean isHost() { return isHost; }
    public boolean isRunning() { return running; }
    public String selfId() { return selfId; }

    public static String localIp(Context ctx) {
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null && wm.getConnectionInfo() != null) {
                int ip = wm.getConnectionInfo().getIpAddress();
                if (ip != 0) {
                    return String.format("%d.%d.%d.%d", ip & 0xff, (ip >> 8) & 0xff, (ip >> 16) & 0xff, (ip >> 24) & 0xff);
                }
            }
        } catch (Throwable ignored) {}
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface ni = ifaces.nextElement();
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (!a.isLoopbackAddress() && a.getHostAddress().indexOf(':') < 0) {
                        return a.getHostAddress();
                    }
                }
            }
        } catch (SocketException ignored) {}
        return "192.168.43.1";
    }

    public void startHost(int port) {
        stop();
        isHost = true;
        selfId = "host";
        try {
            server = new ServerSocket(port);
            server.setReuseAddress(true);
            running = true;
            startWriter(null);
            acceptThread = new Thread(() -> {
                while (running && !server.isClosed()) {
                    try {
                        Socket s = server.accept();
                        s.setTcpNoDelay(true);
                        Peer p = new Peer();
                        p.socket = s;
                        p.id = "p" + (peerSeq++);
                        p.writer = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
                        p.reader = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                        peers.add(p);
                        listener.onLog("انضم لاعب: " + p.id);
                        Thread rt = new Thread(() -> readLoop(p), "saber-read-" + p.id);
                        rt.setDaemon(true);
                        rt.start();
                    } catch (IOException e) {
                        if (running) listener.onLog("خطأ قبول اتصال: " + e.getMessage());
                    }
                }
            }, "saber-accept");
            acceptThread.setDaemon(true);
            acceptThread.start();
            listener.onConnected(true, selfId);
        } catch (IOException e) {
            running = false;
            listener.onDisconnected("تعذّر فتح الغرفة: " + e.getMessage());
        }
    }

    public void connect(String address, int port, String roomCode) {
        stop();
        isHost = false;
        try {
            relaySocket = new Socket();
            relaySocket.setTcpNoDelay(true);
            relaySocket.connect(new java.net.InetSocketAddress(address, port), 8000);
            Peer p = new Peer();
            p.socket = relaySocket;
            p.id = "host";
            p.writer = new BufferedWriter(new OutputStreamWriter(relaySocket.getOutputStream(), StandardCharsets.UTF_8));
            p.reader = new BufferedReader(new InputStreamReader(relaySocket.getInputStream(), StandardCharsets.UTF_8));
            peers.add(p);
            running = true;
            if (roomCode != null && !roomCode.isEmpty()) {
                p.writer.write("{\"t\":\"room\",\"action\":\"join\",\"code\":\"" + roomCode.replace("\"", "") + "\"}\n");
                p.writer.flush();
            }
            startWriter(p);
            readerThread = new Thread(() -> readLoop(p), "saber-client-read");
            readerThread.setDaemon(true);
            readerThread.start();
            listener.onConnected(false, "client");
        } catch (IOException e) {
            running = false;
            listener.onDisconnected("تعذّر الاتصال: " + e.getMessage());
        }
    }

    public void startRelayHost(String relayAddress, int relayPort, String code) {
        stop();
        isHost = true;
        selfId = "host";
        try {
            relaySocket = new Socket();
            relaySocket.setTcpNoDelay(true);
            relaySocket.connect(new java.net.InetSocketAddress(relayAddress, relayPort), 8000);
            Peer p = new Peer();
            p.socket = relaySocket;
            p.id = "relay";
            p.relayPeer = true;
            p.writer = new BufferedWriter(new OutputStreamWriter(relaySocket.getOutputStream(), StandardCharsets.UTF_8));
            p.reader = new BufferedReader(new InputStreamReader(relaySocket.getInputStream(), StandardCharsets.UTF_8));
            peers.add(p);
            running = true;
            p.writer.write("{\"t\":\"room\",\"action\":\"create\",\"code\":\"" + code.replace("\"", "") + "\"}\n");
            p.writer.flush();
            startWriter(p);
            readerThread = new Thread(() -> readLoop(p), "saber-relay-read");
            readerThread.setDaemon(true);
            readerThread.start();
            listener.onConnected(true, selfId);
        } catch (IOException e) {
            running = false;
            listener.onDisconnected("تعذّر الاتصال بالخادم: " + e.getMessage());
        }
    }

    private void startWriter(Peer direct) {
        writerThread = new Thread(() -> {
            while (running) {
                String line = outbox.poll();
                if (line == null) {
                    try { Thread.sleep(8); } catch (InterruptedException ignored) {}
                    continue;
                }
                if (isHost) broadcastRaw(line, direct == null ? null : direct.id);
                else if (direct != null && !direct.closed) {
                    try {
                        synchronized (direct) {
                            direct.writer.write(line);
                            direct.writer.flush();
                        }
                    } catch (IOException e) {
                        fail("انقطع الاتصال بالخادم");
                    }
                }
            }
        }, "saber-writer");
        writerThread.setDaemon(true);
        writerThread.start();
    }

    private void readLoop(Peer p) {
        try {
            String line;
            while (running && (line = p.reader.readLine()) != null) {
                if (line.length() > 65536) continue;
                try {
                    JSONObject obj = new JSONObject(line);
                    if (isHost && obj.optString("t").equals("hello")) {
                        p.name = obj.optString("name", "محارب");
                        JSONObject welcome = new JSONObject();
                        welcome.put("t", "welcome");
                        welcome.put("id", p.id);
                        welcome.put("seed", (long) (Math.random() * 1_000_000_000L));
                        sendTo(p.id, welcome.toString());
                        listener.onMessage(obj, p.id);
                    } else {
                        listener.onMessage(obj, p.id);
                    }
                } catch (JSONException ignored) {}
            }
        } catch (IOException ignored) {}
        if (p.closed) return;
        p.closed = true;
        peers.remove(p);
        if (!isHost) fail("انقطع الاتصال بالمضيف");
        else listener.onLog("غادر لاعب: " + p.id);
    }

    private void fail(String reason) {
        if (!running) return;
        stop();
        listener.onDisconnected(reason);
    }

    public void send(JSONObject obj) {
        if (!running) return;
        outbox.add(obj.toString() + "\n");
    }

    public void sendTo(String peerId, String line) {
        synchronized (peers) {
            for (Peer p : peers) {
                if (p.id.equals(peerId) && !p.closed) {
                    try {
                        synchronized (p) {
                            p.writer.write(line);
                            p.writer.flush();
                        }
                    } catch (IOException ignored) {}
                    return;
                }
            }
        }
    }

    public void broadcast(JSONObject obj) {
        if (!running) return;
        if (isHost) broadcastRaw(obj.toString() + "\n", null);
        else send(obj);
    }

    private void broadcastRaw(String line, String excludeId) {
        synchronized (peers) {
            for (Peer p : peers) {
                if (p.closed || p.relayPeer || p.id.equals(excludeId)) continue;
                try {
                    synchronized (p) {
                        p.writer.write(line);
                        p.writer.flush();
                    }
                } catch (IOException e) {
                    p.closed = true;
                }
            }
            peers.removeIf(p -> p.closed);
        }
    }

    public int peerCount() {
        int n = 0;
        synchronized (peers) {
            for (Peer p : peers) if (!p.closed && !p.id.equals("relay")) n++;
        }
        return n;
    }

    public void stop() {
        running = false;
        try { if (server != null) server.close(); } catch (IOException ignored) {}
        server = null;
        synchronized (peers) {
            for (Peer p : peers) {
                p.closed = true;
                try { p.socket.close(); } catch (IOException ignored) {}
            }
            peers.clear();
        }
        relaySocket = null;
        outbox.clear();
    }
}
