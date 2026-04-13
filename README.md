# B2C2 Mock Crypto Exchange

A lightweight mock cryptocurrency exchange with REST and WebSocket APIs, and a suite of 71 Java-based automated integration tests.

## Prerequisites

- Java 17+
- Maven 3.8+

## Build & Run

```bash
# Build and run all integration tests
mvn clean verify

# Run tests only
mvn clean test

# Run a specific test class
mvn test -Dtest=OrderPlacementIntegrationTest

# Start the mock exchange standalone
mvn spring-boot:run
```

The standalone server starts on `http://localhost:8080`. Tests use a random port with full state isolation.

---

## Mock Exchange

### Protocols

| Protocol      | Endpoint                     | Purpose                                |
|---------------|------------------------------|----------------------------------------|
| REST          | `POST /api/v1/orders`        | Place order                            |
| REST          | `GET /api/v1/orders/{id}`    | Get order by ID                        |
| REST          | `GET /api/v1/orders`         | List orders (optional `?instrument=`)  |
| REST          | `DELETE /api/v1/orders/{id}` | Cancel order                           |
| REST          | `GET /api/v1/orders/{id}/trades` | Trades for an order                |
| REST          | `GET /api/v1/balances`       | All balances                           |
| REST          | `POST /api/v1/balances/deposit` | Deposit funds                       |
| REST          | `GET /api/v1/orderbook/{instrument}` | Order book snapshot            |
| REST          | `GET /api/v1/instruments`    | Available trading instruments          |
| WebSocket     | `/ws/market-data`            | Real-time order book updates           |
| WebSocket     | `/ws/order-updates`          | Real-time order lifecycle events       |

REST was chosen for synchronous command operations (place, cancel, query) and WebSocket for asynchronous streaming (market data, execution reports), reflecting how production crypto exchanges expose their APIs.

### Exchange Functionalities

1. **Order placement and matching** — Supports limit and market orders. A price-time priority matching engine executes against seeded order book liquidity. Limit orders that don't cross the spread rest on the book. Market orders fill at the best available price.

2. **Order lifecycle management** — Orders transition through `NEW` -> `PARTIALLY_FILLED` -> `FILLED` or `CANCELLED`. Cancellation releases reserved funds and removes resting liquidity from the book.

3. **Balance management** — Reserve-on-placement, settle-on-fill, release-on-cancellation. Buy orders reserve quote currency; sell orders reserve base currency. Insufficient balance is rejected before the order enters the book.

4. **Real-time streaming** — The market data WebSocket supports per-instrument subscribe/unsubscribe and pushes order book snapshots on every trade or cancellation. The order update WebSocket broadcasts every status change to all connected clients.

### Instruments

| Instrument | Base | Quote | Min Qty | Max Qty | Price Step |
|------------|------|-------|---------|---------|------------|
| BTCUSD     | BTC  | USD   | 0.0001  | 100     | 0.01       |
| ETHUSD     | ETH  | USD   | 0.001   | 5000    | 0.01       |
| ETHBTC     | ETH  | BTC   | 0.001   | 5000    | 0.000001   |

### API Examples

**Place a limit buy order:**
```json
POST /api/v1/orders
{
  "instrument": "BTCUSD",
  "side": "BUY",
  "type": "LIMIT",
  "quantity": 1.0,
  "price": 65000.00,
  "clientOrderId": "my-order-001"
}
```

**Subscribe to market data (WebSocket):**
```json
{ "action": "subscribe", "instruments": ["BTCUSD", "ETHUSD"] }
```

**Order book update received:**
```json
{ "type": "orderbook_update", "data": { "instrument": "BTCUSD", "bids": [...], "asks": [...] } }
```

---

## Integration Tests

### Test Strategy

Tests follow a risk-based approach, prioritising scenarios with the highest financial impact:

1. **Balance integrity** — No double-spending or phantom credits
2. **Order lifecycle correctness** — State machine transitions (NEW -> FILLED / CANCELLED)
3. **Matching accuracy** — Correct fill quantities, trade generation, order book updates
4. **Concurrency safety** — No over-reservation under parallel order flow
5. **Input validation** — Boundary values, malformed requests, unknown instruments

### Test Organisation

```
src/test/java/com/b2c2/exchange/
├── integration/
│   ├── BaseIntegrationTest.java                  # Setup, helpers, state reset
│   ├── OrderPlacementIntegrationTest.java         # 11 tests — limit/market, retrieval, filtering
│   ├── OrderCancellationIntegrationTest.java      #  6 tests — cancel lifecycle, balance release
│   ├── OrderMatchingIntegrationTest.java          #  8 tests — trades, book consumption, resting
│   ├── BalanceManagementIntegrationTest.java      # 10 tests — deposits, reservations, settlement
│   ├── MarketDataWebSocketIntegrationTest.java    #  7 tests — subscribe, book streaming, filtering
│   ├── OrderUpdateWebSocketIntegrationTest.java   #  5 tests — order lifecycle events
│   ├── EdgeCaseIntegrationTest.java               # 20 tests — validation, boundaries, invariants
│   └── ConcurrentOrderIntegrationTest.java        #  4 tests — thread-safety, race conditions
└── support/
    ├── TestDataFactory.java                       # Request payload builder
    └── WebSocketTestClient.java                   # Async WS client with blocking wait helpers
```

### Test Isolation

Every test resets exchange state via `POST /api/v1/admin/reset` in `@BeforeEach`:
- Fresh order book with seeded liquidity
- Balances restored to initial configuration
- All orders and trades cleared

### Libraries

| Library        | Version | Purpose                                      |
|----------------|---------|----------------------------------------------|
| Spring Boot    | 3.2.5   | Application framework, embedded server       |
| JUnit 5        | 5.10+   | Test lifecycle, nested test classes           |
| REST Assured   | 5.4.0   | Fluent HTTP assertions                       |
| AssertJ        | 3.25+   | Rich assertions for WebSocket and numerics   |
| Awaitility     | 4.2.1   | Async polling utilities                      |

---

## Design Choices

**In-memory state** — Fast reset and deterministic behaviour for testing. No external database required.

**Pre-seeded order book** — Realistic bid/ask liquidity seeded at startup (BTCUSD ~65,000, ETHUSD ~3,200, ETHBTC ~0.049) so tests focus on trading behaviour rather than setup.

**Synchronous matching** — Matching runs within the REST request for deterministic assertions. A production system would use async event-driven matching.

**Raw WebSocket** — JSON framing over raw WebSocket rather than STOMP/SockJS, reflecting real crypto exchange protocols.

**Risk-based test weighting** — Tests prioritise financial correctness and state machine integrity over cosmetic concerns.
