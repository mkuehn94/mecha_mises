CREATE TABLE reply_check (
  x_account_id TEXT NOT NULL,
  mention_id TEXT NOT NULL,
  next_token TEXT NOT NULL,
  PRIMARY KEY(x_account_id,mention_id)
);
