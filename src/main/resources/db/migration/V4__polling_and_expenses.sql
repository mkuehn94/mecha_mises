-- Every mention that was read from X. It waits until it has a draft or is ignored.
CREATE TABLE mention (
    id            TEXT    PRIMARY KEY,
    author_id     TEXT    NOT NULL,
    text          TEXT    NOT NULL,
    language      TEXT    NOT NULL,
    parent_id     TEXT,
    parent_text   TEXT,
    addresses_bot INTEGER NOT NULL,
    failed_tries  INTEGER NOT NULL DEFAULT 0,
    received_at   INTEGER NOT NULL
);

CREATE INDEX mention_by_author ON mention (author_id);
CREATE INDEX ignored_mention_by_author ON ignored_mention (author_id, ignored_at);
CREATE INDEX draft_by_time ON draft (written_at);

-- Money spent, in billionths of a US dollar.
CREATE TABLE expense (
    id       INTEGER PRIMARY KEY,
    category TEXT    NOT NULL,
    nano_usd INTEGER NOT NULL,
    spent_at INTEGER NOT NULL
);

CREATE INDEX expense_by_time ON expense (spent_at);

-- Mentions from before this moment are not answered. An account that is already connected has not renewed its tokens
-- yet, and tokens last two hours, so the moment it was connected can be worked out.
ALTER TABLE x_connection ADD COLUMN connected_at INTEGER NOT NULL DEFAULT 0;
UPDATE x_connection SET connected_at = expires_at - 2 * 60 * 60 * 1000;
