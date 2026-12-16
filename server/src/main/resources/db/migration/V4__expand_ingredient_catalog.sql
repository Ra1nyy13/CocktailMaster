-- Проверка конфликтов и заполнение демонстрационного каталога выполняются в одной транзакции Flyway.
LOCK TABLE ingredient_categories, ingredients, ingredient_allowed_actions IN SHARE ROW EXCLUSIVE MODE;

DO $expand_catalog$
DECLARE
    seed RECORD;
    existing ingredients%ROWTYPE;
    conflicting_id UUID;
BEGIN
    INSERT INTO ingredient_categories (code, display_name)
    VALUES ('SWEETENER', 'Подсластители')
    ON CONFLICT (code) DO NOTHING;

    IF NOT EXISTS (
        SELECT 1 FROM ingredient_categories
        WHERE code = 'SWEETENER' AND display_name = 'Подсластители'
    ) THEN
        RAISE EXCEPTION 'Catalog expansion: category SWEETENER already has a different display name';
    END IF;

    FOR seed IN
        SELECT * FROM (VALUES
            ('06dfb410-3bd3-4c57-bac1-992a934dda68'::UUID, 'Вода',  'BASE',      'water',   ARRAY['вода', 'water'], TRUE, ARRAY['ADD']),
            ('c456647a-1398-4236-97a8-57729a3ea065'::UUID, 'Лайм',  'FRUIT',     'lime',    ARRAY['лайм', 'lime'], TRUE, ARRAY['ADD', 'SQUEEZE', 'SLICE']),
            ('b16408e9-58db-47a7-bf0a-23aea7a95144'::UUID, 'Мята',  'HERB',      'mint',    ARRAY['мята', 'mint'], TRUE, ARRAY['ADD', 'MUDDLE']),
            ('833c99c3-f2ff-5af4-b649-4e11b102346b'::UUID, 'Джин',  'BASE',      'gin',     ARRAY['джин', 'gin'], FALSE, ARRAY['ADD']),
            ('85744048-a0ac-598a-a97a-b1efd976595d'::UUID, 'Водка', 'BASE',      'vodka',   ARRAY['водка', 'vodka'], FALSE, ARRAY['ADD']),
            ('15bcf1de-0093-503f-80be-8a1652131fae'::UUID, 'Тоник', 'BASE',      'tonic',   ARRAY['тоник', 'tonic'], FALSE, ARRAY['ADD']),
            ('9b8480a8-4935-5016-801d-905104146f94'::UUID, 'Ром',   'BASE',      'rum',     ARRAY['ром', 'rum'], FALSE, ARRAY['ADD']),
            ('1603e1a9-99cf-5a7b-bcbd-8e95fbe7af72'::UUID, 'Виски', 'BASE',      'whiskey', ARRAY['виски', 'whiskey', 'whisky'], FALSE, ARRAY['ADD']),
            ('1d8ecdab-e9a9-5d01-90f4-ef0a0ed0aab2'::UUID, 'Сахар', 'SWEETENER', 'sugar',   ARRAY['сахар', 'sugar'], FALSE, ARRAY['ADD'])
        ) AS catalog_seed (id, name, category_code, asset_key, names, original, actions)
    LOOP
        SELECT id INTO conflicting_id
        FROM ingredients
        WHERE id <> seed.id
          AND (lower(btrim(name)) = ANY(seed.names) OR lower(btrim(asset_key)) = seed.asset_key)
        ORDER BY id
        LIMIT 1;

        IF conflicting_id IS NOT NULL THEN
            RAISE EXCEPTION 'Catalog expansion: % conflicts with ingredient %; reconcile the deployed catalog first',
                seed.asset_key, conflicting_id;
        END IF;

        SELECT * INTO existing FROM ingredients WHERE id = seed.id;
        IF FOUND THEN
            IF NOT (lower(btrim(existing.name)) = ANY(seed.names))
                OR existing.category_code <> seed.category_code
                OR (existing.asset_key IS DISTINCT FROM seed.asset_key AND NOT (seed.original AND existing.asset_key IS NULL))
            THEN
                RAISE EXCEPTION 'Catalog expansion: UUID % already represents a different ingredient', seed.id;
            END IF;
            IF seed.original AND existing.asset_key IS NULL THEN
                UPDATE ingredients SET asset_key = seed.asset_key WHERE id = seed.id;
            END IF;
        ELSIF seed.original THEN
            RAISE EXCEPTION 'Catalog expansion: original ingredient % (%) is missing; reconcile the deployed catalog first',
                seed.asset_key, seed.id;
        ELSE
            INSERT INTO ingredients (id, name, category_code, asset_key)
            VALUES (seed.id, seed.name, seed.category_code, seed.asset_key);
        END IF;

        INSERT INTO ingredient_allowed_actions (ingredient_id, action_code)
        SELECT seed.id, unnest(seed.actions)
        ON CONFLICT (ingredient_id, action_code) DO NOTHING;
    END LOOP;
END;
$expand_catalog$;
