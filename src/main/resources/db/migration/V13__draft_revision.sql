ALTER TABLE draft ADD COLUMN version INTEGER NOT NULL DEFAULT 0;
CREATE TABLE draft_revision (
    draft_id TEXT NOT NULL REFERENCES draft(id) ON DELETE CASCADE,
    version INTEGER NOT NULL,
    previous_text TEXT NOT NULL,
    edited_by TEXT NOT NULL,
    edited_at INTEGER NOT NULL,
    PRIMARY KEY (draft_id,version)
);

-- Claim a publication request before contacting X. An uncertain outcome stays claimed across restarts.
CREATE TABLE publication_request (
    request_id TEXT PRIMARY KEY,
    draft_id TEXT NOT NULL REFERENCES draft(id) ON DELETE CASCADE,
    version INTEGER NOT NULL,
    operator TEXT NOT NULL,
    retry INTEGER NOT NULL
);
