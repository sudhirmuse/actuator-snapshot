/* Copyright 2026 Sudhir Mishra. SPDX-License-Identifier: Apache-2.0 */
package dev.sudhirmuse.actuatorsnapshot;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SnapshotRedactorTest {
    @Test
    void recursivelyRedactsSensitiveObjectFields() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        var source = mapper.readTree("{\"password\":\"one\",\"nested\":{\"apiKey\":\"two\",\"safe\":7},\"items\":[{\"token\":\"three\"}]}");
        var result = new SnapshotRedactor().redact(source);
        assertEquals("<redacted>", result.get("password").textValue());
        assertEquals("<redacted>", result.at("/nested/apiKey").textValue());
        assertEquals(7, result.at("/nested/safe").intValue());
        assertEquals("<redacted>", result.at("/items/0/token").textValue());
    }
}
