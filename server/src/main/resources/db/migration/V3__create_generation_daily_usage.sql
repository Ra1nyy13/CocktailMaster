CREATE TABLE generation_daily_usage (
    client_key TEXT NOT NULL,
    usage_date DATE NOT NULL,
    request_count INTEGER NOT NULL DEFAULT 0,

    CONSTRAINT chk_client_key
        CHECK (btrim(client_key) <> ''),

    CONSTRAINT chk_request_count
        CHECK (request_count >= 0),

    CONSTRAINT pk_generation_daily_usage
        PRIMARY KEY (client_key, usage_date)
);