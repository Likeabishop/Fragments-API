-- Fragments M3.4: journal media metadata.
-- Binary files are stored in Cloudinary; this table stores their metadata.

CREATE TABLE journal_media (
    id                UUID                     NOT NULL PRIMARY KEY,
    entry_id          UUID                     NOT NULL,
    kind              VARCHAR(20)              NOT NULL,
    public_id         VARCHAR(255)              NOT NULL,
    resource_type     VARCHAR(20)              NOT NULL,
    url               VARCHAR(2048)             NOT NULL,
    format            VARCHAR(20),
    file_size_bytes   BIGINT                   NOT NULL,
    alt               VARCHAR(500),
    caption           VARCHAR(500),
    duration_seconds  NUMERIC(10, 3),
    is_featured       BOOLEAN                  NOT NULL DEFAULT FALSE,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,

    CONSTRAINT fk_journal_media_entry
        FOREIGN KEY (entry_id)
        REFERENCES journal_entries (id)
        ON DELETE CASCADE,

    CONSTRAINT ck_journal_media_kind
        CHECK (kind IN ('IMAGE', 'AUDIO')),

    CONSTRAINT ck_journal_media_resource_type
        CHECK (resource_type IN ('image', 'video')),

    CONSTRAINT ck_journal_media_file_size
        CHECK (file_size_bytes > 0),

    CONSTRAINT ck_journal_media_duration
        CHECK (duration_seconds IS NULL OR duration_seconds >= 0),

    CONSTRAINT uq_journal_media_cloudinary_asset
        UNIQUE (public_id, resource_type)
);

CREATE INDEX idx_journal_media_entry
    ON journal_media (entry_id, created_at);
