CREATE TABLE orders (
    id          BIGSERIAL PRIMARY KEY,
    customer_name VARCHAR(255) NOT NULL,
    item        VARCHAR(255) NOT NULL,
    quantity    INT NOT NULL CHECK (quantity > 0),
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);
