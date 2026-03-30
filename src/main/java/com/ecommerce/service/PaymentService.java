package com.ecommerce.service;

import com.ecommerce.engine.FailureInjector;
import com.ecommerce.engine.FraudDetector;

import java.util.Random;
import java.util.function.Consumer;

/**
 * Task 20 – Payment Service (microservice boundary).
 * Isolated from OrderService so payment logic can evolve independently.
 *
 * Responsibilities:
 *   - Fraud screening (Task 17)
 *   - Failure injection (Task 18)
 *   - Random payment success / failure simulation (Task 6)
 *   - Callback to OrderService on result (success / fail)
 */
public class PaymentService {

    private final FraudDetector   fraudDetector;
    private final FailureInjector failureInjector;
    private final AuditLogger     audit;
    private final Random          rng = new Random();

    public PaymentService(FraudDetector fraudDetector,
                          FailureInjector failureInjector,
                          AuditLogger audit) {
        this.fraudDetector   = fraudDetector;
        this.failureInjector = failureInjector;
        this.audit           = audit;
    }

    /**
     * Attempt to process payment.
     *
     * @param orderId   order being paid
     * @param userId    user making the payment
     * @param amount    total amount to charge
     * @param onSuccess called when payment succeeds
     * @param onFailure called when payment fails (triggers rollback in OrderService)
     */
    public void process(String orderId, String userId, double amount,
                        Runnable onSuccess, Runnable onFailure) {

        // Task 17: fraud check (non-blocking – just flags)
        fraudDetector.check(userId, amount);

        // Task 18: injected failure
        if (failureInjector.shouldFail("payment", 0.50)) {
            audit.log("Payment INJECTED-FAIL: '" + orderId + "'");
            onFailure.run();
            return;
        }

        // Task 6: 30% random payment failure
        if (rng.nextDouble() < 0.30) {
            System.out.println("  ❌ Payment FAILED for order '" + orderId + "'.");
            audit.log("Payment FAILED: '" + orderId + "' amount=₹"
                + String.format("%.2f", amount));
            onFailure.run();
            return;
        }

        // Success path
        audit.log("Payment SUCCESS: '" + orderId + "' amount=₹"
            + String.format("%.2f", amount));
        System.out.printf("  ✅ Payment SUCCESS! Order '%s' — ₹%.2f charged.%n",
            orderId, amount);
        onSuccess.run();
    }
}
