CREATE TABLE app_user
(
    id BIGSERIAL PRIMARY KEY
);

CREATE TABLE account
(
    id       BIGSERIAL PRIMARY KEY,
    name     TEXT           NOT NULL,
    balance  NUMERIC(19, 4) NOT NULL,
    currency TEXT           NOT NULL,
    user_id  BIGINT         NOT NULL REFERENCES app_user (id)
);

CREATE TABLE category
(
    id      BIGSERIAL PRIMARY KEY,
    name    TEXT   NOT NULL,
    user_id BIGINT NOT NULL REFERENCES app_user (id),
    UNIQUE (name, user_id)
);

CREATE SEQUENCE transaction_id_seq;

CREATE TABLE expense
(
    id              BIGINT PRIMARY KEY DEFAULT nextval('transaction_id_seq'),
    amount          NUMERIC(19, 4) NOT NULL,
    currency        TEXT           NOT NULL,
    from_account_id BIGINT         NOT NULL REFERENCES account (id),
    user_id         BIGINT         NOT NULL REFERENCES app_user (id),
    category_id     BIGINT REFERENCES category (id),
    is_committed    BOOLEAN        NOT NULL DEFAULT FALSE,
    committed_at    TIMESTAMPTZ
);

CREATE TABLE income
(
    id            BIGINT PRIMARY KEY DEFAULT nextval('transaction_id_seq'),
    amount        NUMERIC(19, 4) NOT NULL,
    currency      TEXT           NOT NULL,
    to_account_id BIGINT         NOT NULL REFERENCES account (id),
    user_id       BIGINT         NOT NULL REFERENCES app_user (id),
    category_id   BIGINT REFERENCES category (id),
    is_committed  BOOLEAN        NOT NULL DEFAULT FALSE,
    committed_at  TIMESTAMPTZ
);

CREATE TABLE transfer
(
    id                 BIGINT PRIMARY KEY DEFAULT nextval('transaction_id_seq'),
    amount             NUMERIC(19, 4) NOT NULL,
    currency           TEXT           NOT NULL,
    converted_amount   NUMERIC(19, 4),
    converted_currency TEXT,
    from_account_id    BIGINT         NOT NULL REFERENCES account (id),
    to_account_id      BIGINT         NOT NULL REFERENCES account (id),
    user_id            BIGINT         NOT NULL REFERENCES app_user (id),
    category_id        BIGINT REFERENCES category (id),
    is_committed       BOOLEAN        NOT NULL DEFAULT FALSE,
    committed_at       TIMESTAMPTZ
);
