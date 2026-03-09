PRAGMA journal_mode=WAL;
PRAGMA synchronous=NORMAL;
PRAGMA cache_size=10000;

CREATE TABLE IF NOT EXISTS products (
    id            INTEGER      PRIMARY KEY AUTOINCREMENT,
    item_id       TEXT         NOT NULL UNIQUE,
    seller_id     TEXT         NOT NULL,
    title         TEXT         NOT NULL,
    category      TEXT         NOT NULL,
    condition     TEXT         NOT NULL CHECK (condition IN ('NEW','USED','REFURBISHED')),
    status        TEXT         NOT NULL DEFAULT 'ACTIVE'
                               CHECK (status IN ('ACTIVE','PAUSED','DELETED')),
    stock         INTEGER      NOT NULL DEFAULT 0 CHECK (stock >= 0),
    created_at    TEXT         NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
    updated_at    TEXT         NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ','now')),
    deleted_at    TEXT         NULL
);

CREATE INDEX IF NOT EXISTS idx_products_item_id    ON products(item_id);
CREATE INDEX IF NOT EXISTS idx_products_seller_id  ON products(seller_id);
CREATE INDEX IF NOT EXISTS idx_products_status     ON products(status);
CREATE INDEX IF NOT EXISTS idx_products_cat_status ON products(category, status);

CREATE TABLE IF NOT EXISTS product_attributes (
    id         INTEGER  PRIMARY KEY AUTOINCREMENT,
    item_id    TEXT     NOT NULL REFERENCES products(item_id) ON DELETE CASCADE,
    name       TEXT     NOT NULL,
    value      TEXT     NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_attrs_item_id ON product_attributes(item_id);

CREATE TABLE IF NOT EXISTS product_images (
    id          INTEGER  PRIMARY KEY AUTOINCREMENT,
    image_id    TEXT     NOT NULL UNIQUE,
    item_id     TEXT     NOT NULL REFERENCES products(item_id) ON DELETE CASCADE,
    url         TEXT     NOT NULL,
    is_primary  INTEGER  NOT NULL DEFAULT 0 CHECK (is_primary IN (0,1)),
    sort_order  INTEGER  NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_images_item_id ON product_images(item_id);
