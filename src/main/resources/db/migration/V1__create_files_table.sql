CREATE TABLE files
(
    id            UUID PRIMARY KEY,
    original_name VARCHAR(255)             NOT NULL,
    stored_name   VARCHAR(255)             NOT NULL UNIQUE,
    size          BIGINT                   NOT NULL,
    content_type  VARCHAR(255)             NOT NULL,
    extension     VARCHAR(255)             NOT NULL,
    upload_time   TIMESTAMP WITH TIME ZONE NOT NULL
);
