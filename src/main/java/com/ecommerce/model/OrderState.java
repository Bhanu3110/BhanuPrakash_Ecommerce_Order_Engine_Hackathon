package com.ecommerce.model;

import java.util.List;
import java.util.Map;

public enum OrderState {
    CREATED,
    PENDING_PAYMENT,
    PAID,
    SHIPPED,
    DELIVERED,
    FAILED,
    CANCELLED;

    private static final Map<OrderState, List<OrderState>> TRANSITIONS = Map.of(
        CREATED,         List.of(PENDING_PAYMENT, CANCELLED),
        PENDING_PAYMENT, List.of(PAID, FAILED),
        PAID,            List.of(SHIPPED, CANCELLED),
        SHIPPED,         List.of(DELIVERED),
        DELIVERED,       List.of(),
        FAILED,          List.of(),
        CANCELLED,       List.of()
    );

    public boolean canTransitionTo(OrderState next) {
        return TRANSITIONS.getOrDefault(this, List.of()).contains(next);
    }

    public boolean isTerminal() {
        return this == FAILED || this == CANCELLED;
    }

    public OrderState nextForward() {
        return TRANSITIONS.getOrDefault(this, List.of())
            .stream()
            .filter(s -> !s.isTerminal())
            .findFirst()
            .orElse(null);
    }
}
