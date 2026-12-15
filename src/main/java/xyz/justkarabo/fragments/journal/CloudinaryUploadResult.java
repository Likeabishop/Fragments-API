package xyz.justkarabo.fragments.journal;

import java.math.BigDecimal;

public record CloudinaryUploadResult(
        String publicId,
        String resourceType,
        String url,
        String format,
        long fileSizeBytes,
        BigDecimal durationSeconds) {
}
