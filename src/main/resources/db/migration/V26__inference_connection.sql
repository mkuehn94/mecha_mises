CREATE TABLE inference_connection (
    id INTEGER PRIMARY KEY CHECK(id=1),
    version INTEGER NOT NULL,
    base_url TEXT NOT NULL,
    timeout_seconds INTEGER NOT NULL,
    encrypted_key TEXT,
    use_default INTEGER NOT NULL
);
CREATE TABLE inference_change (
    version INTEGER PRIMARY KEY,
    base_url TEXT NOT NULL,
    timeout_seconds INTEGER NOT NULL,
    changed_by TEXT NOT NULL,
    changed_at INTEGER NOT NULL
);
