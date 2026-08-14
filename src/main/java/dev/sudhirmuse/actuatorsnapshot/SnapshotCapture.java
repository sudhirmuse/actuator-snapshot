/* Copyright 2026 Sudhir Mishra. SPDX-License-Identifier: Apache-2.0 */
package dev.sudhirmuse.actuatorsnapshot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;

final class SnapshotCapture {
    private final ObjectMapper mapper;
    private final HttpClient client;
    private final Clock clock;
    private final SnapshotRedactor redactor = new SnapshotRedactor();

    SnapshotCapture(ObjectMapper mapper, HttpClient client, Clock clock) {
        this.mapper = mapper;
        this.client = client;
        this.clock = clock;
    }

    ObjectNode capture(CaptureOptions options) throws IOException, InterruptedException {
        ObjectNode snapshot = mapper.createObjectNode();
        snapshot.put("schemaVersion", 1);
        snapshot.put("capturedAt", Instant.now(clock).toString());
        snapshot.put("baseUrl", options.baseUri().toString());
        ObjectNode endpoints = snapshot.putObject("endpoints");
        for (String endpoint : options.endpoints()) endpoints.set(endpoint, captureEndpoint(options, endpoint));
        return snapshot;
    }

    private ObjectNode captureEndpoint(CaptureOptions options, String endpoint) throws IOException, InterruptedException {
        URI uri = endpointUri(options.baseUri(), endpoint);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).GET().timeout(options.timeout())
            .header("Accept", "application/json").header("User-Agent", "actuator-snapshot/0.1.0");
        options.headers().forEach(request::header);
        HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        ObjectNode result = mapper.createObjectNode();
        result.put("status", response.statusCode());
        String contentType = response.headers().firstValue("Content-Type").orElse("");
        if (contentType.toLowerCase().contains("json") || response.body().stripLeading().startsWith("{") || response.body().stripLeading().startsWith("[")) {
            try { result.set("body", redactor.redact(mapper.readTree(response.body()))); }
            catch (IOException invalidJson) { result.put("body", response.body()); result.put("parseError", invalidJson.getMessage()); }
        } else result.put("body", response.body());
        return result;
    }

    private URI endpointUri(URI base, String endpoint) {
        String root = base.toString().replaceAll("/+$", "");
        return URI.create(root + "/" + endpoint.replaceAll("^/+", ""));
    }
}
