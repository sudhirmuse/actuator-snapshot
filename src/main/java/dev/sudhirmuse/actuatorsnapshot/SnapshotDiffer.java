/* Copyright 2026 Sudhir Mishra. SPDX-License-Identifier: Apache-2.0 */
package dev.sudhirmuse.actuatorsnapshot;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

final class SnapshotDiffer {
    List<SnapshotChange> compare(JsonNode before, JsonNode after, List<String> ignoredPatterns) {
        List<SnapshotChange> changes = new ArrayList<>();
        compare("$", before, after, ignoredPatterns, changes);
        return List.copyOf(changes);
    }

    private void compare(String path, JsonNode before, JsonNode after, List<String> ignores, List<SnapshotChange> output) {
        if (ignored(path, ignores)) return;
        if (before == null || before.isMissingNode()) { output.add(new SnapshotChange("ADDED", path, "", render(after))); return; }
        if (after == null || after.isMissingNode()) { output.add(new SnapshotChange("REMOVED", path, render(before), "")); return; }
        if (before.isObject() && after.isObject()) {
            Set<String> names = new TreeSet<>();
            before.fieldNames().forEachRemaining(names::add);
            after.fieldNames().forEachRemaining(names::add);
            for (String name : names) compare(path + "." + name, before.get(name), after.get(name), ignores, output);
        } else if (before.isArray() && after.isArray()) {
            int maximum = Math.max(before.size(), after.size());
            for (int index = 0; index < maximum; index++) {
                compare(path + "[" + index + "]", index < before.size() ? before.get(index) : null,
                    index < after.size() ? after.get(index) : null, ignores, output);
            }
        } else if (!before.equals(after)) output.add(new SnapshotChange("CHANGED", path, render(before), render(after)));
    }

    private boolean ignored(String path, List<String> patterns) {
        if (path.equals("$.capturedAt")) return true;
        return patterns.stream().anyMatch(pattern -> globMatches(path, pattern));
    }

    private boolean globMatches(String path, String pattern) {
        String normalized = pattern.startsWith("$") ? pattern : "$." + pattern;
        String regex = normalized.replace("$", "\\$").replace(".", "\\.").replace("[", "\\[").replace("]", "\\]")
            .replace("**", "§§").replace("*", "[^.\\[\\]]+").replace("§§", ".*");
        return path.matches(regex);
    }

    private String render(JsonNode node) { return node == null ? "" : node.isTextual() ? node.textValue() : node.toString(); }
}
