PRAGMA journal_mode=WAL;
PRAGMA synchronous=NORMAL;
PRAGMA cache_size=10000;

CREATE TABLE IF NOT EXISTS pricing (
    id                   INTEGER  PRIMARY KEY AUTOINCREMENT,
    item_id              TEXT     NOT NULL UNIQUE,
    original_price       REAL     NOT NULL CHECK (original_price > 0),
    sale_price           REAL     NOT NULL CHECK (sale_price > 0),
    currency             TEXT     NOT NULL DEFAULT 'CLP',
    discount_percentage  REAL     NOT NULL DEFAULT 0
                                  CHECK (discount_percentage >= 0 AND discount_percentage <= 100),
    updated_at           TEXT     NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now'))
);

CREATE INDEX IF NOT EXISTS idx_pricing_item_id ON pricing(item_id);

CREATE TABLE IF NOT EXISTS installments (
    id           INTEGER  PRIMARY KEY AUTOINCREMENT,
    item_id      TEXT     NOT NULL REFERENCES pricing(item_id) ON DELETE CASCADE,
    quantity     INTEGER  NOT NULL CHECK (quantity >= 1),
    amount       REAL     NOT NULL CHECK (amount > 0),
    has_interest INTEGER  NOT NULL DEFAULT 0 CHECK (has_interest IN (0,1))
);

CREATE INDEX IF NOT EXISTS idx_installments_item_id ON installments(item_id);
