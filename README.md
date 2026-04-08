# B2C2 Mock Crypto Exchange

A lightweight mock cryptocurrency exchange with REST and WebSocket APIs, paired with a comprehensive
Java integration test suite. Built as a practical demonstration of exchange testing methodology for the
Senior QA Engineer (Exchange & Funding) role at B2C2.

## Quick Start

### Prerequisites

- **Java 17+** (tested with OpenJDK 17)
- **Maven 3.8+**

### Build & Run Tests

```bash
# Build the project and run all integration tests
mvn clean verify

# Run only the tests (skip packaging)
mvn clean test

# Run a specific test class
mvn test -Dtest=OrderPlacementIntegrationTest

# Start the mock exchange standalone (for manual exploration)
mvn spring-boot:run
```

The mock exchange starts on `http://localhost:8080` when run standalone.
During tests, it runs on a random port with full state isolation.

---

## Architecture & Design Choices

### Mock Exchange

The exchange is a Spring Boot 3.2 application implementing two protocols:

| Protocol   | Endpoint                   | Purpose                                  |
|------------|----------------------------|------------------------------------------|
| **REST**   | `/api/v1/orders`           | Order placement, retrieval, cancellation |
| **REST**   | `/api/v1/balances`         | Balance queries and deposits             |
| **REST**   | `/api/v1/instruments`      | Available trading pair metadata          |
| **REST**   | `/api/v1/orderbook/{inst}` | Point-in-time order book snapshot        |
| **REST**   | `/api/v1/admin/reset`      | State reset for test isolation           |
| **WebSocket** | `/ws/market-data`       | Real-time order book streaming           |
| **WebSocket** | `/ws/order-updates`     | Real-time order lifecycle events         |

**Why REST + WebSocket?** Real-world crypto exchanges expose a REST API for synchronous operations
(place/cancel orders, query balances) and a WebSocket feed for asynchronous market data and execution
reports. This combination tests both request-response and event-driven integration patterns, which is
representative of the B2C2 trading stack.

### Core Components

- **Matching Engine** — Price-time priority matching against seeded order book liquidity. Supports
  limit and market orders with full and partial fills.
- **Order Book Service** — Maintains sorted bid/ask trees per instrument, seeded with realistic
  reference prices (BTC/USD ~65,000, ETH/USD ~3,200, ETH/BTC ~0.049).
- **Balance Service** — Tracks available and reserved balances per currency with proper reservation
  semantics (reserve on placement, settle on fill, release on cancellation).
- **WebSocket Handlers** — Market data handler supports instrument-level subscribe/unsubscribe;
  order-update handler broadcasts all order lifecycle events to connected clients.

### Trading Instruments

| Instrument | Base | Quote | Min Qty  | Max Qty |
|------------|------|-------|----------|---------|
| BTCUSD     | BTC  | USD   | 0.0001   | 100     |
| ETHUSD     | ETH  | USD   | 0.001    | 5000    |
| ETHBTC     | ETH  | BTC   | 0.001    | 5000    |

---

## Test Framework Structure

### Philosophy

Tests follow a **risk-based** approach prioritising scenarios with the highest financial impact:

1. **Balance integrity** — Ensures no double-spending or phantom credits
2. **Order lifecycle correctness** — NEW → FILLED / CANCELLED state machine
3. **Matching accuracy** — Correct price determination and fill quantities
4. **Concurrency safety** — Thread-safe under parallel order flow
5. **Input validation** — Boundary and malformed-input rejection

### Test Organisation

```
src/test/java/com/b2c2/exchange/
├── integration/
│   ├── BaseIntegrationTest.java                 # Common setup, helpers, state reset
│   ├── OrderPlacementIntegrationTest.java        # Limit/market order placement
│   ├── OrderCancellationIntegrationTest.java     # Cancellation + balance release
│   ├── OrderMatchingIntegrationTest.java         # Matching engine, trades, book updates
│   ├── BalanceManagementIntegrationTest.java     # Deposits, reservations, settlements
│   ├── MarketDataWebSocketIntegrationTest.java   # WS subscription, book streaming
│   ├── OrderUpdateWebSocketIntegrationTest.java  # WS order lifecycle events
│   ├── EdgeCaseIntegrationTest.java              # Validation, boundaries, error paths
│   └── ConcurrentOrderIntegrationTest.java       # Thread-safety, race conditions
└── support/
    ├── TestDataFactory.java                      # Centralised request payload builder
    └── WebSocketTestClient.java                  # Async WS client with blocking helpers
```

### Test Isolation

Every test resets the exchange state via `POST /api/v1/admin/reset` in `@BeforeEach`, guaranteeing:
- Clean order book with fresh seeded liquidity
- Reset balances to configured initial values
- Empty order and trade stores

### Key Libraries

| Library        | Version | Role                                         |
|----------------|---------|----------------------------------------------|
| Spring Boot    | 3.2.5   | Application framework, embedded server       |
| JUnit 5        | 5.10+   | Test lifecycle, nested classes, display names |
| REST Assured   | 5.4.0   | Fluent HTTP assertions for REST endpoints    |
| AssertJ        | 3.25+   | Rich assertions for WebSocket messages       |
| Awaitility     | 4.2.1   | Available for async polling (if needed)      |
| Spring WS Client | —     | WebSocket test client (via spring-websocket) |

---

## REST API Reference

### Place Order
```
POST /api/v1/orders
{
  "instrument": "BTCUSD",
  "side": "BUY",
  "type": "LIMIT",
  "quantity": 1.0,
  "price": 65000.00,
  "clientOrderId": "optional-client-id"
}
```

### Get Order
```
GET /api/v1/orders/{orderId}
```

### Cancel Order
```
DELETE /api/v1/orders/{orderId}
```

### Get Balances
```
GET /api/v1/balances
GET /api/v1/balances/{currency}
```

### Deposit
```
POST /api/v1/balances/deposit
{ "currency": "USD", "amount": 50000 }
```

### Order Book Snapshot
```
GET /api/v1/orderbook/BTCUSD
```

## WebSocket API Reference

### Market Data (`ws://host:port/ws/market-data`)

Subscribe:
```json
{ "action": "subscribe", "instruments": ["BTCUSD", "ETHUSD"] }
```

Receive:
```json
{ "type": "orderbook_update", "data": { "instrument": "BTCUSD", "bids": [...], "asks": [...] } }
```

### Order Updates (`ws://host:port/ws/order-updates`)

Connect and receive order lifecycle events automatically:
```json
{ "type": "order_update", "data": { "orderId": "...", "status": "FILLED", ... } }
```

---

## Design Trade-offs & Rationale

1. **In-memory state** — Chosen for speed and simplicity. A real exchange would use a persistent
   store, but for integration testing an in-memory model provides fast reset and deterministic
   behaviour.

2. **Pre-seeded order book** — Rather than requiring test setup to build both sides of the book,
   the mock seeds realistic liquidity on startup. This lets tests focus on *trading behaviour*
   rather than infrastructure setup.

3. **Synchronous matching** — The matching engine runs synchronously within the REST request to
   simplify assertions. A production system would likely use async event-driven matching, but
   synchronous execution makes test outcomes deterministic.

4. **Raw WebSocket over STOMP** — Crypto exchanges universally use raw WebSocket with JSON framing
   rather than STOMP/SockJS. This choice reflects real-world protocol expectations.

5. **Risk-based test prioritisation** — Tests are weighted towards financial correctness (balance
   integrity, no double-spending) and state machine validity over cosmetic concerns, reflecting
   the risk profile of a real exchange.
