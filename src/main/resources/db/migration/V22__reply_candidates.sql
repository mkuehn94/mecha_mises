-- A candidate only becomes evidence after the final page. Persist it alongside the cursor.
ALTER TABLE reply_check ADD COLUMN candidate_id TEXT;
ALTER TABLE reply_check ADD COLUMN candidate_time TEXT;
