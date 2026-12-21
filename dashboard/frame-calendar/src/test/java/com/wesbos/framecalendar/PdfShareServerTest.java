package com.wesbos.framecalendar;

import static org.junit.Assert.*;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import org.junit.Test;

public class PdfShareServerTest {
    private static HttpURLConnection open(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(2000);
        connection.setReadTimeout(2000);
        return connection;
    }

    @Test public void servesOnlyThePdfAtItsTokenUntilStopped() throws Exception {
        byte[] pdf = "%PDF-1.4 test".getBytes("US-ASCII");
        PdfShareServer server = new PdfShareServer(pdf, "Calendar Dec 2026 - Feb 2027.pdf",
                InetAddress.getLoopbackAddress());
        String url = server.url();
        try {
            assertTrue(url.matches("http://127\\.0\\.0\\.1:\\d+/[0-9a-f]{16}"));
            HttpURLConnection ok = open(url);
            assertEquals(200, ok.getResponseCode());
            assertEquals("application/pdf", ok.getContentType());
            assertEquals("inline; filename=\"Calendar Dec 2026 - Feb 2027.pdf\"",
                    ok.getHeaderField("Content-Disposition"));
            try (InputStream in = ok.getInputStream()) {
                assertArrayEquals(pdf, CalendarStore.read(in).getBytes("US-ASCII"));
            }
            String root = url.substring(0, url.lastIndexOf('/') + 1);
            assertEquals(404, open(root).getResponseCode());
            assertEquals(404, open(url + "0").getResponseCode());
            HttpURLConnection post = open(url);
            post.setRequestMethod("POST");
            post.setDoOutput(true);
            post.getOutputStream().close();
            assertEquals(405, post.getResponseCode());
        } finally {
            server.stop();
        }
        try {
            open(url).getResponseCode();
            fail("Stopped server still accepted connections");
        } catch (IOException expected) {
            // Connection refused once sharing stops.
        }
    }
}
