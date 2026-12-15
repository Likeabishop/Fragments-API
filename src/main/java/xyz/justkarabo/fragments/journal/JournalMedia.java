package xyz.justkarabo.fragments.journal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "journal_media")
public class JournalMedia {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "entry_id", nullable = false)
    private JournalEntry entry;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MediaKind kind;

    @Column(name = "public_id", nullable = false, length = 255)
    private String publicId;

    @Column(name = "resource_type", nullable = false, length = 20)
    private String resourceType;

    @Column(nullable = false, length = 2048)
    private String url;

    @Column(length = 20)
    private String format;

    @Column(name = "file_size_bytes", nullable = false)
    private long fileSizeBytes;

    @Column(length = 500)
    private String alt;

    @Column(length = 500)
    private String caption;

    @Column(name = "duration_seconds", precision = 10, scale = 3)
    private BigDecimal durationSeconds;

    @Column(name = "is_featured", nullable = false)
    private boolean featured;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected JournalMedia() {}

    public static JournalMedia create(
            JournalEntry entry,
            MediaKind kind,
            String publicId,
            String resourceType,
            String url,
            String format,
            long fileSizeBytes,
            BigDecimal durationSeconds,
            String alt,
            String caption,
            Instant createdAt) {

        JournalMedia media = new JournalMedia();
        media.id = UUID.randomUUID();
        media.entry = entry;
        media.kind = kind;
        media.publicId = publicId;
        media.resourceType = resourceType;
        media.url = url;
        media.format = format;
        media.fileSizeBytes = fileSizeBytes;
        media.durationSeconds = durationSeconds;
        media.alt = alt;
        media.caption = caption;
        media.createdAt = createdAt;
        media.featured = false;

        return media;
    }

    public UUID getId() { return id; }
    public JournalEntry getEntry() { return entry; }
    public MediaKind getKind() { return kind; }
    public String getPublicId() { return publicId; }
    public String getResourceType() { return resourceType; }
    public String getUrl() { return url; }
    public String getFormat() { return format; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public String getAlt() { return alt; }
    public String getCaption() { return caption; }
    public BigDecimal getDurationSeconds() { return durationSeconds; }
    public boolean isFeatured() { return featured; }
    public Instant getCreatedAt() { return createdAt; }
}
