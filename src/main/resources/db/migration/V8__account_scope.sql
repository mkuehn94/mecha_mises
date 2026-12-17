-- A current connection cannot establish the owner of historical rows after account switches.
-- Keep unverified history offline until an operator establishes ownership.
CREATE VIEW current_bot AS SELECT COALESCE((SELECT account_id FROM x_connection WHERE id=1), '') AS account_id;

CREATE TABLE poll_run (
    id INTEGER PRIMARY KEY,
    x_account_id TEXT NOT NULL,
    started_at INTEGER NOT NULL,
    finished_at INTEGER,
    pages INTEGER NOT NULL DEFAULT 0,
    fetched INTEGER NOT NULL DEFAULT 0,
    inserted INTEGER NOT NULL DEFAULT 0,
    error TEXT
);
CREATE TABLE processing_step (
    id INTEGER PRIMARY KEY,
    x_account_id TEXT NOT NULL,
    mention_id TEXT NOT NULL,
    poll_id INTEGER REFERENCES poll_run(id),
    name TEXT NOT NULL,
    started_at INTEGER NOT NULL,
    finished_at INTEGER,
    status TEXT NOT NULL CHECK(status IN ('running','done','failed','skipped')),
    detail TEXT,
    attempt INTEGER NOT NULL
);
CREATE INDEX step_by_mention ON processing_step(x_account_id, mention_id, started_at);
CREATE INDEX poll_by_account ON poll_run(x_account_id, started_at);
CREATE TABLE polling_state (
    x_account_id TEXT PRIMARY KEY,
    since_id TEXT,
    high_watermark TEXT,
    next_token TEXT,
    started_at INTEGER,
    poll_id INTEGER REFERENCES poll_run(id)
);

CREATE TABLE scoped_mention (
    x_account_id TEXT NOT NULL,
    id TEXT NOT NULL,
    author_id TEXT NOT NULL,
    text TEXT NOT NULL,
    language TEXT NOT NULL,
    parent_id TEXT,
    parent_text TEXT,
    addresses_bot INTEGER NOT NULL,
    failed_tries INTEGER NOT NULL DEFAULT 0,
    received_at INTEGER NOT NULL,
    created_at INTEGER,
    poll_id INTEGER REFERENCES poll_run(id),
    PRIMARY KEY (x_account_id, id)
);
CREATE TABLE scoped_draft (
    x_account_id TEXT NOT NULL,
    id TEXT PRIMARY KEY,
    mention_id TEXT NOT NULL,
    text TEXT NOT NULL,
    written_at INTEGER NOT NULL,
    status TEXT NOT NULL CHECK(status IN ('pending','approved','denied','expired','posted')),
    reviewed_by TEXT,
    reviewed_at INTEGER,
    expired_at INTEGER,
    reply_id TEXT,
    posted_at INTEGER,
    UNIQUE (x_account_id, mention_id)
);
CREATE TABLE scoped_ignored (
    x_account_id TEXT NOT NULL,
    mention_id TEXT NOT NULL,
    author_id TEXT NOT NULL,
    reason TEXT NOT NULL,
    detail TEXT NOT NULL,
    ignored_at INTEGER NOT NULL,
    PRIMARY KEY (x_account_id, mention_id)
);

INSERT INTO scoped_mention SELECT 'unassigned', mention.*, NULL, NULL FROM mention;
INSERT INTO scoped_draft SELECT 'unassigned', draft.* FROM draft;
INSERT INTO scoped_ignored SELECT 'unassigned', ignored_mention.* FROM ignored_mention;
-- Only mentions received during the current connection have a known owner.
UPDATE scoped_mention
SET x_account_id=(SELECT account_id FROM current_bot)
WHERE received_at >= (SELECT connected_at FROM x_connection WHERE connected_at > 0);
UPDATE scoped_draft SET x_account_id=(SELECT account_id FROM current_bot)
WHERE mention_id IN (SELECT id FROM scoped_mention WHERE x_account_id <> 'unassigned');
UPDATE scoped_ignored SET x_account_id=(SELECT account_id FROM current_bot)
WHERE mention_id IN (SELECT id FROM scoped_mention WHERE x_account_id <> 'unassigned');
CREATE TEMP TABLE saved_sources AS SELECT * FROM draft_source;
DROP TABLE draft_source;
DROP TABLE draft;
DROP TABLE ignored_mention;
DROP TABLE mention;
ALTER TABLE scoped_mention RENAME TO mention;
ALTER TABLE scoped_draft RENAME TO draft;
ALTER TABLE scoped_ignored RENAME TO ignored_mention;
CREATE TABLE draft_source (
    draft_id TEXT NOT NULL REFERENCES draft(id) ON DELETE CASCADE,
    position INTEGER NOT NULL,
    title TEXT NOT NULL,
    passage TEXT NOT NULL,
    PRIMARY KEY(draft_id, position)
);
INSERT INTO draft_source SELECT * FROM saved_sources;
DROP TABLE saved_sources;
ALTER TABLE expense ADD COLUMN x_account_id TEXT;
CREATE INDEX draft_by_status ON draft(x_account_id, status, written_at);
CREATE INDEX draft_by_time ON draft(x_account_id, written_at);
CREATE INDEX mention_by_author ON mention(x_account_id, author_id);
CREATE INDEX mention_by_poll ON mention(poll_id);
CREATE INDEX ignored_by_author ON ignored_mention(x_account_id, author_id, ignored_at);
CREATE VIEW active_mention AS SELECT * FROM mention WHERE x_account_id=(SELECT account_id FROM current_bot);
CREATE VIEW active_draft AS SELECT * FROM draft WHERE x_account_id=(SELECT account_id FROM current_bot);
CREATE VIEW active_ignored_mention AS SELECT * FROM ignored_mention WHERE x_account_id=(SELECT account_id FROM current_bot);
CREATE VIEW active_poll_run AS SELECT * FROM poll_run WHERE x_account_id=(SELECT account_id FROM current_bot);
CREATE VIEW active_processing_step AS SELECT * FROM processing_step WHERE x_account_id=(SELECT account_id FROM current_bot);
