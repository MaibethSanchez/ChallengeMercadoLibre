PRAGMA journal_mode=WAL;
PRAGMA synchronous=NORMAL;
PRAGMA cache_size=10000;

CREATE TABLE IF NOT EXISTS reviews (
    id           INTEGER  PRIMARY KEY AUTOINCREMENT,
    review_id    TEXT     NOT NULL UNIQUE,
    item_id      TEXT     NOT NULL,
    rating       INTEGER  NOT NULL CHECK (rating >= 1 AND rating <= 5),
    comment      TEXT     NULL,
    buyer_alias  TEXT     NOT NULL,
    created_at   TEXT     NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now'))
);

CREATE INDEX IF NOT EXISTS idx_reviews_item_id     ON reviews(item_id);
CREATE INDEX IF NOT EXISTS idx_reviews_item_rating ON reviews(item_id, rating);
CREATE INDEX IF NOT EXISTS idx_reviews_created_at  ON reviews(item_id, created_at DESC);
