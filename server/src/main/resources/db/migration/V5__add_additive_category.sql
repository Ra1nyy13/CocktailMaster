INSERT INTO ingredient_categories (code, display_name)
VALUES ('ADDITIVE', 'Дополнения')
ON CONFLICT (code) DO NOTHING;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM ingredient_categories
        WHERE code = 'ADDITIVE' AND display_name = 'Дополнения'
    ) THEN
        RAISE EXCEPTION 'Catalog category ADDITIVE already has a different display name';
    END IF;
END $$;
