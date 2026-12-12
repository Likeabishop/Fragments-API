package xyz.justkarabo.fragments.journal;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Four derived queries instead of one nullable-parameter query: null enum parameters are a known
 * source of type-inference errors on PostgreSQL.
 */
public interface JournalEntryRepository extends JpaRepository<JournalEntry, UUID> {

    List<JournalEntry> findAllByOrderByUpdatedAtDesc();

    List<JournalEntry> findAllByStatusOrderByUpdatedAtDesc(EntryStatus status);

    List<JournalEntry> findAllByEntryTypeOrderByUpdatedAtDesc(EntryType entryType);

    List<JournalEntry> findAllByStatusAndEntryTypeOrderByUpdatedAtDesc(EntryStatus status, EntryType entryType);

    boolean existsBySlug(String slug);

    java.util.Optional<JournalEntry> findBySlugAndStatusAndVisibilityNot(
            String slug,
            EntryStatus status,
            Visibility visibility
    );

    java.util.List<JournalEntry> findAllByStatusAndVisibilityOrderByPublishedAtDesc(
            EntryStatus status,
            Visibility visibility
    );

    
}
