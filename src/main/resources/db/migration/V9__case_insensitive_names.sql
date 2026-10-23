-- Account and category names become unique per user regardless of case.

-- FORCE row-level security applies to the table owner too, and no
-- app.current_user_id is set here; lift it for this cross-user rewrite.
ALTER TABLE account NO FORCE ROW LEVEL SECURITY;
ALTER TABLE category NO FORCE ROW LEVEL SECURITY;
ALTER TABLE transaction NO FORCE ROW LEVEL SECURITY;

-- Categories are labels: merge each case-insensitive group into one row,
-- the sentinel "Other" if it is in the group, else the oldest.
CREATE TEMPORARY TABLE category_survivor ON COMMIT DROP AS
SELECT id,
       first_value(id) OVER (
           PARTITION BY user_id, lower(name)
           ORDER BY name = 'Other' DESC, id
           ) AS survivor_id
FROM category;

UPDATE transaction t
SET category_id = s.survivor_id
FROM category_survivor s
WHERE t.category_id = s.id
  AND s.id <> s.survivor_id;

DELETE
FROM category c
    USING category_survivor s
WHERE c.id = s.id
  AND s.id <> s.survivor_id;

-- Accounts hold money, so they are never merged: the oldest keeps its
-- name and each newer one gets a " (n)" suffix.
UPDATE account a
SET name = a.name || ' (' || ranked.n || ')'
FROM (SELECT id,
             row_number() OVER (
                 PARTITION BY user_id, lower(name)
                 ORDER BY id
                 ) AS n
      FROM account) ranked
WHERE a.id = ranked.id
  AND ranked.n > 1;

ALTER TABLE account DROP CONSTRAINT account_name_user_id_key;
ALTER TABLE category DROP CONSTRAINT category_name_user_id_key;
CREATE UNIQUE INDEX account_lower_name_user_id_key
    ON account (lower(name), user_id);
CREATE UNIQUE INDEX category_lower_name_user_id_key
    ON category (lower(name), user_id);

ALTER TABLE account FORCE ROW LEVEL SECURITY;
ALTER TABLE category FORCE ROW LEVEL SECURITY;
ALTER TABLE transaction FORCE ROW LEVEL SECURITY;
