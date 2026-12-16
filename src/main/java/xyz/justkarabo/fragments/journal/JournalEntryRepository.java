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
                        EntryType entryType);

        boolean existsBySlug(String slug);

        java.util.Optional<JournalEntry> findBySlugAndStatusAndVisibilityNot(
                        String slug,
                        EntryStatus status,
                        Visibility visibility);

        

        @Query("""
                        SELECT DISTINCT e FROM JournalEntry e
                        LEFT JOIN FETCH e.tags
                        WHERE e.status = :status
                          AND e.visibility = :visibility
                          AND (
                              :query IS NULL
                              OR LOWER(COALESCE(e.title, '')) LIKE LOWER(CONCAT('%', :query, '%'))
                              OR LOWER(e.content) LIKE LOWER(CONCAT('%', :query, '%'))
                          )
                          AND (
                              :tag IS NULL OR :tag MEMBER OF e.tags
                          )
                        ORDER BY e.publishedAt DESC
                        """)
        List<JournalEntry> searchPublicEntries(
                        @Param("status") EntryStatus status,
                        @Param("visibility") Visibility visibility,
                        @Param("query") String query,
                        @Param("tag") String tag);

        @Query("""
                        SELECT DISTINCT tag
                        FROM JournalEntry e
                        JOIN e.tags tag
                        WHERE e.status = :status
                          AND e.visibility = :visibility
                        ORDER BY tag
                        """)
        List<String> findDistinctPublicTags(
                        @Param("status") EntryStatus status,
                        @Param("visibility") Visibility visibility);
}