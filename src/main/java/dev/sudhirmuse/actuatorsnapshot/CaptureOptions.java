/* Copyright 2026 Sudhir Mishra. SPDX-License-Identifier: Apache-2.0 */
package dev.sudhirmuse.actuatorsnapshot;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

record CaptureOptions(URI baseUri, List<String> endpoints, Map<String, String> headers, Duration timeout) {
    CaptureOptions {
        endpoints = List.copyOf(endpoints);
        headers = Map.copyOf(headers);
        if (!List.of("http", "https").contains(baseUri.getScheme())) throw new IllegalArgumentException("URL must use http or https");
        if (baseUri.getUserInfo() != null) throw new IllegalArgumentException("URL must not contain embedded credentials");
        if (baseUri.getQuery() != null || baseUri.getFragment() != null) throw new IllegalArgumentException("Base URL must not contain a query or fragment");
        if (endpoints.isEmpty()) throw new IllegalArgumentException("At least one endpoint is required");
        if (timeout.isNegative() || timeout.isZero()) throw new IllegalArgumentException("Timeout must be positive");
        endpoints.forEach(endpoint -> {
            if (!endpoint.matches("[A-Za-z0-9/_-]+")) throw new IllegalArgumentException("Invalid endpoint: " + endpoint);
        });
    }
}
