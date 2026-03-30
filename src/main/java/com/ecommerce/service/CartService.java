package com.ecommerce.service;

import com.ecommerce.model.Product;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Tasks 2, 3 – Per-user carts synced with inventory reservations.
 */
public class CartService {

    private final Map<String, Map<String, Integer>> carts   = new HashMap<>();
    private final Map<String, String>               coupons = new HashMap<>();

    private final ProductService productService;
    private final AuditLogger    audit;

    public CartService(ProductService productService, AuditLogger audit) {
        this.productService = productService;
        this.audit          = audit;
    }

    public boolean addItem(String userId, String productId, int qty) {
        Optional<Product> opt = productService.getProduct(productId);
        if (opt.isEmpty()) {
            System.out.println("  ❌ Product '" + productId + "' not found.");
            return false;
        }
        if (!productService.reserveStock(productId, qty)) {
            System.out.println("  ❌ Insufficient stock. Available: "
                + productService.availableStock(productId));
            return false;
        }
        carts.computeIfAbsent(userId, k -> new HashMap<>())
             .merge(productId, qty, Integer::sum);
        audit.log("USER '" + userId + "' added '" + productId + "' qty=" + qty + " to cart");
        return true;
    }

    public boolean removeItem(String userId, String productId, int qty) {
        Map<String, Integer> cart = carts.getOrDefault(userId, Map.of());
        if (!cart.containsKey(productId)) {
            System.out.println("  ❌ '" + productId + "' not in cart.");
            return false;
        }
        int actual = Math.min(qty <= 0 ? cart.get(productId) : qty, cart.get(productId));
        productService.releaseStock(productId, actual);
        int remaining = cart.get(productId) - actual;
        if (remaining <= 0) cart.remove(productId);
        else                cart.put(productId, remaining);
        audit.log("USER '" + userId + "' removed '" + productId + "' qty=" + actual);
        return true;
    }

    public Map<String, Integer> viewCart(String userId) {
        return Collections.unmodifiableMap(carts.getOrDefault(userId, Map.of()));
    }

    /** Clears cart WITHOUT releasing reservations (call after order commits stock). */
    public void clearCartNoRelease(String userId) {
        carts.put(userId, new HashMap<>());
    }

    /** Clears cart AND releases reservations (abort path). */
    public void clearCart(String userId) {
        Map<String, Integer> cart = carts.getOrDefault(userId, Map.of());
        cart.forEach((pid, q) -> productService.releaseStock(pid, q));
        carts.put(userId, new HashMap<>());
    }

    public void applyCoupon(String userId, String coupon) {
        coupons.put(userId, coupon);
        audit.log("USER '" + userId + "' applied coupon '" + coupon + "'");
    }

    public Optional<String> getCoupon(String userId) {
        return Optional.ofNullable(coupons.get(userId));
    }

    public void removeCoupon(String userId) {
        coupons.remove(userId);
    }
}
