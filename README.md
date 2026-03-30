# E-Commerce Order Engine — Java Implementation

A menu-driven CLI application simulating a real-world e-commerce backend engine.
All **20 tasks** are implemented in clean, modular Java 17+.

---

## How to Run

### Option A — Plain javac (no build tool)
```bash
# From project root
mkdir -p out
find src -name "*.java" > sources.txt
javac --release 17 -d out @sources.txt
java -cp out com.ecommerce.cli.Main
```

### Option B — Build script (Linux / macOS)
```bash
chmod +x build.sh
./build.sh
java -jar ecommerce-engine.jar
```

### Option C — Maven
```bash
mvn package
java -jar target/ecommerce-engine.jar
```

**Requires Java 17+**
- Ubuntu/Debian: `sudo apt install openjdk-21-jdk`
- macOS: `brew install openjdk@21`
- Windows: https://adoptium.net

---

## Project Structure

```
src/main/java/com/ecommerce/
├── model/
│   ├── Product.java           Product data class
│   ├── Order.java             Order data + printer
│   └── OrderState.java        State machine enum (Task 8)
├── service/
│   ├── AuditLogger.java       Immutable audit log (Task 16)
│   ├── EventBus.java          Synchronous event queue (Task 14)
│   ├── ProductService.java    Inventory + per-product locking (Tasks 1, 3, 4, 10, 15)
│   ├── CartService.java       Per-user carts with reservations (Tasks 2, 3)
│   ├── PaymentService.java    Isolated payment processing (Task 6)
│   └── OrderService.java      Full order lifecycle (Tasks 5, 7, 8, 11, 12, 13, 19)
├── engine/
│   ├── DiscountEngine.java    Discount + coupon rules (Task 9)
│   ├── FraudDetector.java     Rate + high-value flagging (Task 17)
│   ├── FailureInjector.java   Random failure injection (Task 18)
│   └── ConcurrencySimulator.java  Lock-based race simulation (Task 4)
└── cli/
    └── Main.java              Menu CLI, wires all services (Task 20)
```

---

## Tasks Implemented

| # | Task | Key Design |
|---|------|-----------|
| 1 | Product Management | `ConcurrentHashMap`, unique ID check, negative stock guard |
| 2 | Multi-User Cart | Per-user `HashMap<userId, Map<productId, qty>>` |
| 3 | Real-Time Stock Reservation | `reserve` / `release` / `commit` — prevents overselling |
| 4 | Concurrency Simulation | Per-product `ReentrantLock` — only one thread wins |
| 5 | Order Placement Engine | Atomic 5-step flow inside a `ReentrantLock` |
| 6 | Payment Simulation | `PaymentService` — 30% random failure + injected failure |
| 7 | Transaction Rollback | `rollback()` restores stock + transitions order to FAILED |
| 8 | Order State Machine | Enum with `canTransitionTo()` / `nextForward()` |
| 9 | Discount & Coupon Engine | `DiscountEngine.apply()` returns `DiscountResult` record |
| 10 | Inventory Alert System | `lowStockProducts()` threshold filter; stock=0 blocks cart |
| 11 | Order Management | `listOrders(filter)`, `getOrder(id)` |
| 12 | Order Cancellation | Blocks terminal states; restores stock |
| 13 | Return & Refund | Partial returns tracked per item; refund deducted from total |
| 14 | Event-Driven System | `EventBus` with `subscribe` / `publish`; ORDER_CREATED, PAYMENT_SUCCESS, INVENTORY_UPDATED |
| 15 | Reservation Expiry | `expireReservations()` — releases all pending reservations |
| 16 | Audit Logging | `AuditLogger` — append-only, returns `unmodifiableList` copy |
| 17 | Fraud Detection | `FraudDetector` — ≥3 orders/min or ≥₹10,000 flags user |
| 18 | Failure Injection | `FailureInjector.shouldFail(component, rate)` |
| 19 | Idempotency Handling | Cart hash key → `idempotencyKeys` map prevents duplicate orders |
| 20 | Microservice Simulation | 9 separate classes, each owning its domain, wired in `Main` |

---

## Quick Demo

```
2              → View pre-loaded products (P001 Laptop, P002 Phone, P003 Headphones, P004 Mouse)
3 → U1 P002 2  → Add 2x Phone to U1's cart   (reserves 2 units)
6 → U1 SAVE10  → Apply 10% coupon
5 → U1         → View cart with discount preview
7 → U1         → Place order → payment simulation runs
9              → View all orders
15 → <oid>     → Advance order: PAID → SHIPPED
15 → <oid>     → Advance order: SHIPPED → DELIVERED
11 → <oid> P002 1  → Return 1 Phone; stock restored, refund applied
12 → P003 3 4  → 4 users race for 3 units of Headphones (only 1 wins)
14             → Toggle failure injection ON
7 → U2         → Place order with failures active
13             → View full audit log
```

---

## Assumptions

- Currency: Indian Rupees (₹)
- Payment failure rate: 30% random; +40-50% when failure mode is ON
- Low-stock threshold: ≤ 5 units
- Fraud thresholds: ≥ 3 orders/min or total ≥ ₹10,000
- Reservation expiry is manually triggered (no background timer thread)
- "Concurrent simulation" uses sequential locking (demonstrates the lock mechanism without requiring actual threads)
