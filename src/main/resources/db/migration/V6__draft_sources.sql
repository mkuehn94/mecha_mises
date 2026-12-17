-- The passages a draft is based on, in the order the model got them.
CREATE TABLE draft_source (
    draft_id TEXT    NOT NULL REFERENCES draft (id) ON DELETE CASCADE,
    position INTEGER NOT NULL,
    title    TEXT    NOT NULL,
    passage  TEXT    NOT NULL,
    PRIMARY KEY (draft_id, position)
);
