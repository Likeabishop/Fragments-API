package xyz.justkarabo.fragments.journal;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JournalMediaRepository extends JpaRepository<JournalMedia, UUID> {

    List<JournalMedia> findAllByEntryIdOrderByCreatedAtAsc(UUID entryId);

    List<JournalMedia> findAllByEntryIdAndKindOrderByCreatedAtAsc(
            UUID entryId,
            MediaKind kind
    );
}
