ALTER TABLE app_user ENABLE ROW LEVEL SECURITY;
ALTER TABLE app_user FORCE ROW LEVEL SECURITY;

ALTER TABLE account ENABLE ROW LEVEL SECURITY;
ALTER TABLE account FORCE ROW LEVEL SECURITY;

ALTER TABLE category ENABLE ROW LEVEL SECURITY;
ALTER TABLE category FORCE ROW LEVEL SECURITY;

ALTER TABLE transaction ENABLE ROW LEVEL SECURITY;
ALTER TABLE transaction FORCE ROW LEVEL SECURITY;

CREATE POLICY account_isolation ON account
    USING (user_id = current_setting('app.current_user_id')::BIGINT);

CREATE POLICY category_isolation ON category
    USING (user_id = current_setting('app.current_user_id')::BIGINT);

CREATE POLICY expense_isolation ON transaction
    USING (user_id = current_setting('app.current_user_id')::BIGINT);
