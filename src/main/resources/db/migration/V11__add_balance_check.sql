-- A balance check is a counted balance of an account at a time. Balances
-- are derived from the latest check and the transactions after it.
CREATE TABLE balance_check
(
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id BIGINT         NOT NULL
        REFERENCES account (id) ON DELETE CASCADE,
    balance    NUMERIC(19, 4) NOT NULL,
    currency   TEXT           NOT NULL,
    at         TIMESTAMPTZ    NOT NULL,
    user_id    BIGINT         NOT NULL REFERENCES app_user (id)
);

CREATE INDEX balance_check_account_id_at_idx
    ON balance_check (account_id, at);

ALTER TABLE balance_check ENABLE ROW LEVEL SECURITY;
ALTER TABLE balance_check FORCE ROW LEVEL SECURITY;

CREATE POLICY balance_check_isolation ON balance_check
    USING (user_id = current_setting('app.current_user_id')::BIGINT);

CREATE TRIGGER balance_check_set_user_id
    BEFORE INSERT ON balance_check
    FOR EACH ROW
EXECUTE FUNCTION set_user_id_from_session();

-- Sum an account's flow between two times from the index alone.
CREATE INDEX transaction_from_account_id_occurred_at_idx
    ON transaction (from_account_id, occurred_at) INCLUDE (amount);
CREATE INDEX transaction_to_account_id_occurred_at_idx
    ON transaction (to_account_id, occurred_at)
    INCLUDE (amount, converted_amount);
