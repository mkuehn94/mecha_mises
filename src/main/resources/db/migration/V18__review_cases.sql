CREATE TABLE case_event (
    x_account_id TEXT NOT NULL,
    mention_id TEXT NOT NULL,
    revision INTEGER NOT NULL,
    owner TEXT NOT NULL CHECK (owner IN ('MODEL','HUMAN','DENIED','DRAFT')),
    text TEXT NOT NULL,
    model TEXT,
    evidence TEXT NOT NULL,
    explanation TEXT NOT NULL,
    cost TEXT NOT NULL,
    actor TEXT NOT NULL,
    at INTEGER NOT NULL,
    PRIMARY KEY (x_account_id, mention_id, revision)
);
CREATE TABLE case_policy (
    x_account_id TEXT NOT NULL,
    reason TEXT NOT NULL,
    version INTEGER NOT NULL,
    use_model INTEGER NOT NULL,
    allow_publish INTEGER NOT NULL,
    max_cost TEXT NOT NULL,
    prompt TEXT NOT NULL,
    actor TEXT NOT NULL,
    changed_at INTEGER NOT NULL,
    PRIMARY KEY (x_account_id, reason, version)
);
CREATE VIEW active_review_case AS
SELECT i.x_account_id, i.mention_id, i.reason, i.detail, i.ignored_at,
       COALESCE(e.revision,0) AS revision, COALESCE(e.owner,'HUMAN') AS owner,
       COALESCE(e.text,'') AS text, m.text AS question, m.parent_text,
       COALESCE(m.created_at,m.received_at) AS created_at
FROM active_ignored_mention i JOIN active_mention m ON m.id=i.mention_id
LEFT JOIN case_event e ON e.x_account_id=i.x_account_id AND e.mention_id=i.mention_id
    AND e.revision=(SELECT MAX(prev.revision) FROM case_event prev
                    WHERE prev.x_account_id=i.x_account_id AND prev.mention_id=i.mention_id)
WHERE i.reason IN ('NO_SOURCE_FOUND','NO_ACCEPTABLE_REPLY')
    AND COALESCE(e.owner,'HUMAN') IN ('MODEL','HUMAN')
    AND NOT EXISTS (SELECT 1 FROM active_draft d WHERE d.mention_id=i.mention_id);
