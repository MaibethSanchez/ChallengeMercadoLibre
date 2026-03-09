PRAGMA journal_mode=WAL;
PRAGMA synchronous=NORMAL;
PRAGMA cache_size=10000;

CREATE TABLE IF NOT EXISTS shipping_options (
    id                      INTEGER  PRIMARY KEY AUTOINCREMENT,
    item_id                 TEXT     NOT NULL UNIQUE,
    is_free                 INTEGER  NOT NULL DEFAULT 0 CHECK (is_free IN (0,1)),
    estimated_delivery_days INTEGER  NOT NULL DEFAULT 3 CHECK (estimated_delivery_days >= 0)
);

CREATE INDEX IF NOT EXISTS idx_shipping_item_id ON shipping_options(item_id);

CREATE TABLE IF NOT EXISTS shipping_methods (
    id           INTEGER  PRIMARY KEY AUTOINCREMENT,
    method_id    TEXT     NOT NULL UNIQUE,
    item_id      TEXT     NOT NULL REFERENCES shipping_options(item_id) ON DELETE CASCADE,
    name         TEXT     NOT NULL,
    cost         REAL     NOT NULL DEFAULT 0.0 CHECK (cost >= 0)
);

CREATE INDEX IF NOT EXISTS idx_methods_item_id ON shipping_methods(item_id);
