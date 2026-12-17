-- Every change to the instructions for writing replies. The newest one for a name counts. Without any, the
-- configuration decides.
CREATE TABLE reply_prompt_change (
    id         INTEGER PRIMARY KEY,
    name       TEXT    NOT NULL,
    text       TEXT    NOT NULL,
    changed_by TEXT    NOT NULL,
    changed_at INTEGER NOT NULL
);
