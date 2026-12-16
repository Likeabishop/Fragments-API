package xyz.justkarabo.fragments.journal;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/entries")
public class PublicEntryController {

    private final JournalEntryService service;

    public PublicEntryController(JournalEntryService service) {
        this.service = service;
    }

    @GetMapping
    public List<EntrySummaryResponse> list(
            @RequestParam(required = false) String q) {
        return service.listPublic(q);
    }

    @GetMapping("/{slug}")
    public EntryResponse get(@PathVariable String slug) {
        return service.getPublic(slug);
    }
}