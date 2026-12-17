CREATE TABLE alert_settings (
    id INTEGER PRIMARY KEY CHECK(id=1),
    revision INTEGER NOT NULL,
    chat TEXT NOT NULL,
    encrypted_token TEXT,
    warning INTEGER NOT NULL,
    backlog INTEGER NOT NULL,
    stale_minutes INTEGER NOT NULL,
    routes TEXT NOT NULL,
    changed_by TEXT NOT NULL
);
INSERT INTO alert_settings VALUES (1,0,'',NULL,80,30,15,'','');

CREATE TABLE incident (
    id INTEGER PRIMARY KEY,
    account TEXT NOT NULL,
    code TEXT NOT NULL,
    detail TEXT NOT NULL,
    opened INTEGER NOT NULL,
    acknowledged INTEGER,
    closed INTEGER,
    delivered INTEGER
);
CREATE UNIQUE INDEX one_active_incident ON incident(account,code) WHERE closed IS NULL;
CREATE INDEX incident_history ON incident(account,closed DESC);
