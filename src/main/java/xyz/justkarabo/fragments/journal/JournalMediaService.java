package xyz.justkarabo.fragments.journal;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import xyz.justkarabo.fragments.error.ApiException;

@Service
public class JournalMediaService {

    private static final long MAX_IMAGE_SIZE = 10 * 1024 * 1024;
    private static final long MAX_AUDIO_SIZE = 25 * 1024 * 1024;

    private final JournalEntryRepository entryRepository;
    private final JournalMediaRepository mediaRepository;
    private final CloudinaryStorageService storageService;
    private final Clock clock;

    public JournalMediaService(
            JournalEntryRepository entryRepository,
            JournalMediaRepository mediaRepository,
            CloudinaryStorageService storageService,
            Clock clock) {
        this.entryRepository = entryRepository;
        this.mediaRepository = mediaRepository;
        this.storageService = storageService;
        this.clock = clock;
    }

    @Transactional
    public JournalMediaResponse upload(
            UUID entryId,
            MediaKind kind,
            MultipartFile file,
            String alt,
            String caption) {

        JournalEntry entry = entryRepository.findById(entryId)
                .orElseThrow(() -> ApiException.notFound("Entry not found."));

        if (kind == null) {
            throw ApiException.badRequest("Media kind is required.");
        }

        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("An upload file is required.");
        }

        long maxSize = kind == MediaKind.IMAGE
                ? MAX_IMAGE_SIZE
                : MAX_AUDIO_SIZE;

        if (file.getSize() > maxSize) {
            throw ApiException.badRequest(
                    kind == MediaKind.IMAGE
                            ? "Images must not exceed 10 MB."
                            : "Audio files must not exceed 25 MB."
            );
        }

        byte[] bytes;

        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw ApiException.badRequest("Unable to read the uploaded file.");
        }

        if (bytes.length == 0 || bytes.length > maxSize) {
            throw ApiException.badRequest("Invalid upload size.");
        }

        String format = detectFormat(bytes, kind);

        if (format == null) {
            throw ApiException.badRequest(
                    "Unsupported or invalid " + kind.name().toLowerCase() + " file."
            );
        }

        String normalizedAlt = normalize(alt);
        String normalizedCaption = normalize(caption);

        validateMetadata(normalizedAlt, normalizedCaption);

        String requestedPublicId = UUID.randomUUID().toString();

        CloudinaryUploadResult uploaded = storageService.upload(
                bytes,
                requestedPublicId,
                kind
        );

        if (uploaded == null
                || isBlank(uploaded.publicId())
                || isBlank(uploaded.resourceType())
                || isBlank(uploaded.url())
                || uploaded.fileSizeBytes() <= 0) {
            throw new IllegalStateException(
                    "Cloudinary returned incomplete upload information."
            );
        }

        try {
            JournalMedia media = JournalMedia.create(
                    entry,
                    kind,
                    uploaded.publicId(),
                    uploaded.resourceType(),
                    uploaded.url(),
                    uploaded.format(),
                    uploaded.fileSizeBytes(),
                    uploaded.durationSeconds(),
                    normalizedAlt,
                    normalizedCaption,
                    clock.instant()
            );

            return JournalMediaResponse.from(
                    mediaRepository.saveAndFlush(media)
            );

        } catch (RuntimeException persistenceFailure) {
            try {
                storageService.delete(
                        uploaded.publicId(),
                        uploaded.resourceType()
                );
            } catch (RuntimeException cleanupFailure) {
                persistenceFailure.addSuppressed(cleanupFailure);
            }

            throw persistenceFailure;
        }
    }

    @Transactional(readOnly = true)
    public List<JournalMediaResponse> list(UUID entryId) {

        if (!entryRepository.existsById(entryId)) {
            throw ApiException.notFound("Entry not found.");
        }

        return mediaRepository
                .findAllByEntryIdOrderByCreatedAtAsc(entryId)
                .stream()
                .map(JournalMediaResponse::from)
                .toList();
    }

    @Transactional
    public void delete(UUID mediaId) {

        JournalMedia media = mediaRepository.findById(mediaId)
                .orElseThrow(() -> ApiException.notFound("Media not found."));

        storageService.delete(
                media.getPublicId(),
                media.getResourceType()
        );

        mediaRepository.delete(media);
    }

    private String detectFormat(byte[] bytes, MediaKind kind) {

        if (kind == MediaKind.IMAGE) {

            if (startsWith(bytes, 0xFF, 0xD8, 0xFF)) {
                return "jpg";
            }

            if (startsWith(bytes,
                    0x89, 0x50, 0x4E, 0x47,
                    0x0D, 0x0A, 0x1A, 0x0A)) {
                return "png";
            }

            if (startsWithAscii(bytes, 0, "GIF87a")
                    || startsWithAscii(bytes, 0, "GIF89a")) {
                return "gif";
            }

            if (startsWithAscii(bytes, 0, "RIFF")
                    && startsWithAscii(bytes, 8, "WEBP")) {
                return "webp";
            }

            return null;
        }

        if (startsWithAscii(bytes, 0, "ID3")
                || isMp3Frame(bytes)) {
            return "mp3";
        }

        if (startsWithAscii(bytes, 0, "RIFF")
                && startsWithAscii(bytes, 8, "WAVE")) {
            return "wav";
        }

        if (startsWithAscii(bytes, 0, "OggS")) {
            return "ogg";
        }

        if (startsWith(bytes, 0x1A, 0x45, 0xDF, 0xA3)) {
            return "webm";
        }

        if (startsWithAscii(bytes, 4, "ftyp")) {
            return "m4a";
        }

        return null;
    }

    private boolean isMp3Frame(byte[] bytes) {
        return bytes.length >= 2
                && (bytes[0] & 0xFF) == 0xFF
                && ((bytes[1] & 0xE0) == 0xE0);
    }

    private boolean startsWith(byte[] bytes, int... signature) {

        if (bytes.length < signature.length) {
            return false;
        }

        for (int i = 0; i < signature.length; i++) {
            if ((bytes[i] & 0xFF) != signature[i]) {
                return false;
            }
        }

        return true;
    }

    private boolean startsWithAscii(byte[] bytes, int offset, String signature) {

        if (bytes.length < offset + signature.length()) {
            return false;
        }

        for (int i = 0; i < signature.length(); i++) {
            if (bytes[offset + i] != (byte) signature.charAt(i)) {
                return false;
            }
        }

        return true;
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    private void validateMetadata(String alt, String caption) {

        if (alt != null && alt.length() > 500) {
            throw ApiException.badRequest(
                    "Alternative text must not exceed 500 characters."
            );
        }

        if (caption != null && caption.length() > 500) {
            throw ApiException.badRequest(
                    "Caption must not exceed 500 characters."
            );
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
