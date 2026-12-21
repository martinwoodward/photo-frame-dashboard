package com.wesbos.framecalendar;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * Serves one PDF on the local network at an unguessable path, so another device can open and print it.
 * Everything else returns 404; nothing else from the app is reachable.
 */
final class PdfShareServer {
    static final int PREFERRED_PORT = 8765;
    private static final int MAX_REQUEST = 8192;
    private final byte[] pdf;
    private final String fileName;
    private final String token;
    private final ServerSocket socket;
    private final ExecutorService connections = Executors.newFixedThreadPool(3);
    private volatile boolean stopped;

    PdfShareServer(byte[] pdf, String fileName, InetAddress address) throws IOException {
        this.pdf = pdf;
        this.fileName = fileName.replaceAll("[^A-Za-z0-9 ._-]", "");
        byte[] random = new byte[8];
        new SecureRandom().nextBytes(random);
        StringBuilder value = new StringBuilder();
        for (byte b : random) value.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
        token = value.toString();
        socket = bind(address);
        Thread accept = new Thread(this::acceptLoop, "calendar-pdf-server");
        accept.setDaemon(true);
        accept.start();
    }

    private static ServerSocket bind(InetAddress address) throws IOException {
        ServerSocket server = new ServerSocket();
        server.setReuseAddress(true);
        try {
            server.bind(new InetSocketAddress(address, PREFERRED_PORT), 8);
        } catch (IOException busy) {
            server.close();
            server = new ServerSocket();
            server.bind(new InetSocketAddress(address, 0), 8);
        }
        return server;
    }

    String url() {
        InetAddress address = socket.getInetAddress();
        return "http://" + address.getHostAddress() + ":" + socket.getLocalPort() + "/" + token;
    }

    void stop() {
        stopped = true;
        try { socket.close(); } catch (IOException ignored) { }
        connections.shutdownNow();
    }

    boolean isRunning() {
        return !stopped;
    }

    private void acceptLoop() {
        while (!stopped) {
            try {
                Socket client = socket.accept();
                try {
                    connections.execute(() -> handle(client));
                } catch (RejectedExecutionException closed) {
                    client.close();
                }
            } catch (IOException e) {
                if (!stopped) android.util.Log.w("FrameCalendar", "PDF share connection failed");
            }
        }
    }

    private void handle(Socket client) {
        try (Socket connection = client) {
            connection.setSoTimeout(10_000);
            String request = readRequestLine(connection.getInputStream());
            OutputStream out = connection.getOutputStream();
            String[] parts = request == null ? new String[0] : request.split(" ");
            boolean head = parts.length == 3 && parts[0].equals("HEAD");
            if (parts.length != 3 || !(parts[0].equals("GET") || head)) {
                respond(out, "405 Method Not Allowed", "text/plain", "Method not allowed\n".getBytes(StandardCharsets.UTF_8), false, null);
            } else if (stopped || !parts[1].equals("/" + token)) {
                respond(out, "404 Not Found", "text/plain", "Not found. The print link may have expired.\n"
                        .getBytes(StandardCharsets.UTF_8), head, null);
            } else {
                respond(out, "200 OK", "application/pdf", pdf, head, fileName);
            }
        } catch (IOException ignored) {
            // A browser closing the connection early is normal; never log request contents.
        }
    }

    private static String readRequestLine(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        String first = null;
        int previous = -1, current, lineStart = 0;
        while ((current = in.read()) != -1) {
            if (buffer.size() >= MAX_REQUEST) return null;
            buffer.write(current);
            if (previous == '\r' && current == '\n') {
                int lineLength = buffer.size() - lineStart - 2;
                if (first == null) first = new String(buffer.toByteArray(), 0, lineLength, StandardCharsets.US_ASCII);
                else if (lineLength == 0) return first;
                lineStart = buffer.size();
            }
            previous = current;
        }
        return null;
    }

    private static void respond(OutputStream out, String status, String type, byte[] body,
            boolean head, String fileName) throws IOException {
        StringBuilder headers = new StringBuilder("HTTP/1.1 ").append(status).append("\r\n")
                .append("Content-Type: ").append(type).append("\r\n")
                .append("Content-Length: ").append(body.length).append("\r\n")
                .append("Cache-Control: no-store\r\n")
                .append("X-Content-Type-Options: nosniff\r\n")
                .append("Referrer-Policy: no-referrer\r\n")
                .append("Connection: close\r\n");
        if (fileName != null) headers.append("Content-Disposition: inline; filename=\"").append(fileName).append("\"\r\n");
        out.write(headers.append("\r\n").toString().getBytes(StandardCharsets.US_ASCII));
        if (!head) out.write(body);
        out.flush();
    }

    /** The frame's private IPv4 address on the local network, preferring Wi-Fi. */
    static InetAddress lanAddress() throws SocketException {
        InetAddress fallback = null;
        for (NetworkInterface network : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!network.isUp() || network.isLoopback() || network.isVirtual()) continue;
            for (InetAddress address : Collections.list(network.getInetAddresses())) {
                if (!(address instanceof Inet4Address) || !address.isSiteLocalAddress()) continue;
                if (network.getName().startsWith("wlan")) return address;
                if (fallback == null) fallback = address;
            }
        }
        return fallback;
    }
}
