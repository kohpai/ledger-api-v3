-- Balances are now derived from balance checks. Give every account an
-- opening check that keeps its stored balance: the stored balance minus
-- the flow of all its transactions, dated just before the first of them
-- (a transaction at a check's time would count as already in it), or now
-- if it has none.

-- FORCE row-level security applies to the table owner too, and no
-- app.current_user_id is set here; lift it for this cross-user rewrite.
ALTER TABLE account NO FORCE ROW LEVEL SECURITY;
ALTER TABLE transaction NO FORCE ROW LEVEL SECURITY;
ALTER TABLE balance_check NO FORCE ROW LEVEL SECURITY;

INSERT INTO balance_check (account_id, balance, currency, at, user_id)
SELECT a.id,
       a.balance
           - coalesce((SELECT sum(coalesce(t.converted_amount, t.amount))
                       FROM transaction t
                       WHERE t.to_account_id = a.id), 0)
           + coalesce((SELECT sum(t.amount)
                       FROM transaction t
                       WHERE t.from_account_id = a.id), 0),
       a.currency,
       coalesce((SELECT min(t.occurred_at)
                 FROM transaction t
                 WHERE a.id IN (t.from_account_id, t.to_account_id))
                    - INTERVAL '1 microsecond',
                now()),
       a.user_id
FROM account a
WHERE NOT EXISTS (SELECT 1 FROM balance_check c WHERE c.account_id = a.id);

ALTER TABLE account FORCE ROW LEVEL SECURITY;
ALTER TABLE transaction FORCE ROW LEVEL SECURITY;
ALTER TABLE balance_check FORCE ROW LEVEL SECURITY;
