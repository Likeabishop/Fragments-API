
package xyz.justkarabo.fragments.journal;

import java.text.Normalizer;
import java.util.Locale;

public final class SlugGenerator {

    private SlugGenerator() {}

    public static String generate(String title) {
        String normalized = Normalizer.normalize(title, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");

        if (normalized.isBlank()) {
            return "journal-entry";
        }

        return normalized.length() > 120
                ? normalized.substring(0, 120).replaceAll("-+$", "")
                : normalized;
    }
}
