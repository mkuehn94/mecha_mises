-- Every change to a setting. The newest one for a name counts. Without any, the configuration decides.
CREATE TABLE answering_setting_change (
    id         INTEGER PRIMARY KEY,
    name       TEXT    NOT NULL,
    value      INTEGER NOT NULL,
    changed_by TEXT    NOT NULL,
    changed_at INTEGER NOT NULL
);
