package com.ecommerce.cli;

import com.ecommerce.engine.*;
import com.ecommerce.model.Order;
import com.ecommerce.model.OrderState;
import com.ecommerce.model.Product;
import com.ecommerce.service.*;

import java.util.*;

/**
 * Menu-driven CLI entry point – all 20 tasks wired together.
 * Task 20: each service = its own class (microservice simulation).
 */
public class Main {

    // ── Microservice wiring (Task 20) ────────────────────────────────────────
    private static final AuditLogger     audit           = new AuditLogger();
    private static final EventBus        eventBus        = new EventBus(audit);
    private static final FraudDetector   fraudDetector   = new FraudDetector();
    private static final FailureInjector failureInjector = new FailureInjector();
    private static final ProductService  productService  = new ProductService(audit, eventBus);
    private static final CartService     cartService     = new CartService(productService, audit);
    private static final PaymentService  paymentService  = new PaymentService(fraudDetector, failureInjector, audit);
    private static final DiscountEngine  discountEngine  = new DiscountEngine();
    private static final OrderService    orderService    = new OrderService(
        productService, cartService, paymentService,
        discountEngine, failureInjector, audit, eventBus);
    private static final ConcurrencySimulator concurrencySim = new ConcurrencySimulator(productService);

    private static final Scanner sc = new Scanner(System.in);

    public static void main(String[] args) {
        System.out.println("\n  Welcome to the E-Commerce Order Engine (Java)!");
        System.out.println("  All 20 tasks implemented as a menu-driven CLI.\n");
        loadSampleData();

        // Register event listeners
        eventBus.subscribe("ORDER_CREATED",   d -> System.out.println("  📦 Event: Order created – " + d.get("orderId")));
        eventBus.subscribe("PAYMENT_SUCCESS", d -> System.out.println("  💳 Event: Payment success – " + d.get("orderId")));
        eventBus.subscribe("INVENTORY_UPDATED", d -> {});

        while (true) {
            printMenu();
            String choice = sc.nextLine().trim();
            System.out.println();
            switch (choice) {
                case "1"  -> addProduct();
                case "2"  -> viewProducts();
                case "3"  -> addToCart();
                case "4"  -> removeFromCart();
                case "5"  -> viewCart();
                case "6"  -> applyCoupon();
                case "7"  -> placeOrder();
                case "8"  -> cancelOrder();
                case "9"  -> viewOrders();
                case "10" -> lowStockAlert();
                case "11" -> returnProduct();
                case "12" -> simulateConcurrent();
                case "13" -> viewLogs();
                case "14" -> toggleFailureMode();
                case "15" -> advanceState();
                case "16" -> expireReservations();
                case "17" -> updateStock();
                case "0"  -> { System.out.println("\n  👋 Goodbye!\n"); return; }
                default   -> System.out.println("  ⚠️  Invalid choice.");
            }
        }
    }

    // ── Handlers ─────────────────────────────────────────────────────────────

    private static void addProduct() {
        String pid   = prompt("Product ID");
        String name  = prompt("Name");
        double price = promptDouble("Price (₹)");
        int    stock = promptInt("Stock");
        if (productService.addProduct(pid, name, price, stock))
            System.out.println("  ✅ Product '" + pid + "' added.");
    }

    private static void viewProducts() {
        Collection<Product> products = productService.listProducts();
        if (products.isEmpty()) { System.out.println("  (no products)"); return; }
        System.out.printf("%n  %-12s %-20s %10s %8s %10s %10s%n",
            "ID", "Name", "Price", "Stock", "Reserved", "Available");
        System.out.println("  " + "─".repeat(74));
        for (Product p : products) {
            int avail = productService.availableStock(p.getId());
            int rsv   = p.getStock() - avail;
            System.out.printf("  %-12s %-20s ₹%9.2f %8d %10d %10d%n",
                p.getId(), p.getName(), p.getPrice(), p.getStock(), rsv, avail);
        }
    }

