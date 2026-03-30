package com.ecommerce.service;

import com.ecommerce.model.Product;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * Tasks 1, 3, 4, 10, 15 – Product inventory with per-product locking
 * and stock reservation to prevent overselling.
 */
public class ProductService {

    public static final int LOW_STOCK_THRESHOLD = 5;

    private final Map<String, Product>       products  = new ConcurrentHashMap<>();
    private final Map<String, ReentrantLock> locks     = new ConcurrentHashMap<>();
    private final Map<String, Integer>       reserved  = new ConcurrentHashMap<>();

    private final AuditLogger audit;
    private final EventBus    eventBus;

    public ProductService(AuditLogger audit, EventBus eventBus) {
        this.audit    = audit;
        this.eventBus = eventBus;
    }

    // ── Task 1 ──────────────────────────────────────────────────────────────

    public boolean addProduct(String id, String name, double price, int stock) {
        if (products.containsKey(id)) {
            System.out.println("  ❌ Product ID '" + id + "' already exists.");
            return false;
        }
        if (stock < 0) {
            System.out.println("  ❌ Stock cannot be negative.");
            return false;
        }
        products.put(id, new Product(id, name, price, stock));
        locks.put(id, new ReentrantLock());
        reserved.put(id, 0);
        audit.log("Product '" + id + "' (" + name + ") added. stock=" + stock + " price=₹" + price);
        eventBus.publish("INVENTORY_UPDATED", Map.of("productId", id, "stock", stock));
        return true;
    }

    public boolean updateStock(String id, int delta) {
        Product p = products.get(id);
        if (p == null) { System.out.println("  ❌ Product '" + id + "' not found."); return false; }
        int newStock = p.getStock() + delta;
        if (newStock < 0) { System.out.println("  ❌ Stock cannot go negative."); return false; }
        p.setStock(newStock);
        audit.log("Stock updated: '" + id + "' delta=" + delta + " newStock=" + newStock);
        eventBus.publish("INVENTORY_UPDATED", Map.of("productId", id, "stock", newStock));
        return true;
    }

    public Optional<Product> getProduct(String id) {
        return Optional.ofNullable(products.get(id));
    }

    public Collection<Product> listProducts() {
        return Collections.unmodifiableCollection(products.values());
    }

    // ── Task 3: Reserve / Release / Commit ──────────────────────────────────

    public int availableStock(String id) {
        Product p = products.get(id);
        if (p == null) return 0;
        return p.getStock() - reserved.getOrDefault(id, 0);
    }

    /** Task 4: uses per-product lock to prevent concurrent overselling. */
    public boolean reserveStock(String id, int qty) {
        ReentrantLock lock = locks.get(id);
        if (lock == null) return false;
        lock.lock();
        try {
            if (availableStock(id) < qty) return false;
            reserved.merge(id, qty, Integer::sum);
            audit.log("Stock RESERVED: '" + id + "' qty=" + qty);
            return true;
        } finally {
            lock.unlock();
        }
    }

    public void releaseStock(String id, int qty) {
        reserved.merge(id, -qty, (a, b) -> Math.max(0, a + b));
        audit.log("Stock RELEASED: '" + id + "' qty=" + qty);
    }

    /** Deduct from actual stock and clear reservation atomically. */
    public void commitStock(String id, int qty) {
        ReentrantLock lock = locks.getOrDefault(id, new ReentrantLock());
        lock.lock();
        try {
            Product p = products.get(id);
            if (p != null) p.setStock(Math.max(0, p.getStock() - qty));
            releaseStock(id, qty);
        } finally {
            lock.unlock();
        }
    }

    // ── Task 10: Low-stock alert ─────────────────────────────────────────────

    public List<Product> lowStockProducts() {
        return products.values().stream()
            .filter(p -> p.getStock() <= LOW_STOCK_THRESHOLD)
            .collect(Collectors.toList());
    }

    // ── Task 15: Expire all reservations ────────────────────────────────────

    public void expireReservations() {
        reserved.forEach((id, qty) -> {
            if (qty > 0) {
                System.out.println("  ⏰ Reservation expired for '" + id + "', releasing " + qty + " units.");
                audit.log("Reservation EXPIRED: '" + id + "' qty=" + qty);
                reserved.put(id, 0);
            }
        });
    }
}
