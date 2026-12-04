package dev.seniortrainer.core.diagnostics;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

public final class ThreadDumpAnalyzer {

    private ThreadDumpAnalyzer() {
    }

    public static Set<String> findDeadlockedThreads(String threadDump) {
        Objects.requireNonNull(threadDump, "threadDump");

        Map<String, String> lockOwner = new HashMap<>();
        Map<String, String> waitingFor = new LinkedHashMap<>();

        String currentThread = null;
        for (String rawLine : threadDump.split("\\R")) {
            String line = rawLine.strip();
            if (line.startsWith("\"")) {
                int closingQuote = line.indexOf('"', 1);
                if (closingQuote > 1) {
                    currentThread = line.substring(1, closingQuote);
                }
            } else if (currentThread != null && line.startsWith("- locked <")) {
                String lockId = extractLockId(line);
                if (lockId != null) {
                    lockOwner.put(lockId, currentThread);
                }
            } else if (currentThread != null && line.startsWith("- waiting to lock <")) {
                String lockId = extractLockId(line);
                if (lockId != null) {
                    waitingFor.put(currentThread, lockId);
                }
            }
        }

        Map<String, String> edges = new HashMap<>();
        for (Map.Entry<String, String> entry : waitingFor.entrySet()) {
            String owner = lockOwner.get(entry.getValue());
            if (owner != null && !owner.equals(entry.getKey())) {
                edges.put(entry.getKey(), owner);
            }
        }

        Set<String> deadlocked = new TreeSet<>();
        for (String start : edges.keySet()) {
            Set<String> path = new LinkedHashSet<>();
            String node = start;
            while (node != null && path.add(node)) {
                node = edges.get(node);
            }
            if (start.equals(node)) {
                deadlocked.addAll(path);
            }
        }
        return deadlocked;
    }

    private static String extractLockId(String line) {
        int open = line.indexOf('<');
        int close = open < 0 ? -1 : line.indexOf('>', open);
        return open >= 0 && close > open ? line.substring(open + 1, close) : null;
    }
}
