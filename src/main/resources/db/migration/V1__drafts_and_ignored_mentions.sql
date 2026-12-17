-- Moments are stored as milliseconds since 1970 (UTC).

CREATE TABLE draft (
    id          TEXT    PRIMARY KEY,
    mention_id  TEXT    NOT NULL UNIQUE,
    text        TEXT    NOT NULL,
    written_at  INTEGER NOT NULL,
    status      TEXT    NOT NULL CHECK (status IN ('pending', 'approved', 'denied', 'expired', 'posted')),
    reviewed_by TEXT,
    reviewed_at INTEGER,
    expired_at  INTEGER,
    reply_id    TEXT,
    posted_at   INTEGER
);

CREATE INDEX draft_by_status ON draft (status, written_at);

CREATE TABLE ignored_mention (
    mention_id TEXT    PRIMARY KEY,
    author_id  TEXT    NOT NULL,
    reason     TEXT    NOT NULL,
    detail     TEXT    NOT NULL,
    ignored_at INTEGER NOT NULL
);
