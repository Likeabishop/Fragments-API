package xyz.justkarabo.fragments.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ExcerptGeneratorTest {

    @Test
    void usesFirstNonEmptyParagraph() {
        assertEquals("First thought.", ExcerptGenerator.from("\n\nFirst thought.\n\nSecond thought."));
    }

    @Test
    void stripsMarkdownSyntax() {
        String md = "# Title\n\nSome **bold** and _italic_ text with a [link](https://x.test) and `code`.";
        assertEquals("Title", ExcerptGenerator.from(md));
        assertEquals(
                "Some bold and italic text with a link and code.",
                ExcerptGenerator.from("Some **bold** and _italic_ text with a [link](https://x.test) and `code`."));
    }

    @Test
    void keepsSnakeCaseUnderscores() {
        assertEquals("use my_var here", ExcerptGenerator.from("use my_var here"));
    }

    @Test
    void emptyContentGivesEmptyExcerpt() {
        assertEquals("", ExcerptGenerator.from(""));
        assertEquals("", ExcerptGenerator.from("  \n \n "));
    }

    @Test
    void truncatesAtWordBoundaryWithEllipsis() {
        String longText = "word ".repeat(80).trim();
        String excerpt = ExcerptGenerator.from(longText);
        assertTrue(excerpt.endsWith("…"));
        assertTrue(excerpt.length() <= ExcerptGenerator.MAX_LENGTH + 1);
        assertTrue(excerpt.substring(0, excerpt.length() - 1).endsWith("word"));
    }
}
