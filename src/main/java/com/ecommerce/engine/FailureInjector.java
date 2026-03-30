package com.ecommerce.engine;

import java.util.Random;

/**
 * Task 18 – Failure Injection System.
 * When enabled, randomly fails payment / inventory-update / order-creation.
 */
public class FailureInjector {

    private boolean enabled = false;
    private final Random rng = new Random();

    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isEnabled()              { return enabled; }

    /**
     * @param component human-readable name (e.g. "payment")
     * @param rate      probability of failure when mode is ON (0.0 – 1.0)
     * @return true if the component should fail
     */
    public boolean shouldFail(String component, double rate) {
        if (!enabled) return false;
        if (rng.nextDouble() < rate) {
            System.out.println("  💥 SIMULATED FAILURE in " + component + "!");
            return true;
        }
        return false;
    }
}
