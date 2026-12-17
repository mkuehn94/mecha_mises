CREATE TABLE wiki_server (
    language TEXT PRIMARY KEY CHECK(language IN ('DE','EN')),
    version INTEGER NOT NULL,
    enabled INTEGER NOT NULL,
    endpoint TEXT NOT NULL,
    timeout_seconds INTEGER NOT NULL,
    max_hits INTEGER NOT NULL,
    max_passages INTEGER NOT NULL,
    ignored_headings TEXT NOT NULL,
    encrypted_key TEXT,
    changed_by TEXT NOT NULL,
    changed_at INTEGER NOT NULL
);

CREATE TABLE wiki_call (
    id INTEGER PRIMARY KEY,
    x_account_id TEXT NOT NULL,
    mention_id TEXT,
    test INTEGER NOT NULL,
    language TEXT NOT NULL,
    endpoint TEXT NOT NULL,
    tool TEXT NOT NULL,
    argument TEXT NOT NULL,
    max_hits INTEGER,
    started_at INTEGER NOT NULL,
    duration_ms INTEGER,
    status TEXT NOT NULL,
    hit_count INTEGER,
    result TEXT
);
CREATE INDEX wiki_calls_by_account ON wiki_call(x_account_id, started_at);
CREATE INDEX wiki_calls_by_mention ON wiki_call(x_account_id, mention_id);
