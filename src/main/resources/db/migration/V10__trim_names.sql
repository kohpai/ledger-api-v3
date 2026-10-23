-- Account and category names are now trimmed and never blank. Bring the
-- stored ones in line, then resolve the clashes that creates as V9 did.

-- FORCE row-level security applies to the table owner too, and no
-- app.current_user_id is set here; lift it for this cross-user rewrite.
ALTER TABLE account NO FORCE ROW LEVEL SECURITY;
ALTER TABLE category NO FORCE ROW LEVEL SECURITY;
ALTER TABLE transaction NO FORCE ROW LEVEL SECURITY;

-- Names clash while they're rewritten; the indexes come back at the end.
DROP INDEX account_lower_name_user_id_key;
DROP INDEX category_lower_name_user_id_key;

-- Trims all whitespace, like Kotlin's String.trim, not just spaces.
UPDATE account
SET name = coalesce(
        nullif(regexp_replace(name, '^\s+|\s+$', '', 'g'), ''),
        'Unnamed')
WHERE name ~ '^\s|\s$'
   OR name = '';

UPDATE category
SET name = coalesce(
        nullif(regexp_replace(name, '^\s+|\s+$', '', 'g'), ''),
        'Unnamed')
WHERE name ~ '^\s|\s$'
   OR name = '';

-- Categories: merge into "Other" if in the group, else the oldest.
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

-- Accounts: the oldest keeps its name, each newer one gets " (n)".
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

CREATE UNIQUE INDEX account_lower_name_user_id_key
    ON account (lower(name), user_id);
CREATE UNIQUE INDEX category_lower_name_user_id_key
    ON category (lower(name), user_id);

ALTER TABLE account FORCE ROW LEVEL SECURITY;
ALTER TABLE category FORCE ROW LEVEL SECURITY;
ALTER TABLE transaction FORCE ROW LEVEL SECURITY;
