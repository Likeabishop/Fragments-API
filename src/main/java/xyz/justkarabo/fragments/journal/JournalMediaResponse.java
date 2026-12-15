package xyz.justkarabo.fragments.journal;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record JournalMediaResponse(
        UUID id,
        MediaKind kind,
        String url,
        String format,
        long fileSizeBytes,
        String alt,
        String caption,
        BigDecimal durationSeconds,
        boolean featured,
        Instant createdAt
) {

    public static JournalMediaResponse from(JournalMedia media) {
        return new JournalMediaResponse(
                media.getId(),
                media.getKind(),
                media.getUrl(),
                media.getFormat(),
                media.getFileSizeBytes(),
                media.getAlt(),
                media.getCaption(),
                media.getDurationSeconds(),
                media.isFeatured(),
                media.getCreatedAt()
        );
    }
}
