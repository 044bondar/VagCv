CREATE OR REPLACE FUNCTION fn_vehicle_versioning() RETURNS trigger AS $$
DECLARE
    rec  vehicles%ROWTYPE;
    op   CHAR(1);
    next_no INT;
BEGIN
    IF TG_OP = 'DELETE' THEN
        rec := OLD;
        op := 'D';
    ELSE
        rec := NEW;
        op := CASE TG_OP WHEN 'INSERT' THEN 'I' ELSE 'U' END;
    END IF;

    -- Рядки однієї машини серіалізуємо, щоб два паралельні UPDATE не отримали однаковий version_no.
    PERFORM pg_advisory_xact_lock(rec.id);

    SELECT COALESCE(MAX(version_no), 0) + 1 INTO next_no FROM vehicle_versions WHERE vehicle_id = rec.id;

    INSERT INTO vehicle_versions (vehicle_id, version_no, operation, valid_from, changed_by, vin, brand, model,
                                  manufacture_year, mileage_km, purchase_price, target_resale_price, status)
    VALUES (rec.id, next_no, op, now(), rec.updated_by, rec.vin, rec.brand, rec.model,
            rec.manufacture_year, rec.mileage_km, rec.purchase_price, rec.target_resale_price, rec.status);
    RETURN NULL;   -- AFTER-тригер: значення, що повертається, ігнорується
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION fn_vehicle_at(p_vehicle_id BIGINT, p_at TIMESTAMPTZ)
RETURNS SETOF vehicle_versions AS $$
    SELECT * FROM vehicle_versions
    WHERE vehicle_id = p_vehicle_id AND valid_from <= p_at
    ORDER BY version_no DESC
    LIMIT 1;
$$ LANGUAGE sql STABLE;

CREATE TRIGGER trg_vehicle_versioning
    AFTER INSERT OR UPDATE OR DELETE ON vehicles
    FOR EACH ROW EXECUTE FUNCTION fn_vehicle_versioning();
