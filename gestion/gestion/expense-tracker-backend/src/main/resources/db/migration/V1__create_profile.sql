CREATE TABLE user_profile (
    id BIGINT PRIMARY KEY CHECK (id = 1),
    name VARCHAR(80) NOT NULL,
    email VARCHAR(254) NOT NULL,
    currency VARCHAR(3) NOT NULL CHECK (currency IN ('EUR', 'USD', 'XOF'))
);
