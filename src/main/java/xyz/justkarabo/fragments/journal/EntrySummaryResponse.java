package xyz.justkarabo.fragments.journal;

import java.time.Instant;
import java.util.UUID;

/** List row: no content or tags, so listing never loads entry bodies. */
public record EntrySummaryResponse(
        UUID id,
        String title,
        String slug,
        String excerpt,
        EntryType entryType,
        Visibility visibility,
        EntryStatus status,
        Instant createdAt,
        Instant updatedAt,
        Instant publishedAt,
        long version) {

    static EntrySummaryResponse from(JournalEntry e) {
        return new EntrySummaryResponse(
                e.getId(), e.getTitle(), e.getSlug(), e.getExcerpt(), e.getEntryType(), e.getVisibility(),
                e.getStatus(), e.getCreatedAt(), e.getUpdatedAt(), e.getPublishedAt(), e.getVersion());
    }
}