    private static void addToCart() {
        String uid = prompt("User ID");
        String pid = prompt("Product ID");
        int    qty = promptInt("Quantity");
        if (cartService.addItem(uid, pid, qty))
            System.out.println("  ✅ Added " + qty + "x '" + pid + "' to " + uid + "'s cart.");
    }

    private static void removeFromCart() {
        String uid = prompt("User ID");
        String pid = prompt("Product ID");
        int    qty = promptInt("Quantity (0 = remove all)");
        if (cartService.removeItem(uid, pid, qty))
            System.out.println("  ✅ Removed from " + uid + "'s cart.");
    }

    private static void viewCart() {
        String uid = prompt("User ID");
        Map<String, Integer> cart = cartService.viewCart(uid);
        if (cart.isEmpty()) { System.out.println("  Cart for '" + uid + "' is empty."); return; }
        System.out.println("\n  Cart for user '" + uid + "':");
        System.out.printf("  %-15s %5s %12s %12s%n", "Product", "Qty", "Unit Price", "Line Total");
        System.out.println("  " + "─".repeat(48));
        double subtotal = 0;
        for (Map.Entry<String, Integer> e : cart.entrySet()) {
            double line = productService.getProduct(e.getKey())
                .map(p -> p.getPrice() * e.getValue()).orElse(0.0);
            subtotal += line;
            double unit = productService.getProduct(e.getKey()).map(Product::getPrice).orElse(0.0);
            System.out.printf("  %-15s %5d ₹%10.2f ₹%10.2f%n", e.getKey(), e.getValue(), unit, line);
        }
        System.out.println("  " + "─".repeat(48));
        String coupon = cartService.getCoupon(uid).orElse(null);
        DiscountEngine.DiscountResult dr = discountEngine.apply(subtotal, cart, coupon);
        System.out.printf("  Subtotal : ₹%.2f%n", subtotal);
        dr.reasons().forEach(r -> System.out.println("    - " + r));
        System.out.printf("  Total    : ₹%.2f%n", dr.finalTotal());
        if (coupon != null) System.out.println("  Coupon   : " + coupon);
    }

    private static void applyCoupon() {
        String uid    = prompt("User ID");
        String coupon = prompt("Coupon code (SAVE10 / FLAT200)");
        if (DiscountEngine.isValidCoupon(coupon)) {
            cartService.applyCoupon(uid, coupon.toUpperCase());
            System.out.println("  ✅ Coupon '" + coupon.toUpperCase() + "' applied for " + uid + ".");
        } else {
            System.out.println("  ❌ Invalid coupon '" + coupon + "'.");
        }
    }

    private static void placeOrder() {
        String uid = prompt("User ID");
        orderService.placeOrder(uid)
            .flatMap(orderService::getOrder)
            .ifPresent(Order::print);
    }

    private static void cancelOrder() {
        orderService.cancelOrder(prompt("Order ID"));
    }

    private static void viewOrders() {
        System.out.println("  States: ALL / CREATED / PENDING_PAYMENT / PAID / SHIPPED / DELIVERED / FAILED / CANCELLED");
        String flt   = prompt("Filter (blank = ALL)");
        OrderState state = null;
        if (!flt.isBlank()) {
            try { state = OrderState.valueOf(flt.toUpperCase()); }
            catch (IllegalArgumentException e) { System.out.println("  ⚠️  Unknown state – showing ALL."); }
        }
        List<Order> list = orderService.listOrders(state);
        if (list.isEmpty()) { System.out.println("  (no orders found)"); return; }
        list.forEach(o -> { o.print(); System.out.println(); });
    }

    private static void lowStockAlert() {
        List<Product> alerts = productService.lowStockProducts();
        if (alerts.isEmpty())
            System.out.println("  ✅ All products above threshold (" + ProductService.LOW_STOCK_THRESHOLD + ").");
        else {
            System.out.println("  ⚠️  LOW STOCK (≤ " + ProductService.LOW_STOCK_THRESHOLD + " units):");
            alerts.forEach(p -> System.out.printf("    - %s (%s): %d units%n",
                p.getId(), p.getName(), p.getStock()));
        }
    }

