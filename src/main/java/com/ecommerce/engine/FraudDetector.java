package com.ecommerce.engine;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Task 17 – Fraud Detection.
 *   • ≥ 3 orders per minute  → flag user
 *   • Order total ≥ ₹10 000  → flag as suspicious
 */
public class FraudDetector {

    private static final int    MAX_ORDERS_PER_MINUTE  = 3;
    private static final double HIGH_VALUE_THRESHOLD   = 10_000;

    private final Map<String, List<LocalDateTime>> orderTimes = new HashMap<>();
    private final Set<String>                      flagged    = new HashSet<>();

    /** @return true if the order is suspicious */
    public boolean check(String userId, double total) {
        LocalDateTime now    = LocalDateTime.now();
        LocalDateTime cutoff = now.minusMinutes(1);

        List<LocalDateTime> times = orderTimes.computeIfAbsent(userId, k -> new ArrayList<>());
        times.removeIf(t -> t.isBefore(cutoff));

        boolean suspicious = false;

        if (times.size() >= MAX_ORDERS_PER_MINUTE) {
            System.out.println("  🚨 FRAUD: User '" + userId + "' placed ≥"
                + MAX_ORDERS_PER_MINUTE + " orders in 1 minute!");
            flagged.add(userId);
            suspicious = true;
        }
        if (total >= HIGH_VALUE_THRESHOLD) {
            System.out.printf("  🚨 FRAUD: High-value order ₹%.2f flagged for '%s'!%n", total, userId);
            flagged.add(userId);
            suspicious = true;
        }

        times.add(now);
        return suspicious;
    }

    public boolean isFlagged(String userId) {
        return flagged.contains(userId);
    }
}
