ALTER TABLE wiki_server RENAME TO old_wiki_server;
CREATE TABLE wiki_server (
    language TEXT NOT NULL CHECK(language IN ('DE','EN')),
    protocol TEXT NOT NULL CHECK(protocol IN ('MCP','REST')),
    version INTEGER NOT NULL,
    enabled INTEGER NOT NULL,
    endpoint TEXT NOT NULL,
    timeout_seconds INTEGER NOT NULL,
    max_hits INTEGER NOT NULL,
    max_passages INTEGER NOT NULL,
    ignored_headings TEXT NOT NULL,
    encrypted_key TEXT,
    changed_by TEXT NOT NULL,
    changed_at INTEGER NOT NULL,
    PRIMARY KEY (language,protocol)
);
INSERT INTO wiki_server
SELECT language,'MCP',version,enabled,endpoint,timeout_seconds,max_hits,max_passages,
       ignored_headings,encrypted_key,changed_by,changed_at FROM old_wiki_server;
DROP TABLE old_wiki_server;
ALTER TABLE wiki_call ADD COLUMN protocol TEXT NOT NULL DEFAULT 'MCP' CHECK(protocol IN ('MCP','REST'));
