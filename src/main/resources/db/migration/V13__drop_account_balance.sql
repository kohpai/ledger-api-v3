-- Balances are derived from balance checks (V12 opened one per account);
-- nothing reads or writes the stored balance any more.
ALTER TABLE account DROP COLUMN balance;
