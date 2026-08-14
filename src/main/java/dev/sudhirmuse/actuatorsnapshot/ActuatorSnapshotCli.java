/* Copyright 2026 Sudhir Mishra. SPDX-License-Identifier: Apache-2.0 */
package dev.sudhirmuse.actuatorsnapshot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ActuatorSnapshotCli {
    private static final ObjectMapper MAPPER = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    private ActuatorSnapshotCli() {}

    public static void main(String[] args) {
        int code = run(args, System.getenv());
        if (code != 0) System.exit(code);
    }

    static int run(String[] args, Map<String, String> environment) {
        if (args.length == 0 || List.of("--help", "-h").contains(args[0])) { printHelp(); return 0; }
        try {
            return switch (args[0]) {
                case "capture" -> capture(slice(args), environment);
                case "compare" -> compare(slice(args));
                default -> throw new IllegalArgumentException("Unknown command: " + args[0]);
            };
        } catch (IOException | InterruptedException | IllegalArgumentException exception) {
            if (exception instanceof InterruptedException) Thread.currentThread().interrupt();
            System.err.println("Actuator Snapshot failed: " + exception.getMessage());
            return 2;
        }
    }

    private static int capture(String[] args, Map<String, String> environment) throws IOException, InterruptedException {
        String url = null, output = null, bearerEnv = null, basicEnv = null;
        List<String> endpoints = List.of("health", "info");
        int timeoutSeconds = 10;
        for (int index = 0; index < args.length; index++) {
            switch (args[index]) {
                case "--url" -> url = value(args, ++index, "--url");
                case "--output" -> output = value(args, ++index, "--output");
                case "--endpoints" -> endpoints = split(value(args, ++index, "--endpoints"));
                case "--bearer-env" -> bearerEnv = value(args, ++index, "--bearer-env");
                case "--basic-env" -> basicEnv = value(args, ++index, "--basic-env");
                case "--timeout" -> timeoutSeconds = Integer.parseInt(value(args, ++index, "--timeout"));
                default -> throw new IllegalArgumentException("Unknown capture option: " + args[index]);
            }
        }
        if (url == null || output == null) throw new IllegalArgumentException("capture requires --url and --output");
        if (bearerEnv != null && basicEnv != null) throw new IllegalArgumentException("Choose bearer or basic authentication, not both");
        Map<String, String> headers = new LinkedHashMap<>();
        if (bearerEnv != null) headers.put("Authorization", "Bearer " + requiredEnvironment(environment, bearerEnv));
        if (basicEnv != null) headers.put("Authorization", "Basic " + Base64.getEncoder().encodeToString(requiredEnvironment(environment, basicEnv).getBytes(StandardCharsets.UTF_8)));
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(timeoutSeconds)).followRedirects(HttpClient.Redirect.NEVER).build();
        var snapshot = new SnapshotCapture(MAPPER, client, Clock.systemUTC()).capture(
            new CaptureOptions(URI.create(url), endpoints, headers, Duration.ofSeconds(timeoutSeconds)));
        MAPPER.writeValue(Path.of(output).toFile(), snapshot);
        System.out.println("Captured " + endpoints.size() + " endpoints to " + Path.of(output).toAbsolutePath());
        return 0;
    }

    private static int compare(String[] args) throws IOException {
        boolean json = false, fail = false;
        List<String> ignores = new ArrayList<>();
        List<String> files = new ArrayList<>();
        for (int index = 0; index < args.length; index++) {
            switch (args[index]) {
                case "--json" -> json = true;
                case "--fail-on-change" -> fail = true;
                case "--ignore" -> ignores.addAll(split(value(args, ++index, "--ignore")));
                default -> files.add(args[index]);
            }
        }
        if (files.size() != 2) throw new IllegalArgumentException("compare requires two snapshot files");
        JsonNode before = MAPPER.readTree(Path.of(files.get(0)).toFile());
        JsonNode after = MAPPER.readTree(Path.of(files.get(1)).toFile());
        List<SnapshotChange> changes = new SnapshotDiffer().compare(before, after, ignores);
        System.out.print(json ? changesJson(changes) : changesText(changes));
        return fail && !changes.isEmpty() ? 3 : 0;
    }

    private static String changesText(List<SnapshotChange> changes) {
        if (changes.isEmpty()) return "No snapshot changes found.\n";
        StringBuilder output = new StringBuilder();
        changes.forEach(item -> output.append('[').append(item.kind()).append("] ").append(item.path())
            .append(item.kind().equals("CHANGED") ? ": " + item.before() + " -> " + item.after()
                : item.kind().equals("ADDED") ? ": " + item.after() : ": " + item.before()).append('\n'));
        return output.toString();
    }

    private static String changesJson(List<SnapshotChange> changes) throws IOException { return MAPPER.writeValueAsString(changes) + "\n"; }
    private static String[] slice(String[] values) { return java.util.Arrays.copyOfRange(values, 1, values.length); }
    private static String value(String[] args, int index, String option) {
        if (index >= args.length) throw new IllegalArgumentException(option + " requires a value");
        return args[index];
    }
    private static List<String> split(String value) { return java.util.Arrays.stream(value.split(",")).map(String::strip).filter(item -> !item.isEmpty()).toList(); }
    private static String requiredEnvironment(Map<String, String> environment, String name) {
        String value = environment.get(name);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Environment variable " + name + " is missing or blank");
        return value;
    }
    private static void printHelp() {
        System.out.println("Usage:\n  actuator-snapshot capture --url URL --output FILE [--endpoints LIST] [--bearer-env NAME|--basic-env NAME] [--timeout SECONDS]\n  actuator-snapshot compare [--json] [--ignore GLOBS] [--fail-on-change] BEFORE AFTER");
    }
}
