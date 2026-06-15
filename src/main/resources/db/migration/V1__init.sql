CREATE TABLE app_user
(
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    is_initialized   BOOLEAN NOT NULL DEFAULT FALSE,
    provider_user_id TEXT    NOT NULL UNIQUE
);

CREATE TABLE account
(
    id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name     TEXT           NOT NULL,
    balance  NUMERIC(19, 4) NOT NULL,
    currency TEXT           NOT NULL,
    user_id  BIGINT         NOT NULL REFERENCES app_user (id),
    UNIQUE (name, user_id)
);

CREATE TABLE category
(
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name    TEXT   NOT NULL,
    user_id BIGINT NOT NULL REFERENCES app_user (id),
    UNIQUE (name, user_id)
);

CREATE TABLE transaction
(
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    type               VARCHAR(10)    NOT NULL,
    amount             NUMERIC(19, 4) NOT NULL,
    currency           TEXT           NOT NULL,
    converted_amount   NUMERIC(19, 4),
    converted_currency TEXT,
    from_account_id    BIGINT REFERENCES account (id),
    to_account_id      BIGINT REFERENCES account (id),
    user_id            BIGINT         NOT NULL REFERENCES app_user (id),
    category_id        BIGINT REFERENCES category (id),
    committed_at       TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_expense_from
        CHECK (type != 'EXPENSE' OR from_account_id IS NOT NULL),
    CONSTRAINT chk_expense_no_conversion
        CHECK (type != 'EXPENSE' OR
               (converted_amount IS NULL AND converted_currency IS NULL)),

    CONSTRAINT chk_income_to
        CHECK (type != 'INCOME' OR to_account_id IS NOT NULL),
    CONSTRAINT chk_income_no_conversion
        CHECK (type != 'INCOME' OR
               (converted_amount IS NULL AND converted_currency IS NULL)),

    CONSTRAINT chk_transfer_accounts
        CHECK (type != 'TRANSFER' OR
               (from_account_id IS NOT NULL AND to_account_id IS NOT NULL)),

    CONSTRAINT chk_valid_type
        CHECK (type IN ('EXPENSE', 'INCOME', 'TRANSFER'))
);
