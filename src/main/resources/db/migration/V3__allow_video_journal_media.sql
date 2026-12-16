ALTER TABLE journal_media
    DROP CONSTRAINT ck_journal_media_kind;

ALTER TABLE journal_media
    ADD CONSTRAINT ck_journal_media_kind
    CHECK (kind IN ('IMAGE', 'VIDEO', 'AUDIO'));