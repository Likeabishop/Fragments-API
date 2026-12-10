package xyz.justkarabo.fragments.journal;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Full entry. Field names match the frontend's JournalEntry type. */
public record EntryResponse(
        UUID id,
        String title,
        String slug,
        String content,
        String excerpt,
        EntryType entryType,
        Visibility visibility,
        EntryStatus status,
        Instant createdAt,
        Instant updatedAt,
        Instant publishedAt,
        List<String> tags,
        /** Always empty until media support (M4). */
        List<Object> media,
        long version) {

    static EntryResponse from(JournalEntry e) {
        return new EntryResponse(
                e.getId(), e.getTitle(), e.getSlug(), e.getContent(), e.getExcerpt(), e.getEntryType(),
                e.getVisibility(), e.getStatus(), e.getCreatedAt(), e.getUpdatedAt(), e.getPublishedAt(),
                List.copyOf(e.getTags()), List.of(), e.getVersion());
    }
}
