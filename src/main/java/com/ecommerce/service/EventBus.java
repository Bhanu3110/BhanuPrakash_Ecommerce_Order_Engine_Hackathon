package com.ecommerce.service;

import java.util.*;
import java.util.function.Consumer;

/**
 * Task 14 – Simple synchronous in-order event bus.
 * Events execute in published order; a handler failure stops next events.
 */
public class EventBus {

    private final Map<String, List<Consumer<Map<String, Object>>>> handlers = new HashMap<>();
    private final AuditLogger audit;

    public EventBus(AuditLogger audit) {
        this.audit = audit;
    }

    public void subscribe(String eventType, Consumer<Map<String, Object>> handler) {
        handlers.computeIfAbsent(eventType, k -> new ArrayList<>()).add(handler);
    }

    public void publish(String eventType, Map<String, Object> data) {
        audit.log("EVENT: " + eventType + " | data=" + data);
        List<Consumer<Map<String, Object>>> list = handlers.getOrDefault(eventType, List.of());
        for (Consumer<Map<String, Object>> h : list) {
            h.accept(data);
        }
    }
}
