/* Copyright 2026 Sudhir Mishra. SPDX-License-Identifier: Apache-2.0 */
package dev.sudhirmuse.actuatorsnapshot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class SnapshotRedactor {
    JsonNode redact(JsonNode source) {
        JsonNode copy = source.deepCopy();
        redactNode(copy);
        return copy;
    }

    private void redactNode(JsonNode node) {
        if (node instanceof ObjectNode object) {
            List<Map.Entry<String, JsonNode>> fields = new ArrayList<>();
            object.properties().forEach(fields::add);
            for (Map.Entry<String, JsonNode> field : fields) {
                if (sensitive(field.getKey())) object.put(field.getKey(), "<redacted>");
                else redactNode(field.getValue());
            }
        } else if (node instanceof ArrayNode array) {
            array.forEach(this::redactNode);
        }
    }

    private boolean sensitive(String key) {
        String normalized = key.toLowerCase(Locale.ROOT);
        return normalized.matches(".*(?:password|passwd|secret|credential|authorization|cookie|token|api[-_.]?key|private[-_.]?key).*");
    }
}
