# Architecture

## System context

```mermaid
flowchart LR
 V[Vercel React UI] -->|HTTPS REST| B[Spring Boot API]
 V -->|WSS /ws| H[WebSocket hub]
 L[Same-origin Spring UI] --> B
 L --> H
 S[Scheduler 3 sec] --> M[Match service / serialized transactions]
 B --> M
 M --> P[(PostgreSQL)]
 M -->|Commit then enqueue| H
 M -->|Async commentary| A[LLM provider]
 B -->|Moderation / intent| A
 A --> M
```

Single Spring instance, one demo match. Railway can serve the React static bundle as well as the API and WS endpoint. Vercel hosts the independently built interface and connects directly to Railway's secure backend. API/WS tests should target the same-origin Railway domain unless the Vercel alias is verified to proxy WS upgrades.

## Data model

```mermaid
erDiagram
 USERS ||--o{ PREDICTIONS : predicts
 USERS ||--o{ CHAT : posts
 USERS { bigint id PK
  string email UK
  string password_hash
  string role
 }
 BALLS { string match_id PK
  bigint seq PK
  int innings
  int over_no
  int runs
  int batter_runs
  string batter
  bool legal
  string payload
  string commentary
 }
 PREDICTIONS { bigint id PK
  bigint user_id FK
  string match_id
  int innings
  int over_no
  string bucket
  int points
 }
 CHAT { bigint id PK
  bigint user_id FK
  string match_id
  string text
  timestamp created_at
 }
```

Match id demo is fixed. The primary key (match_id, seq) preserves ordering across restarts and innings. Innings identifiers increase forever (one cycle is two 20-over innings) so predictions can't collide after a restart. The simulator is deliberately fictional; simplified innings end after 120 legal balls or ten wickets, not a full chase/result rules engine. Ball payload stores score snapshots and batter rotation; extra wide runs do not count as legal deliveries or batter runs. Prediction unique constraint is (user_id, match_id, innings, over_no). Chat is durable; recent history is limited to 50.

## Replay and delivery

1. Scheduler and admin simulation use the same synchronized MatchService.
2. Transaction loads last committed ball, derives next seq and state, writes ball, settles completed over predictions.
3. Commit happens before fan-out to per-client FIFO queues. Each peer has its own virtual-thread sender; a slow peer does not block simulation.
4. A connection with since=N takes the same service lock. Query seq>N in ascending order and enqueue it before any later delivery can be published. Browser ignores duplicate seq and reconnects on a gap.
5. Commentary arrives separately tagged type=commentary with the same ball seq. It cannot block or rewrite official score.
6. Reconnecting browsers request replay from their last applied sequence; on initial load they take a bounded recent scorecard then subscribe after its last seq. Full-history API remains available.

## Prediction and moderation

Over number is 1-based. Open prediction is the next over that has not had a first delivery. The first delivery includes a wide. Server rechecks target under the same match lock, database rejects duplicates, and transaction scores on last legal delivery or innings end. 10 same bucket, 3 adjacent, 0 other. Future predictions invalidated by early innings end receive 0 points. Leaderboard aggregates committed points.

Auth uses HMAC-SHA256 signed JWT with 24h expiry, roles loaded from DB per privileged request, BCrypt password hashing, fan-only signup, admin seeded from environment. Chat requires bearer token. Local per-user sliding window counts 5 attempts per 10s. Local abuse filter plus LLM classification; uncertain/unavailable moderation fails closed (503), clearly abusive message 422, limit 429. Rate limit state is in memory and resets on restart.

## AI safety

- Commentary: model receives ball data and three truthful candidate lines and chooses an exact line. Output outside the allowed lines is discarded; deterministic data description is saved with source=fallback if provider fails.
- Q&A: classify intent with supported deterministic patterns and model intent for paraphrases; Java/SQL compute answers and render numbers. No model-generated numeric stats are returned. Unsupported questions get a refusal. Current innings only.
- Moderation: prompt treats user chat as data, verifies exact ALLOW/BLOCK. No provider credential in frontend.

## Trade-offs and scale

The single-instance lock ensures no race during replay or over start. It is not safe for multiple simulator replicas; keep exactly one replica. A replay very far behind loads all missing balls and can temporarily stall simulation; a 50k-message queue disconnects excessively slow clients. For sustained large-scale service use indexed paginated replay with a high-water mark, durable event log, ordered per-match producer, distributed locking/outbox and Redis Pub/Sub or Kafka, multiple WebSocket gateways with backpressure. At 100,000 users network bandwidth, open socket/file-descriptor limits, queue memory and serialization dominate before SQL inserts. Offload leaderboard queries and batch/cached AI requests; provider quota is a hard limit. There are ~28,800 deliveries/day and up to that many AI commentary calls. Choose quota/budget accordingly; fallback is explicitly labeled and does not count as AI commentary. Monitor DB growth and logs. No Redis/bonus/PWA included.