    private static void returnProduct() {
        String oid = prompt("Order ID");
        String pid = prompt("Product ID to return");
        int    qty = promptInt("Quantity");
        orderService.returnItems(oid, Map.of(pid, qty));
    }

    private static void simulateConcurrent() {
        String pid    = prompt("Product ID");
        int    qty    = promptInt("Qty each user wants");
        int    nUsers = promptInt("Number of concurrent users");
        List<String> users = new ArrayList<>();
        for (int i = 1; i <= nUsers; i++) users.add("USER_" + i);
        concurrencySim.simulate(pid, qty, users);
    }

    private static void viewLogs() {
        List<String> logs = audit.getLogs();
        if (logs.isEmpty()) { System.out.println("  (no logs yet)"); return; }
        System.out.println("\n  " + "─".repeat(60));
        int from = Math.max(0, logs.size() - 50);
        for (int i = from; i < logs.size(); i++)
            System.out.println("  " + logs.get(i));
    }

    private static void toggleFailureMode() {
        failureInjector.setEnabled(!failureInjector.isEnabled());
        String s = failureInjector.isEnabled() ? "ON  🔴  (payment/inventory may randomly fail)" : "OFF 🟢";
        System.out.println("  Failure Injection Mode: " + s);
        audit.log("Failure mode: " + (failureInjector.isEnabled() ? "ON" : "OFF"));
    }

    private static void advanceState() {
        String oid = prompt("Order ID");
        if (orderService.advanceOrder(oid))
            orderService.getOrder(oid).ifPresent(o ->
                System.out.println("  ✅ Order '" + oid + "' advanced to: " + o.getState()));
    }

    private static void expireReservations() {
        productService.expireReservations();
        System.out.println("  ✅ Reservation expiry check complete.");
    }

    private static void updateStock() {
        String pid   = prompt("Product ID");
        int    delta = promptInt("Delta (+add / -remove)");
        if (productService.updateStock(pid, delta))
            System.out.println("  ✅ Stock updated.");
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private static void printMenu() {
        System.out.println("\n" + "─".repeat(55));
        System.out.println("  🛒  E-COMMERCE ORDER ENGINE  ");
        System.out.println("─".repeat(55));
        String[][] rows = {
            {"1.  Add Product",         "2.  View Products"},
            {"3.  Add to Cart",         "4.  Remove from Cart"},
            {"5.  View Cart",           "6.  Apply Coupon"},
            {"7.  Place Order",         "8.  Cancel Order"},
            {"9.  View Orders",         "10. Low Stock Alert"},
            {"11. Return Product",      "12. Simulate Concurrent Users"},
            {"13. View Logs",           "14. Trigger Failure Mode"},
            {"15. Advance Order State", "16. Expire Reservations"},
            {"17. Update Stock",        "0.  Exit"},
        };
        for (String[] row : rows)
            System.out.printf("  %-30s %s%n", row[0], row[1]);
        System.out.println("─".repeat(55));
        System.out.print("  Enter choice: ");
    }

    private static String prompt(String label) {
        System.out.print("  " + label + ": ");
        return sc.nextLine().trim();
    }

    private static int promptInt(String label) {
        while (true) {
            try { return Integer.parseInt(prompt(label)); }
            catch (NumberFormatException e) { System.out.println("  ⚠️  Enter a whole number."); }
        }
    }

    private static double promptDouble(String label) {
        while (true) {
            try { return Double.parseDouble(prompt(label)); }
            catch (NumberFormatException e) { System.out.println("  ⚠️  Enter a number."); }
        }
    }

    private static void loadSampleData() {
        productService.addProduct("P001", "Laptop",      45000, 10);
        productService.addProduct("P002", "Phone",       15000,  5);
        productService.addProduct("P003", "Headphones",   2500,  3);
        productService.addProduct("P004", "Mouse",          800, 20);
        System.out.println("  ✅ Sample products loaded (P001–P004).\n");
    }
}
