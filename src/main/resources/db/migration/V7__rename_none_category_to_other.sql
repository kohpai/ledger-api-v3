-- FORCE row-level security applies to the table owner too, and no
-- app.current_user_id is set here; lift it for this cross-user rewrite.
ALTER TABLE category NO FORCE ROW LEVEL SECURITY;
ALTER TABLE transaction NO FORCE ROW LEVEL SECURITY;

-- A user's own "Other" means the same as "None": merge it into "None".
UPDATE transaction t
SET category_id = sentinel.id
FROM category own
         JOIN category sentinel
              ON sentinel.user_id = own.user_id AND sentinel.name = 'None'
WHERE own.name = 'Other'
  AND t.category_id = own.id;

DELETE
FROM category own
    USING category sentinel
WHERE own.name = 'Other'
  AND sentinel.user_id = own.user_id
  AND sentinel.name = 'None';

-- The sentinel always suits every type.
UPDATE category
SET name = 'Other',
    type = 'ANY'
WHERE name IN ('None', 'Other');

ALTER TABLE category FORCE ROW LEVEL SECURITY;
ALTER TABLE transaction FORCE ROW LEVEL SECURITY;
