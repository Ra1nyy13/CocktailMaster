CREATE TABLE ingredient_categories (
    code TEXT PRIMARY KEY,
    display_name TEXT NOT NULL,

    CONSTRAINT chk_category_code
            CHECK (btrim(code) <> ''),

    CONSTRAINT chk_category_name
            CHECK (btrim(display_name) <> '')
);

CREATE TABLE ingredient_actions (
    code TEXT PRIMARY KEY,
    display_name TEXT NOT NULL,

    CONSTRAINT chk_action_code
            CHECK (btrim(code) <> ''),

    CONSTRAINT chk_action_name
            CHECK (btrim(display_name) <> '')
);

CREATE TABLE ingredients (
    id UUID PRIMARY KEY,
    name TEXT NOT NULL,
    category_code TEXT NOT NULL,
    asset_key TEXT,

    CONSTRAINT chk_ingredient_asset_key
        CHECK (asset_key IS NULL OR btrim(asset_key) <> ''),

    CONSTRAINT chk_ingredient_name
            CHECK (btrim(name) <> ''),

    CONSTRAINT fk_category_code
            FOREIGN KEY (category_code)
            REFERENCES ingredient_categories(code)
            ON DELETE RESTRICT
            ON UPDATE RESTRICT
);

CREATE TABLE ingredient_allowed_actions (
    ingredient_id UUID NOT NULL,
    action_code TEXT NOT NULL,

    CONSTRAINT pk_ingredient_allowed_actions
        PRIMARY KEY (ingredient_id, action_code),

    CONSTRAINT fk_ingredient_id
            FOREIGN KEY (ingredient_id)
            REFERENCES ingredients(id)
            ON DELETE CASCADE
            ON UPDATE RESTRICT,

    CONSTRAINT fk_action_code
            FOREIGN KEY (action_code)
            REFERENCES ingredient_actions(code)
            ON DELETE RESTRICT
            ON UPDATE RESTRICT
);

CREATE INDEX idx_ingredients_category_code
    ON ingredients(category_code);

CREATE INDEX idx_allowed_actions_action_code
    ON ingredient_allowed_actions(action_code);
