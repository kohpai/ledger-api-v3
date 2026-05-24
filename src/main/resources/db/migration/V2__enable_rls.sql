ALTER TABLE app_user ENABLE ROW LEVEL SECURITY;
ALTER TABLE app_user FORCE ROW LEVEL SECURITY;

ALTER TABLE account ENABLE ROW LEVEL SECURITY;
ALTER TABLE account FORCE ROW LEVEL SECURITY;

ALTER TABLE category ENABLE ROW LEVEL SECURITY;
ALTER TABLE category FORCE ROW LEVEL SECURITY;

ALTER TABLE expense ENABLE ROW LEVEL SECURITY;
ALTER TABLE expense FORCE ROW LEVEL SECURITY;

ALTER TABLE income ENABLE ROW LEVEL SECURITY;
ALTER TABLE income FORCE ROW LEVEL SECURITY;

ALTER TABLE transfer ENABLE ROW LEVEL SECURITY;
ALTER TABLE transfer FORCE ROW LEVEL SECURITY;

CREATE POLICY account_isolation ON account
    USING (user_id = current_setting('app.current_user_id')::BIGINT);

CREATE POLICY category_isolation ON category
    USING (user_id = current_setting('app.current_user_id')::BIGINT);

CREATE POLICY expense_isolation ON expense
    USING (user_id = current_setting('app.current_user_id')::BIGINT);

CREATE POLICY income_isolation ON income
    USING (user_id = current_setting('app.current_user_id')::BIGINT);

CREATE POLICY transfer_isolation ON transfer
    USING (user_id = current_setting('app.current_user_id')::BIGINT);
