CREATE TABLE IF NOT EXISTS save_slots (
    save_id TEXT PRIMARY KEY,
    schema_version INTEGER NOT NULL,
    trainer_id TEXT NOT NULL,
    trainer_name TEXT NOT NULL,
    current_area_id TEXT NOT NULL,
    save_timestamp INTEGER NOT NULL,
    payload_json TEXT NOT NULL
);
