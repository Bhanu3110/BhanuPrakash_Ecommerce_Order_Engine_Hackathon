package com.ecommerce.service;

import com.ecommerce.engine.DiscountEngine;
import com.ecommerce.engine.DiscountEngine.DiscountResult;
import com.ecommerce.engine.FailureInjector;
import com.ecommerce.model.Order;
import com.ecommerce.model.OrderState;
import com.ecommerce.model.Product;

import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * Tasks 5, 6, 7, 8, 11, 12, 13, 19
 */
public class OrderService {

    private final Map<String, Order>  orders          = new LinkedHashMap<>();
    private final Map<String, String> idempotencyKeys = new HashMap<>();
    private final ReentrantLock       placeLock       = new ReentrantLock();

    private final ProductService  productService;
    private final CartService     cartService;
    private final PaymentService  paymentService;
    private final DiscountEngine  discountEngine;
    private final FailureInjector failureInjector;
    private final AuditLogger     audit;
    private final EventBus        eventBus;

    public OrderService(ProductService productService, CartService cartService,
                        PaymentService paymentService, DiscountEngine discountEngine,
                        FailureInjector failureInjector,
                        AuditLogger audit, EventBus eventBus) {
        this.productService  = productService;
        this.cartService     = cartService;
        this.paymentService  = paymentService;
        this.discountEngine  = discountEngine;
        this.failureInjector = failureInjector;
        this.audit           = audit;
        this.eventBus        = eventBus;
    }

