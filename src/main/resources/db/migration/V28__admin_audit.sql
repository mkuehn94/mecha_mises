CREATE TABLE admin_action (
    id INTEGER PRIMARY KEY,
    started_at INTEGER NOT NULL,
    actor TEXT NOT NULL,
    method TEXT NOT NULL,
    route TEXT NOT NULL,
    http_status INTEGER
);
