ALTER TABLE transaction
    RENAME COLUMN committed_at TO occurred_at;

ALTER TABLE transaction
    ALTER COLUMN occurred_at SET NOT NULL;
