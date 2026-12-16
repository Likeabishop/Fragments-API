package xyz.justkarabo.fragments.journal;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JournalEntryRepository extends JpaRepository<JournalEntry, UUID> {

    List<JournalEntry> findAllByOrderByUpdatedAtDesc();

    List<JournalEntry> findAllByStatusOrderByUpdatedAtDesc(EntryStatus status);

    List<JournalEntry> findAllByEntryTypeOrderByUpdatedAtDesc(EntryType entryType);

    List<JournalEntry> findAllByStatusAndEntryTypeOrderByUpdatedAtDesc(
            EntryStatus status,
            EntryType entryType
    );

    boolean existsBySlug(String slug);

    java.util.Optional<JournalEntry> findBySlugAndStatusAndVisibilityNot(
            String slug,
            EntryStatus status,
            Visibility visibility
    );

    List<JournalEntry> findAllByStatusAndVisibilityOrderByPublishedAtDesc(
            EntryStatus status,
            Visibility visibility
    );

    @Query("""
            SELECT e FROM JournalEntry e
            WHERE e.status = :status
              AND e.visibility = :visibility
              AND (
                  LOWER(COALESCE(e.title, '')) LIKE LOWER(CONCAT('%', :query, '%'))
                  OR LOWER(e.content) LIKE LOWER(CONCAT('%', :query, '%'))
              )
            ORDER BY e.publishedAt DESC
            """)
    List<JournalEntry> searchPublicEntries(
            @Param("status") EntryStatus status,
            @Param("visibility") Visibility visibility,
            @Param("query") String query
    );
}