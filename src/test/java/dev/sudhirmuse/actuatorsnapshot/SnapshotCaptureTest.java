/* Copyright 2026 Sudhir Mishra. SPDX-License-Identifier: Apache-2.0 */
package dev.sudhirmuse.actuatorsnapshot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SnapshotCaptureTest {
    private HttpServer server;

    @AfterEach void stopServer() { if (server != null) server.stop(0); }

    @Test
    void capturesStatusJsonAndAuthorizationWhileRedactingBody() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/actuator/health", exchange -> {
            assertEquals("Bearer test-token", exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body = "{\"status\":\"UP\",\"details\":{\"password\":\"secret\"}}".getBytes();
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        URI base = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/actuator");
        var capture = new SnapshotCapture(new ObjectMapper(), HttpClient.newHttpClient(),
            Clock.fixed(Instant.parse("2026-08-14T00:00:00Z"), ZoneOffset.UTC));
        var result = capture.capture(new CaptureOptions(base, List.of("health"),
            Map.of("Authorization", "Bearer test-token"), Duration.ofSeconds(2)));
        assertEquals(200, result.at("/endpoints/health/status").intValue());
        assertEquals("UP", result.at("/endpoints/health/body/status").textValue());
        assertEquals("<redacted>", result.at("/endpoints/health/body/details/password").textValue());
    }

    @Test
    void rejectsEmbeddedCredentialsAndUnsafeBaseUrlParts() {
        assertThrows(IllegalArgumentException.class, () -> new CaptureOptions(
            URI.create("https://user:password@example.com/actuator"), List.of("health"), Map.of(), Duration.ofSeconds(2)));
        assertThrows(IllegalArgumentException.class, () -> new CaptureOptions(
            URI.create("https://example.com/actuator?token=x"), List.of("health"), Map.of(), Duration.ofSeconds(2)));
    }
}
