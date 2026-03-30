package com.ecommerce.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

public class Order {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final String id;
    private final String userId;
    private final Map<String, Integer> items;       // productId -> qty
    private final Map<String, Integer> returnedItems = new HashMap<>();
    private final double subtotal;
    private double discount;
    private double total;
    private final String coupon;
    private OrderState state;
    private final LocalDateTime createdAt;

    public Order(String id, String userId, Map<String, Integer> items,
                 double subtotal, double discount, double total, String coupon) {
        this.id        = id;
        this.userId    = userId;
        this.items     = new HashMap<>(items);
        this.subtotal  = subtotal;
        this.discount  = discount;
        this.total     = total;
        this.coupon    = coupon;
        this.state     = OrderState.CREATED;
        this.createdAt = LocalDateTime.now();
    }

    public String    getId()            { return id; }
    public String    getUserId()        { return userId; }
    public Map<String, Integer> getItems()         { return items; }
    public Map<String, Integer> getReturnedItems() { return returnedItems; }
    public double    getSubtotal()      { return subtotal; }
    public double    getDiscount()      { return discount; }
    public double    getTotal()         { return total; }
    public String    getCoupon()        { return coupon; }
    public OrderState getState()        { return state; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setState(OrderState state) { this.state = state; }
    public void setTotal(double total)     { this.total = total; }
    public void setDiscount(double d)      { this.discount = d; }

    public void print() {
        System.out.println("\n  Order ID  : " + id);
        System.out.println("  User      : " + userId);
        System.out.println("  State     : " + state);
        System.out.printf ("  Subtotal  : ₹%.2f%n", subtotal);
        System.out.printf ("  Discount  : ₹%.2f%n", discount);
        System.out.printf ("  Total     : ₹%.2f%n", total);
        if (coupon != null) System.out.println("  Coupon    : " + coupon);
        System.out.println("  Items     : " + items);
        if (!returnedItems.isEmpty())
            System.out.println("  Returned  : " + returnedItems);
        System.out.println("  Created   : " + createdAt.format(FMT));
    }
}
