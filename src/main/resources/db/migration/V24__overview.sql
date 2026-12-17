CREATE TABLE overview_setting (
    x_account_id TEXT NOT NULL,
    version INTEGER NOT NULL,
    refresh_seconds INTEGER NOT NULL CHECK(refresh_seconds BETWEEN 2 AND 300),
    page_size INTEGER NOT NULL CHECK(page_size BETWEEN 1 AND 200),
    retention_days INTEGER NOT NULL CHECK(retention_days BETWEEN 0 AND 3650),
    changed_by TEXT NOT NULL,
    changed_at INTEGER NOT NULL,
    PRIMARY KEY (x_account_id, version)
);
CREATE VIEW active_overview_setting AS
SELECT b.account_id, coalesce(s.version,0) AS version, coalesce(s.refresh_seconds,10) AS refresh_seconds,
       coalesce(s.page_size,50) AS page_size, coalesce(s.retention_days,0) AS retention_days
FROM current_bot b LEFT JOIN overview_setting s ON s.x_account_id=b.account_id
ORDER BY s.version DESC LIMIT 1;
CREATE INDEX steps_by_poll ON processing_step(poll_id);
