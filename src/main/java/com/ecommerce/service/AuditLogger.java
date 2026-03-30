package com.ecommerce.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Task 16 – Immutable audit log.
 * Entries are append-only; callers receive an unmodifiable copy.
 */
public class AuditLogger {
    private static final DateTimeFormatter FMT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final List<String> logs = new ArrayList<>();

    public synchronized void log(String message) {
        String entry = "[" + LocalDateTime.now().format(FMT) + "] " + message;
        logs.add(entry);
        System.out.println("  📝 LOG: " + message);
    }

    /** Returns an unmodifiable view — the log is immutable from outside. */
    public synchronized List<String> getLogs() {
        return Collections.unmodifiableList(new ArrayList<>(logs));
    }
}
