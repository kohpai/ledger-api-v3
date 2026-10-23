-- Money now rejects amounts finer than the currency's minor unit; round the
-- ones stored before that, half-even, so they load into a valid Money.

-- FORCE row-level security applies to the table owner too, and no
-- app.current_user_id is set here; lift it for this cross-user rewrite.
ALTER TABLE account NO FORCE ROW LEVEL SECURITY;
ALTER TABLE transaction NO FORCE ROW LEVEL SECURITY;

-- Mirrors Currency.minorUnits.
CREATE FUNCTION pg_temp.minor_units(currency TEXT) RETURNS INT
    LANGUAGE sql AS
$$
SELECT CASE currency WHEN 'JPY' THEN 0 ELSE 2 END
$$;

CREATE FUNCTION pg_temp.round_half_even(x NUMERIC, places INT)
    RETURNS NUMERIC
    LANGUAGE sql AS
$$
SELECT CASE
           WHEN abs(scaled - trunc(scaled)) = 0.5
               AND mod(trunc(scaled), 2) = 0
               THEN trunc(scaled) / power(10::NUMERIC, places)
           ELSE round(x, places)
           END
FROM (SELECT x * power(10::NUMERIC, places) AS scaled) s
$$;

UPDATE account
SET balance = pg_temp.round_half_even(balance, pg_temp.minor_units(currency))
WHERE balance <> round(balance, pg_temp.minor_units(currency));

-- An amount must stay positive: one that rounds to zero keeps one minor unit.
UPDATE transaction
SET amount = greatest(
        pg_temp.round_half_even(amount, pg_temp.minor_units(currency)),
        power(10::NUMERIC, -pg_temp.minor_units(currency)))
WHERE amount <> round(amount, pg_temp.minor_units(currency));

UPDATE transaction
SET converted_amount = greatest(
        pg_temp.round_half_even(
                converted_amount,
                pg_temp.minor_units(converted_currency)),
        power(10::NUMERIC, -pg_temp.minor_units(converted_currency)))
WHERE converted_amount <>
      round(converted_amount, pg_temp.minor_units(converted_currency));

ALTER TABLE account FORCE ROW LEVEL SECURITY;
ALTER TABLE transaction FORCE ROW LEVEL SECURITY;
