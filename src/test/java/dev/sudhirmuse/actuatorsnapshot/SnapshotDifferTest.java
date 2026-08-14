/* Copyright 2026 Sudhir Mishra. SPDX-License-Identifier: Apache-2.0 */
package dev.sudhirmuse.actuatorsnapshot;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SnapshotDifferTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void comparesNestedValuesAndAlwaysIgnoresCaptureTime() throws Exception {
        var before = mapper.readTree("{\"capturedAt\":\"one\",\"endpoints\":{\"health\":{\"status\":200,\"body\":{\"status\":\"UP\",\"uptime\":10}}}}");
        var after = mapper.readTree("{\"capturedAt\":\"two\",\"endpoints\":{\"health\":{\"status\":200,\"body\":{\"status\":\"DOWN\",\"uptime\":20}}}}");
        var changes = new SnapshotDiffer().compare(before, after, List.of("**.uptime"));
        assertEquals(1, changes.size());
        assertEquals("$.endpoints.health.body.status", changes.getFirst().path());
    }

    @Test
    void reportsAddedAndRemovedFields() throws Exception {
        var changes = new SnapshotDiffer().compare(mapper.readTree("{\"a\":1}"), mapper.readTree("{\"b\":2}"), List.of());
        assertEquals(List.of("REMOVED", "ADDED"), changes.stream().map(SnapshotChange::kind).toList());
    }

    @Test
    void acceptsRootedAndUnrootedIgnorePatterns() throws Exception {
        var before = mapper.readTree("{\"a\":{\"value\":1},\"b\":{\"value\":2}}");
        var after = mapper.readTree("{\"a\":{\"value\":3},\"b\":{\"value\":4}}");
        assertEquals(0, new SnapshotDiffer().compare(before, after, List.of("**.value")).size());
        assertEquals(1, new SnapshotDiffer().compare(before, after, List.of("$.a.value")).size());
    }
}
