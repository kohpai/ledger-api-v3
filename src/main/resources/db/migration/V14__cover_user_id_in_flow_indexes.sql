-- Row-level security filters every transaction by user_id. Covering it
-- lets the balance sums run as index-only scans.
DROP INDEX transaction_from_account_id_occurred_at_idx;
DROP INDEX transaction_to_account_id_occurred_at_idx;

CREATE INDEX transaction_from_account_id_occurred_at_idx
    ON transaction (from_account_id, occurred_at) INCLUDE (amount, user_id);
CREATE INDEX transaction_to_account_id_occurred_at_idx
    ON transaction (to_account_id, occurred_at)
    INCLUDE (amount, converted_amount, user_id);
