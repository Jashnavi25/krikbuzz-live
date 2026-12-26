CREATE TABLE IF NOT EXISTS users (
 id BIGSERIAL PRIMARY KEY, email VARCHAR(254) UNIQUE NOT NULL, name VARCHAR(80) NOT NULL,
 password_hash TEXT NOT NULL, role VARCHAR(10) NOT NULL CHECK(role IN ('fan','admin'))
);
CREATE TABLE IF NOT EXISTS balls (
 match_id TEXT NOT NULL, seq BIGINT NOT NULL, innings INTEGER NOT NULL,
 over_no INTEGER NOT NULL, runs INTEGER NOT NULL, batter_runs INTEGER NOT NULL,
 batter TEXT NOT NULL, legal BOOLEAN NOT NULL, payload TEXT NOT NULL,
 commentary TEXT, commentary_source TEXT,
 PRIMARY KEY(match_id,seq)
);
CREATE INDEX IF NOT EXISTS balls_over_idx ON balls(match_id,innings,over_no);
CREATE TABLE IF NOT EXISTS predictions (
 id BIGSERIAL PRIMARY KEY, user_id BIGINT REFERENCES users(id), match_id TEXT NOT NULL,
 innings INTEGER NOT NULL, over_no INTEGER NOT NULL,
 bucket VARCHAR(5) NOT NULL CHECK(bucket IN ('0-5','6-10','11+')), points INTEGER,
 UNIQUE(user_id,match_id,innings,over_no)
);
CREATE TABLE IF NOT EXISTS chat (
 id BIGSERIAL PRIMARY KEY, user_id BIGINT REFERENCES users(id), match_id TEXT NOT NULL,
 text VARCHAR(500) NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
