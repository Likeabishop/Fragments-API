package xyz.justkarabo.fragments.journal;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/manage")
class ManageMediaController {

    private final JournalMediaService service;

    ManageMediaController(JournalMediaService service) {
        this.service = service;
    }

    @PostMapping(
            value = "/entries/{entryId}/media",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    ResponseEntity<JournalMediaResponse> upload(
            @PathVariable UUID entryId,
            @RequestParam MediaKind kind,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String alt,
            @RequestParam(required = false) String caption) {

        JournalMediaResponse created = service.upload(
                entryId,
                kind,
                file,
                alt,
                caption
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/entries/{entryId}/media")
    List<JournalMediaResponse> list(@PathVariable UUID entryId) {
        return service.list(entryId);
    }

    @DeleteMapping("/media/{mediaId}")
    ResponseEntity<Void> delete(@PathVariable UUID mediaId) {
        service.delete(mediaId);
        return ResponseEntity.noContent().build();
    }
}
