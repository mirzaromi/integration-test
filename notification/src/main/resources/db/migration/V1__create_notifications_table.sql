CREATE TABLE notifications (
    id          BIGSERIAL PRIMARY KEY,
    order_id    BIGINT,
    message     TEXT NOT NULL,
    channel     VARCHAR(50) NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);
