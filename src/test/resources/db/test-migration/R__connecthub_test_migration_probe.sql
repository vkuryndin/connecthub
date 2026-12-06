CREATE TABLE IF NOT EXISTS connecthub_test_migration_probe (
    id INTEGER PRIMARY KEY,
    value VARCHAR(16) NOT NULL
);

INSERT INTO connecthub_test_migration_probe (id, value)
VALUES (1, 'ok')
ON CONFLICT (id) DO UPDATE SET value = EXCLUDED.value;
