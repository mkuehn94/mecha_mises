CREATE TABLE admin_theme (
    username TEXT PRIMARY KEY,
    theme TEXT NOT NULL CHECK(theme IN ('system', 'day', 'night'))
);
