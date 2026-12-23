package xyz.justkarabo.fragments.journal;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EntryResponse(
        UUID id,
        String title,
        String slug,
        String content,
        String excerpt,
        EntryType entryType,
        ExpressionFormat expressionFormat,
        Visibility visibility,
        EntryStatus status,
        Instant createdAt,
        Instant updatedAt,
        Instant publishedAt,
        List<String> tags,
        List<JournalMediaResponse> media,
        long version) {

    static EntryResponse from(JournalEntry entry) {
        return from(entry, List.of());
    }

    static EntryResponse from(
            JournalEntry entry,
            List<JournalMediaResponse> media) {

        return new EntryResponse(
                entry.getId(),
                entry.getTitle(),
                entry.getSlug(),
                entry.getContent(),
                entry.getExcerpt(),
                entry.getEntryType(),
                entry.getExpressionFormat(),
                entry.getVisibility(),
                entry.getStatus(),
                entry.getCreatedAt(),
                entry.getUpdatedAt(),
                entry.getPublishedAt(),
                List.copyOf(entry.getTags()),
                List.copyOf(media),
                entry.getVersion()
        );
    }
}