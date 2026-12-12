package xyz.justkarabo.fragments.journal;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Author-only endpoints. Access is enforced in SecurityConfig (/api/manage/** requires a valid token). */
@RestController
@RequestMapping("/api/manage/entries")
class ManageEntryController {

    private final JournalEntryService service;

    ManageEntryController(JournalEntryService service) {
        this.service = service;
    }

    @GetMapping
    List<EntrySummaryResponse> list(
            @RequestParam(required = false) EntryStatus status, @RequestParam(required = false) EntryType type) {
        return service.list(status, type);
    }

    @GetMapping("/{id}")
    EntryResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    ResponseEntity<EntryResponse> create(@Valid @RequestBody EntryRequest request) {
        EntryResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    EntryResponse update(@PathVariable UUID id, @Valid @RequestBody EntryRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/publish")
EntryResponse publish(
        @PathVariable UUID id,
        @Valid @RequestBody EntryLifecycleRequest request) {
    return service.publish(id, request.version());
}

@PostMapping("/{id}/unpublish")
EntryResponse unpublish(
        @PathVariable UUID id,
        @Valid @RequestBody EntryLifecycleRequest request) {
    return service.unpublish(id, request.version());
}

}
