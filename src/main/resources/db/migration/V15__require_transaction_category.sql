-- Every transaction has a category, "Other" by default. Move the ones
-- without a category to their user's "Other", creating it where missing.

-- FORCE row-level security applies to the table owner too, and no
-- app.current_user_id is set here; lift it for this cross-user rewrite.
ALTER TABLE category NO FORCE ROW LEVEL SECURITY;
ALTER TABLE transaction NO FORCE ROW LEVEL SECURITY;

INSERT INTO category (name, type, user_id)
SELECT DISTINCT 'Other', 'ANY', t.user_id
FROM transaction t
WHERE t.category_id IS NULL
  AND NOT EXISTS (SELECT 1
                  FROM category c
                  WHERE c.user_id = t.user_id
                    AND c.name = 'Other');

UPDATE transaction t
SET category_id = c.id
FROM category c
WHERE t.category_id IS NULL
  AND c.user_id = t.user_id
  AND c.name = 'Other';

ALTER TABLE transaction
    ALTER COLUMN category_id SET NOT NULL;

ALTER TABLE category FORCE ROW LEVEL SECURITY;
ALTER TABLE transaction FORCE ROW LEVEL SECURITY;
