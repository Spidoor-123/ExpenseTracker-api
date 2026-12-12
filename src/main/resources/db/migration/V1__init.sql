CREATE TABLE users (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    email       VARCHAR(255) NOT NULL UNIQUE,
    password    VARCHAR(255) NOT NULL,
    role        VARCHAR(20)  NOT NULL,
    created_at  TIMESTAMP    NOT NULL
);

CREATE TABLE expenses (
    id           BIGSERIAL PRIMARY KEY,
    title        VARCHAR(100)   NOT NULL,
    description  VARCHAR(500),
    amount       NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    category     VARCHAR(30)    NOT NULL,
    expense_date DATE           NOT NULL,
    user_id      BIGINT         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at   TIMESTAMP      NOT NULL,
    updated_at   TIMESTAMP      NOT NULL
);

-- Most queries are "this user's expenses, filtered by date or category"
CREATE INDEX idx_expenses_user_date ON expenses (user_id, expense_date);
CREATE INDEX idx_expenses_user_category ON expenses (user_id, category);
