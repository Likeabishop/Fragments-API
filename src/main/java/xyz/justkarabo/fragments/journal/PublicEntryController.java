package xyz.justkarabo.fragments.journal;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public")
public class PublicEntryController {

    private final JournalEntryService service;

    public PublicEntryController(JournalEntryService service) {
        this.service = service;
    }

    @GetMapping("/entries")
    public List<EntrySummaryResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String tag) {
        return service.listPublic(q, tag);
    }

    @GetMapping("/tags")
    public List<String> tags() {
        return service.listPublicTags();
    }

    @GetMapping("/entries/{slug}")
    public EntryResponse get(@PathVariable String slug) {
        return service.getPublic(slug);
    }
}