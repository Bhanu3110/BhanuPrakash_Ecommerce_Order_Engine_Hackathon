package com.ecommerce.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Task 9 – Discount & Coupon Engine.
 *
 * Rules:
 *   • subtotal > ₹1000  → 10% off
 *   • any product qty > 3 → extra 5% off
 *   • SAVE10  coupon → 10% off
 *   • FLAT200 coupon → ₹200 flat off
 */
public class DiscountEngine {

    private static final Map<String, double[]> COUPONS = Map.of(
        "SAVE10",  new double[]{1, 10},   // type=1 (percent), value=10
        "FLAT200", new double[]{2, 200}   // type=2 (flat),    value=200
    );

    public record DiscountResult(double finalTotal, double totalDiscount, List<String> reasons) {}

    public DiscountResult apply(double subtotal, Map<String, Integer> cart, String coupon) {
        double discount = 0;
        List<String> reasons = new ArrayList<>();

        // Rule 1
        if (subtotal > 1000) {
            double d = subtotal * 0.10;
            discount += d;
            reasons.add(String.format("10%% off (total > ₹1000): -₹%.2f", d));
        }

        // Rule 2 – bulk
        for (Map.Entry<String, Integer> e : cart.entrySet()) {
            if (e.getValue() > 3) {
                double d = subtotal * 0.05;
                discount += d;
                reasons.add(String.format("5%% bulk discount ('%s' qty=%d): -₹%.2f",
                    e.getKey(), e.getValue(), d));
                break;
            }
        }

        // Rule 3 – coupon
        if (coupon != null && !coupon.isBlank()) {
            double[] spec = COUPONS.get(coupon.toUpperCase());
            if (spec != null) {
                if (spec[0] == 1) {                         // percent
                    double d = subtotal * spec[1] / 100;
                    discount += d;
                    reasons.add(String.format("Coupon %s (%.0f%% off): -₹%.2f", coupon, spec[1], d));
                } else {                                    // flat
                    discount += spec[1];
                    reasons.add(String.format("Coupon %s (flat ₹%.0f off): -₹%.2f",
                        coupon, spec[1], spec[1]));
                }
            } else {
                System.out.println("  ⚠️  Invalid coupon '" + coupon + "' – ignored.");
            }
        }

        double finalTotal = Math.max(0, subtotal - discount);
        return new DiscountResult(finalTotal, discount, reasons);
    }

    public static boolean isValidCoupon(String code) {
        return COUPONS.containsKey(code.toUpperCase());
    }
}
