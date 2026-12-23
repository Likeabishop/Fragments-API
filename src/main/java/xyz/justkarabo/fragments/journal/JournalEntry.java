package xyz.justkarabo.fragments.journal;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "journal_entries")
public class JournalEntry {

    @Id
    private UUID id;

    @Column(length = 200)
    private String title;

    /** Assigned when an entry is first published (M3). */
    @Column(length = 120)
    private String slug;

    /** Markdown source. */
    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Column(nullable = false, length = 300)
    private String excerpt;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 20)
    private EntryType entryType;

    @Enumerated(EnumType.STRING)
    @Column(name = "expression_format", nullable = false, length = 20)
    private ExpressionFormat expressionFormat;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Visibility visibility;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EntryStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @ElementCollection
    @CollectionTable(name = "journal_entry_tags", joinColumns = @JoinColumn(name = "entry_id"))
    @OrderColumn(name = "position")
    @Column(name = "tag", nullable = false, length = 40)
    private List<String> tags = new ArrayList<>();

    /** Null until first persisted; the wrapper type lets Spring Data recognise a new entity. */
    @Version
    private Long version;

    protected JournalEntry() {}

    public static JournalEntry newDraft(Instant now) {
        JournalEntry entry = new JournalEntry();
        entry.id = UUID.randomUUID();
        entry.status = EntryStatus.DRAFT;
        entry.createdAt = now;
        entry.updatedAt = now;
        entry.title = null;
        entry.content = "";
        entry.excerpt = "";
        entry.entryType = EntryType.REFLECTION;
        entry.expressionFormat = ExpressionFormat.WRITTEN;
        entry.visibility = Visibility.PRIVATE;
        return entry;
    }

    /**
     * Applies an author edit. Returns false (and leaves everything, including updatedAt, untouched)
     * when nothing actually changed, so repeated autosaves do not churn versions.
     */
    public boolean applyEdit(
            String title,
            String content,
            String excerpt,
            EntryType entryType,
            ExpressionFormat expressionFormat,
            Visibility visibility,
            List<String> newTags,
            Instant now) {
        boolean unchanged = Objects.equals(this.title, title)
                && this.content.equals(content)
                && this.entryType == entryType
                && this.expressionFormat == expressionFormat
                && this.visibility == visibility
                && this.tags.equals(newTags);
        if (unchanged) {
            return false;
        }
        this.title = title;
        this.content = content;
        this.excerpt = excerpt;
        this.entryType = entryType;
        this.expressionFormat = expressionFormat;
        this.visibility = visibility;
        this.tags.clear();
        this.tags.addAll(newTags);
        this.updatedAt = now;
        return true;
    }


public void publish(String slug, Instant now) {
    if (status == EntryStatus.PUBLISHED) {
        throw new IllegalStateException("Entry is already published.");
    }

    if (this.slug == null) {
        this.slug = slug;
    }

    this.status = EntryStatus.PUBLISHED;
    this.publishedAt = now;
    this.updatedAt = now;
}

public void unpublish(Instant now) {
    if (status != EntryStatus.PUBLISHED) {
        throw new IllegalStateException("Entry is not published.");
    }

    this.status = EntryStatus.DRAFT;
    this.publishedAt = null;
    this.updatedAt = now;
}


    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public String getSlug() { return slug; }
    public String getContent() { return content; }
    public String getExcerpt() { return excerpt; }
    public EntryType getEntryType() { return entryType; }
    public ExpressionFormat getExpressionFormat() { return expressionFormat; }
    public Visibility getVisibility() { return visibility; }
    public EntryStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public List<String> getTags() { return tags; }
    public Long getVersion() { return version; }
}
