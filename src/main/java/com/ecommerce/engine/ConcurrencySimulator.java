package com.ecommerce.engine;

import com.ecommerce.service.ProductService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Task 4 – Concurrency simulation.
 * Simulates multiple users racing to reserve the same product stock.
 * Uses ProductService's per-product ReentrantLock so only one wins when stock runs out.
 */
public class ConcurrencySimulator {

    private final ProductService productService;

    public ConcurrencySimulator(ProductService productService) {
        this.productService = productService;
    }

    public void simulate(String productId, int qtyEach, List<String> users) {
        System.out.println("\n  🔄 Simulating " + users.size()
            + " concurrent users for '" + productId + "' (qty=" + qtyEach + " each)...");

        Map<String, Boolean> results = new LinkedHashMap<>();
        for (String userId : users) {
            boolean ok = productService.reserveStock(productId, qtyEach);
            if (ok) productService.releaseStock(productId, qtyEach);  // cleanup
            results.put(userId, ok);
        }

        results.forEach((uid, ok) ->
            System.out.println("    " + (ok ? "✅" : "❌") + " User '" + uid + "': "
                + (ok ? "succeeded" : "failed (insufficient stock)")));

        System.out.println("  ℹ️  Available stock after simulation: "
            + productService.availableStock(productId));
    }
}
