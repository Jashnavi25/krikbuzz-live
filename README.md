# Krikbuzz Live

AI-enabled simulated cricket match centre for the India AI Open build brief. Java 21, Spring Boot, PostgreSQL, native WebSocket, React and Vite. Original fictional teams/players presentation and simulated ball data.

## Live links (fill after verified deployment)
- Vercel frontend: pending
- Railway full solution/API/WSS: pending
- Repository: pending

## Quick local setup (Windows PowerShell)

1. Install/run Docker Desktop; verify `docker compose version`.
2. Copy `.env.example` to `.env`, set actual values (minimum 32-byte random JWT secret, unique DB/admin passwords); set Groq API key and an enabled model ID from the Groq console.
3. `docker compose up -d --build`. The root Dockerfile builds Java and React inside containers. No host Maven/JDK required.
4. `docker compose logs -f app` (Ctrl+C stops the log display, not the service). Open http://localhost:8080. API: http://localhost:8080/api/health.
5. `docker compose down` stops containers, preserving DB volume. Do not use `-v` unless intentionally deleting match/user data.

Optional frontend hot reload: start app, then `cd krikbuzz-frontend; npm install; npm run dev`. Open localhost:5173.

## Environment variables

See .env.example. Production DB_URL must use JDBC form jdbc:postgresql://HOST:PORT/DATABASE (Railway private host is preferred). DB_USERNAME and DB_PASSWORD must match provisioned DB. PORT is provided by host. FRONTEND_ORIGINS is a comma-separated list of exact Vercel and backend HTTPS origins (no trailing slash). AI_API_URL defaults to Groq's OpenAI-compatible chat completions endpoint. AI_MODEL must be a model available to your account. Keep keys and admin password server-side.

## Test logins

Public registration is enabled. Local optional seeded fan uses DEMO_FAN_EMAIL / DEMO_FAN_PASSWORD (choose a test-only password). For live review, create a non-privileged fan account and document its public test-only credentials here if desired. Otherwise reviewers can create a fan account using signup. Admin uses ADMIN_EMAIL / ADMIN_PASSWORD, never publish them; share privately if evaluator specifically requires administrator access. Signup never allows admin.

## API

All endpoints on backend domain:
- GET /api/health
- POST /api/auth/signup {email,password,name}
- POST /api/auth/login {email,password}
- GET /api/matches
- GET /api/matches/demo/balls?since=0
- WS /ws?matchId=demo&since=0
- POST /api/matches/demo/predictions {innings,over,bucket} (Bearer)
- GET /api/matches/demo/leaderboard
- GET /api/matches/demo/chat (recent chat)
- POST /api/matches/demo/chat {text} (Bearer)
- POST /api/matches/demo/ask {question}
- POST /api/matches/demo/simulate (admin Bearer)
- GET /api/matches/demo/recent (bounded initial feed)

## Verification

```powershell
node tests/contract-test.mjs
node tests/websocket-test.mjs
```

Set `$env:BASE_URL="https://YOUR-BACKEND.up.railway.app"` for production testing. Set `$env:REQUIRE_AI="1"` after AI configured. For Vercel proxy/API test use BASE_URL for its origin and WS_URL for actual backend /ws. Both URLs must be public. The WS script checks 50 clients, common deliveries and ordered reconnect; timestamp latency is subject to clock skew, so examine output rather than simply claiming 1s. CI runs Maven scoring tests and frontend/Docker builds.

## Feature status (update based on your tests)

| Feature | Source scaffold | Verified live? |
|---|---|---|
| Auth and roles | Implemented | Pending |
| Continuous 3-second simulation, persistence | Implemented | Pending |
| WebSocket replay and fan-out | Implemented | Pending |
| Predictions, locking, scoring | Implemented | Pending |
| Chat and moderation | Implemented (requires AI configuration) | Pending |
| AI commentary and Q&A | Implemented with constrained output and fallback | Pending |
| Responsive UI | Implemented | Pending |
| Redis / PWA / other bonuses | Not implemented | No |

## AI usage log (complete truthfully as you work)

- ChatGPT helped generate the initial full-stack source scaffold, SQL schema, Docker configuration, architecture documentation and test scripts from the supplied brief.
- I am responsible for reviewing, running, debugging and understanding all generated code. Do not claim verification until actually performed.
- Record here the date, generated code reviewed, problems observed, changes made personally, tests run and results, deployment verification, and AI limitations.
- Initial scaffold was authored with AI assistance; compiler/runtime validation and hosting configuration still require local/CI tests. No live deployment or performance result is claimed in the starter files.

See ARCHITECTURE.md for diagrams, correctness and trade-offs.
