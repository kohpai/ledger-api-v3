CREATE FUNCTION set_user_id_from_session()
    RETURNS TRIGGER AS $$
BEGIN
    IF NEW.user_id IS NULL THEN
        NEW.user_id = current_setting('app.current_user_id')::BIGINT;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER account_set_user_id
    BEFORE INSERT ON account
    FOR EACH ROW
EXECUTE FUNCTION set_user_id_from_session();

CREATE TRIGGER category_set_user_id
    BEFORE INSERT ON category
    FOR EACH ROW
EXECUTE FUNCTION set_user_id_from_session();

CREATE TRIGGER transaction_set_user_id
    BEFORE INSERT ON transaction
    FOR EACH ROW
EXECUTE FUNCTION set_user_id_from_session();
