package xyz.justkarabo.fragments.journal;

import jakarta.validation.constraints.NotNull;

public record EntryLifecycleRequest(
        @NotNull Long version
) {}