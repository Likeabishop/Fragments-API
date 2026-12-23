package xyz.justkarabo.fragments.journal;

import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import xyz.justkarabo.fragments.error.ApiException;

@Service
public class JournalEntryService {

    private final JournalEntryRepository repository;
    private final JournalMediaRepository mediaRepository;
    private final Clock clock;

    public JournalEntryService(
            JournalEntryRepository repository,
            JournalMediaRepository mediaRepository,
            Clock clock) {
        this.repository = repository;
        this.mediaRepository = mediaRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<EntrySummaryResponse> list(EntryStatus status, EntryType type) {
        List<JournalEntry> entries;

        if (status != null && type != null) {
            entries = repository.findAllByStatusAndEntryTypeOrderByUpdatedAtDesc(status, type);
        } else if (status != null) {
            entries = repository.findAllByStatusOrderByUpdatedAtDesc(status);
        } else if (type != null) {
            entries = repository.findAllByEntryTypeOrderByUpdatedAtDesc(type);
        } else {
            entries = repository.findAllByOrderByUpdatedAtDesc();
        }

        return entries.stream().map(EntrySummaryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public EntryResponse get(UUID id) {
        JournalEntry entry = find(id);
        return EntryResponse.from(entry, findMedia(entry.getId()));
    }

    @Transactional
    public EntryResponse create(EntryRequest request) {
        JournalEntry entry = JournalEntry.newDraft(clock.instant());
        apply(entry, request);
        return EntryResponse.from(repository.saveAndFlush(entry));
    }

    @Transactional
    public EntryResponse update(UUID id, EntryRequest request) {
        if (request.version() == null) {
            throw ApiException.badRequest("version is required when updating an entry.");
        }

        JournalEntry entry = find(id);

        if (!request.version().equals(entry.getVersion())) {
            throw ApiException.conflict(
                    "This entry was changed elsewhere. Reload it before saving again.");
        }

        return EntryResponse.from(
                apply(entry, request) ? repository.saveAndFlush(entry) : entry);
    }

    private boolean apply(JournalEntry entry, EntryRequest request) {
        String content = request.content();

        return entry.applyEdit(
                normaliseTitle(request.title()),
                content,
                ExcerptGenerator.from(content),
                request.entryType(),
                request.expressionFormat() == null ? ExpressionFormat.WRITTEN : request.expressionFormat(),
                request.visibility(),
                normaliseTags(request.tags()),
                clock.instant());
    }

    private JournalEntry find(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Entry not found."));
    }

    private List<JournalMediaResponse> findMedia(UUID entryId) {
        return mediaRepository.findAllByEntryIdOrderByCreatedAtAsc(entryId)
                .stream()
                .map(JournalMediaResponse::from)
                .toList();
    }

    static String normaliseTitle(String title) {
        if (title == null) {
            return null;
        }

        String trimmed = title.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** Trim, lower-case, drop blanks and duplicates, keep the author's order. */
    static List<String> normaliseTags(List<String> tags) {
        if (tags == null) {
            return List.of();
        }

        LinkedHashSet<String> unique = new LinkedHashSet<>();

        for (String tag : tags) {
            String normalised = tag.strip().toLowerCase(Locale.ROOT);

            if (!normalised.isEmpty()) {
                unique.add(normalised);
            }
        }

        return List.copyOf(unique);
    }

    @Transactional
    public EntryResponse publish(UUID id, Long version) {
        JournalEntry entry = find(id);

        verifyVersion(entry, version);

        if (entry.getStatus() == EntryStatus.PUBLISHED) {
            throw ApiException.conflict("This entry is already published.");
        }

        if (entry.getTitle() == null || entry.getTitle().isBlank()) {
            throw ApiException.badRequest("A title is required before publishing.");
        }

        boolean hasVideo = !findMedia(entry.getId()).stream()
                .filter(media -> media.kind() == MediaKind.VIDEO)
                .toList().isEmpty();
        if ((entry.getContent() == null || entry.getContent().isBlank()) && !hasVideo) {
            throw ApiException.badRequest("Add written content or a video before publishing.");
        }

        String slug = entry.getSlug();

        if (slug == null) {
            slug = createUniqueSlug(entry.getTitle());
        }

        entry.publish(slug, clock.instant());

        return EntryResponse.from(repository.saveAndFlush(entry));
    }

    @Transactional
    public EntryResponse unpublish(UUID id, Long version) {
        JournalEntry entry = find(id);

        verifyVersion(entry, version);

        if (entry.getStatus() != EntryStatus.PUBLISHED) {
            throw ApiException.conflict("This entry is not published.");
        }

        entry.unpublish(clock.instant());

        return EntryResponse.from(repository.saveAndFlush(entry));
    }

    private void verifyVersion(JournalEntry entry, Long version) {
        if (version == null) {
            throw ApiException.badRequest("version is required.");
        }

        if (!version.equals(entry.getVersion())) {
            throw ApiException.conflict(
                    "This entry was changed elsewhere. Reload it before continuing.");
        }
    }

    private String createUniqueSlug(String title) {
        String baseSlug = SlugGenerator.generate(title);
        String candidate = baseSlug;
        int suffix = 2;

        while (repository.existsBySlug(candidate)) {
            String ending = "-" + suffix++;
            int maxBaseLength = 120 - ending.length();

            candidate = baseSlug.substring(
                    0, Math.min(baseSlug.length(), maxBaseLength)
            ) + ending;
        }

        return candidate;
    }

    @Transactional(readOnly = true)
public List<EntrySummaryResponse> listPublic() {
    return listPublic(null, null);
}

@Transactional(readOnly = true)
public List<EntrySummaryResponse> listPublic(String query) {
    return listPublic(query, null);
}

@Transactional(readOnly = true)
public List<EntrySummaryResponse> listPublic(String query, String tag) {
    String normalisedQuery = query == null || query.isBlank()
            ? null
            : query.strip();

    String normalisedTag = tag == null || tag.isBlank()
            ? null
            : normaliseTags(List.of(tag)).stream()
                    .findFirst()
                    .orElse(null);

    return repository.searchPublicEntries(
                    EntryStatus.PUBLISHED,
                    Visibility.PUBLIC,
                    normalisedQuery,
                    normalisedTag)
            .stream()
            .map(EntrySummaryResponse::from)
            .toList();
}

@Transactional(readOnly = true)
public List<String> listPublicTags() {
    return repository.findDistinctPublicTags(
            EntryStatus.PUBLISHED,
            Visibility.PUBLIC);
}

    @Transactional(readOnly = true)
    public EntryResponse getPublic(String slug) {
        JournalEntry entry = repository
                .findBySlugAndStatusAndVisibilityNot(
                        slug,
                        EntryStatus.PUBLISHED,
                        Visibility.PRIVATE
                )
                .orElseThrow(() -> ApiException.notFound("Entry not found."));

        return EntryResponse.from(entry, findMedia(entry.getId()));
    }
}