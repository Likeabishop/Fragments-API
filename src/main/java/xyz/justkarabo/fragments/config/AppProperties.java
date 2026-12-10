package xyz.justkarabo.fragments.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Typed, validated settings. Missing required values stop the application at startup. */
@Validated
@ConfigurationProperties(prefix = "fragments")
public record AppProperties(
        @Valid @NotNull Auth auth,
        @Valid @NotNull Jwt jwt,
        @NotEmpty List<String> allowedOrigins) {

    /** The single author account. Only a bcrypt hash is configured, never the password. */
    public record Auth(@NotBlank String username, @NotBlank String passwordHash) {}

    public record Jwt(@NotBlank String secret, @NotNull Duration ttl) {}
}