    public Optional<String> placeOrder(String userId) {
        placeLock.lock();
        try {
            Map<String, Integer> cart = new HashMap<>(cartService.viewCart(userId));
            if (cart.isEmpty()) { System.out.println("  ❌ Cart is empty."); return Optional.empty(); }

            String cartHash = cartHash(userId, cart);
            if (idempotencyKeys.containsKey(cartHash)) {
                String eid = idempotencyKeys.get(cartHash);
                System.out.println("  ⚠️  Duplicate order detected. Returning existing: " + eid);
                return Optional.of(eid);
            }

            for (String pid : cart.keySet())
                if (productService.getProduct(pid).isEmpty()) {
                    System.out.println("  ❌ Product '" + pid + "' no longer exists."); return Optional.empty();
                }

            double subtotal = cart.entrySet().stream()
                .mapToDouble(e -> productService.getProduct(e.getKey())
                    .map(p -> p.getPrice() * e.getValue()).orElse(0.0)).sum();
            String coupon = cartService.getCoupon(userId).orElse(null);
            DiscountResult dr = discountEngine.apply(subtotal, cart, coupon);
            dr.reasons().forEach(r -> System.out.println("    💰 " + r));

            if (failureInjector.shouldFail("inventory_update", 0.40)) {
                System.out.println("  ❌ Order aborted due to inventory failure."); return Optional.empty();
            }

            cart.forEach((pid, qty) -> productService.commitStock(pid, qty));

            String orderId = "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            Order order = new Order(orderId, userId, cart,
                subtotal, dr.totalDiscount(), dr.finalTotal(), coupon);
            orders.put(orderId, order);
            idempotencyKeys.put(cartHash, orderId);

            cartService.clearCartNoRelease(userId);
            cartService.removeCoupon(userId);

            audit.log("ORDER '" + orderId + "' CREATED for '" + userId
                + "' total=₹" + String.format("%.2f", dr.finalTotal()));
            eventBus.publish("ORDER_CREATED", Map.of("orderId", orderId, "userId", userId));
            transition(orderId, OrderState.PENDING_PAYMENT);

            paymentService.process(orderId, userId, dr.finalTotal(),
                () -> onPaymentSuccess(orderId, dr.finalTotal()),
                () -> rollback(orderId));

            return Optional.of(orderId);
        } finally {
            placeLock.unlock();
        }
    }

    private void rollback(String orderId) {
        Order order = orders.get(orderId);
        if (order == null) return;
        order.getItems().forEach((pid, qty) -> productService.updateStock(pid, qty));
        transition(orderId, OrderState.FAILED);
        audit.log("ORDER '" + orderId + "' ROLLED BACK – stock restored");
        System.out.println("  🔄 Order '" + orderId + "' rolled back. Stock restored.");
    }

    private void onPaymentSuccess(String orderId, double total) {
        transition(orderId, OrderState.PAID);
        eventBus.publish("PAYMENT_SUCCESS", Map.of("orderId", orderId, "total", total));
    }

    private boolean transition(String orderId, OrderState next) {
        Order order = orders.get(orderId);
        if (order == null) return false;
        OrderState cur = order.getState();
        if (!cur.canTransitionTo(next)) { System.out.println("  ❌ Invalid transition: " + cur + " → " + next); return false; }
        order.setState(next);
        audit.log("ORDER '" + orderId + "' state: " + cur + " → " + next);
        return true;
    }

    public boolean advanceOrder(String orderId) {
        Order order = orders.get(orderId);
        if (order == null) { System.out.println("  ❌ Order '" + orderId + "' not found."); return false; }
        OrderState next = order.getState().nextForward();
        if (next == null) { System.out.println("  ℹ️  Order is already in a final state: " + order.getState()); return false; }
        return transition(orderId, next);
    }

    public List<Order> listOrders(OrderState filter) {
        return orders.values().stream()
            .filter(o -> filter == null || o.getState() == filter)
            .collect(Collectors.toList());
    }

    public Optional<Order> getOrder(String orderId) {
        return Optional.ofNullable(orders.get(orderId));
    }

    public boolean cancelOrder(String orderId) {
        Order order = orders.get(orderId);
        if (order == null) { System.out.println("  ❌ Order '" + orderId + "' not found."); return false; }
        if (order.getState().isTerminal()) { System.out.println("  ❌ Cannot cancel order in state '" + order.getState() + "'."); return false; }
        if (!transition(orderId, OrderState.CANCELLED)) return false;
        order.getItems().forEach((pid, qty) -> productService.updateStock(pid, qty));
        audit.log("ORDER '" + orderId + "' CANCELLED – stock restored");
        System.out.println("  ✅ Order '" + orderId + "' cancelled and stock restored.");
        return true;
    }

    public boolean returnItems(String orderId, Map<String, Integer> returnCart) {
        Order order = orders.get(orderId);
        if (order == null) { System.out.println("  ❌ Order '" + orderId + "' not found."); return false; }
        EnumSet<OrderState> eligible = EnumSet.of(OrderState.DELIVERED, OrderState.PAID, OrderState.SHIPPED);
        if (!eligible.contains(order.getState())) { System.out.println("  ❌ Cannot return order in state '" + order.getState() + "'."); return false; }

        double refund = 0.0;
        for (Map.Entry<String, Integer> e : returnCart.entrySet()) {
            String pid = e.getKey(); int qty = e.getValue();
            int ordered  = order.getItems().getOrDefault(pid, 0);
            int returned = order.getReturnedItems().getOrDefault(pid, 0);
            int maxReturn = ordered - returned;
            if (qty > maxReturn) { System.out.printf("  ❌ Cannot return %d of '%s' (max: %d).%n", qty, pid, maxReturn); return false; }
            Optional<Product> prod = productService.getProduct(pid);
            refund += prod.map(p -> p.getPrice() * qty).orElse(0.0);
            order.getReturnedItems().merge(pid, qty, Integer::sum);
            productService.updateStock(pid, qty);
        }

        order.setTotal(Math.max(0.0, order.getTotal() - refund));
        audit.log("RETURN for '" + orderId + "' refund=₹" + String.format("%.2f", refund));
        System.out.printf("  ✅ Return accepted. Refund: ₹%.2f. Stock updated.%n", refund);
        return true;
    }

    private String cartHash(String userId, Map<String, Integer> cart) {
        return userId + ":" + new TreeMap<>(cart);
    }
}
