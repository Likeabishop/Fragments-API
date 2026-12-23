package xyz.justkarabo.fragments.journal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Body for creating and updating a draft. {@code version} is required on update (optimistic
 * locking: send the version you last received) and ignored on create.
 */
public record EntryRequest(
        @Size(max = 200) String title,
        @NotNull @Size(max = 200_000) String content,
        @NotNull EntryType entryType,
        @NotNull ExpressionFormat expressionFormat,
        @NotNull Visibility visibility,
        @Size(max = 10) List<@NotBlank @Size(max = 40) String> tags,
        Long version) {}
