-- 1. Create the non-admin application user
CREATE USER expense_ledger WITH PASSWORD 'expense_ledger';

-- 2. Grant connection rights to the default database
GRANT CONNECT ON DATABASE test TO expense_ledger;

-- 3. Ensure the user can use the public schema
GRANT USAGE ON SCHEMA public TO expense_ledger;

-- 4. Set default privileges so app_user can read/write future tables created by Flyway
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO expense_ledger;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT USAGE, SELECT ON SEQUENCES TO expense_ledger;

-- 5. Grant permissions on existing tables and sequences (crucial!)
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO expense_ledger;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO expense_ledger;
