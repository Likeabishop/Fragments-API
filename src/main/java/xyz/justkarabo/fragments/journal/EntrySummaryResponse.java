package xyz.justkarabo.fragments.journal;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Public and author list row: excludes full entry content. */
public record EntrySummaryResponse(
        UUID id,
        String title,
        String slug,
        String excerpt,
        EntryType entryType,
        ExpressionFormat expressionFormat,
        Visibility visibility,
        EntryStatus status,
        Instant createdAt,
        Instant updatedAt,
        Instant publishedAt,
        long version,
        List<String> tags) {

    static EntrySummaryResponse from(JournalEntry e) {
        return new EntrySummaryResponse(
                e.getId(),
                e.getTitle(),
                e.getSlug(),
                e.getExcerpt(),
                e.getEntryType(),
                e.getExpressionFormat(),
                e.getVisibility(),
                e.getStatus(),
                e.getCreatedAt(),
                e.getUpdatedAt(),
                e.getPublishedAt(),
                e.getVersion(),
                List.copyOf(e.getTags()));
    }
}