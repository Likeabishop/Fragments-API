-- Fragments M2: journal entries. Portable SQL (PostgreSQL in production, H2 in tests).
CREATE TABLE journal_entries (
    id            UUID                     NOT NULL PRIMARY KEY,
    title         VARCHAR(200),
    slug          VARCHAR(120),
    content       TEXT                     NOT NULL,
    excerpt       VARCHAR(300)             NOT NULL,
    entry_type    VARCHAR(20)              NOT NULL,
    visibility    VARCHAR(20)              NOT NULL,
    status        VARCHAR(20)              NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at  TIMESTAMP WITH TIME ZONE,
    version       BIGINT                   NOT NULL DEFAULT 0,
    CONSTRAINT uq_journal_entries_slug UNIQUE (slug),
    CONSTRAINT ck_journal_entries_type CHECK (entry_type IN ('REFLECTION', 'OBSERVATION', 'IDEA', 'EXPERIENCE', 'ESSAY')),
    CONSTRAINT ck_journal_entries_visibility CHECK (visibility IN ('PRIVATE', 'UNLISTED', 'PUBLIC')),
    CONSTRAINT ck_journal_entries_status CHECK (status IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT ck_journal_entries_published CHECK (
        (status = 'DRAFT' AND published_at IS NULL) OR (status = 'PUBLISHED' AND published_at IS NOT NULL)
    )
);

CREATE INDEX idx_journal_entries_updated_at ON journal_entries (updated_at);

CREATE TABLE journal_entry_tags (
    entry_id  UUID        NOT NULL,
    position  INT         NOT NULL,
    tag       VARCHAR(40) NOT NULL,
    PRIMARY KEY (entry_id, position),
    CONSTRAINT fk_journal_entry_tags_entry FOREIGN KEY (entry_id) REFERENCES journal_entries (id) ON DELETE CASCADE
);
