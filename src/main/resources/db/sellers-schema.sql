PRAGMA journal_mode=WAL;
PRAGMA synchronous=NORMAL;
PRAGMA cache_size=10000;

CREATE TABLE IF NOT EXISTS sellers (
    id                      INTEGER  PRIMARY KEY AUTOINCREMENT,
    seller_id               TEXT     NOT NULL UNIQUE,
    email                   TEXT     NOT NULL UNIQUE,
    password_hash           TEXT     NOT NULL,
    display_name            TEXT     NOT NULL,
    reputation_level        TEXT     NOT NULL DEFAULT 'NEW'
                                     CHECK (reputation_level IN ('NEW','BRONZE','SILVER','GOLD','PLATINUM')),
    positive_rating_percent REAL     NOT NULL DEFAULT 0.0
                                     CHECK (positive_rating_percent >= 0 AND positive_rating_percent <= 100),
    total_sales             INTEGER  NOT NULL DEFAULT 0 CHECK (total_sales >= 0),
    created_at              TEXT     NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
    updated_at              TEXT     NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now'))
);

CREATE INDEX IF NOT EXISTS idx_sellers_seller_id ON sellers(seller_id);
CREATE INDEX IF NOT EXISTS idx_sellers_email     ON sellers(email);
