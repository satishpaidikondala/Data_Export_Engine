#!/bin/bash
set -e

echo "Creating schema..."
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
    DROP TABLE IF EXISTS records;
    CREATE TABLE records (
        id BIGSERIAL PRIMARY KEY,
        created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
        name VARCHAR(255) NOT NULL,
        value DECIMAL(18, 4) NOT NULL,
        metadata JSONB NOT NULL
    );
EOSQL

echo "Seeding 10,000,000 rows. This might take a minute..."
# efficient generation using generate_series
# metadata: nested json structure
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
    INSERT INTO records (name, value, metadata)
    SELECT
        'Record ' || i,
        (random() * 1000)::decimal(18,4),
        json_build_object(
            'source', 'sensor_' || (i % 100),
            'location', json_build_object(
                'lat', (random() * 180) - 90,
                'lon', (random() * 360) - 180
            ),
            'tags', json_build_array('test', 'data', 'batch_' || (i % 10))
        )::jsonb
    FROM generate_series(1, 10000000) AS s(i);
EOSQL

echo "Database seeding completed."
