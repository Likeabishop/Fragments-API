package xyz.justkarabo.fragments.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 100) String username,
        // bcrypt only considers the first 72 bytes, so longer input is rejected up front.
        @NotBlank @Size(max = 72) String password) {}
