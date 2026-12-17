ALTER TABLE reply_check ADD COLUMN page_size INTEGER NOT NULL DEFAULT 100;

CREATE TABLE reply_check_policy (
    x_account_id TEXT NOT NULL,
    version INTEGER NOT NULL,
    enabled INTEGER NOT NULL,
    initial_delay_seconds INTEGER NOT NULL,
    interval_seconds INTEGER NOT NULL,
    max_attempts INTEGER NOT NULL,
    page_size INTEGER NOT NULL,
    changed_by TEXT NOT NULL,
    changed_at INTEGER NOT NULL,
    PRIMARY KEY (x_account_id,version)
);

CREATE TABLE reply_check_state (
    draft_id TEXT PRIMARY KEY REFERENCES draft(id) ON DELETE CASCADE,
    started_at INTEGER NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_check INTEGER,
    status TEXT NOT NULL DEFAULT 'WAITING'
);
INSERT INTO reply_check_state (draft_id,started_at)
SELECT id,reviewed_at FROM draft WHERE status='approved';

-- A separate explicit retry has its own delay and retry limit.
CREATE TRIGGER schedule_reply_check AFTER INSERT ON publication_request BEGIN
    INSERT OR REPLACE INTO reply_check_state(draft_id,started_at)
    VALUES (NEW.draft_id,CAST(unixepoch('subsec')*1000 AS INTEGER));
END;
