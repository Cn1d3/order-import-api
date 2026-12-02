CREATE TABLE orders (
                        id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                        external_order_id VARCHAR(255) UNIQUE NOT NULL,
                        ordered_at TIMESTAMP WITH TIME ZONE NOT NULL,
                        total_amount NUMERIC(15, 2) NOT NULL CHECK (total_amount >= 0)
);