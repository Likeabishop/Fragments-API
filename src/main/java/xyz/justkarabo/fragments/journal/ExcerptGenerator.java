package xyz.justkarabo.fragments.journal;

/** Builds a short plain-text excerpt from the first non-empty paragraph of Markdown. */
public final class ExcerptGenerator {

    static final int MAX_LENGTH = 160;
    private static final int MIN_BREAK = 100;

    private ExcerptGenerator() {}

    public static String from(String markdown) {
        for (String block : markdown.split("\\R\\s*\\R")) {
            String text = stripMarkdown(block);
            if (!text.isEmpty()) {
                return truncate(text);
            }
        }
        return "";
    }

    private static String stripMarkdown(String block) {
        return block
                .replaceAll("!\\[([^\\]]*)\\]\\([^)]*\\)", "$1")   // images -> alt text
                .replaceAll("\\[([^\\]]+)\\]\\([^)]*\\)", "$1")     // links -> link text
                .replaceAll("(?m)^\\s{0,3}(#{1,6}|>|[-*+]|\\d+\\.)\\s+", "") // heading/list/quote markers
                .replaceAll("[*`~]", "")
                .replaceAll("(?<!\\w)_|_(?!\\w)", "")                // emphasis underscores, not snake_case
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static String truncate(String text) {
        if (text.length() <= MAX_LENGTH) {
            return text;
        }
        int cut = text.lastIndexOf(' ', MAX_LENGTH);
        if (cut < MIN_BREAK) {
            cut = MAX_LENGTH;
        }
        return text.substring(0, cut).stripTrailing() + "…";
    }
}
