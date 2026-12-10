package xyz.justkarabo.fragments.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * End-to-end through the real HTTP stack and security filter chain, against in-memory H2.
 * Uses only JDK classes for the client so the test does not depend on Boot test-support packages.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class JournalApiIT {

    @Value("${local.server.port}")
    int port;

    final HttpClient client = HttpClient.newHttpClient();
    String token;

    @BeforeEach
    void signIn() throws Exception {
        HttpResponse<String> res = send("POST", "/api/auth/login", null,
                "{\"username\":\"author\",\"password\":\"correct-horse-battery\"}");
        assertEquals(200, res.statusCode());
        token = extract(res.body(), "\"accessToken\":\"([^\"]+)\"");
    }

    @Test
    void manageEndpointsRequireAToken() throws Exception {
        assertEquals(401, send("GET", "/api/manage/entries", null, null).statusCode());
        assertEquals(401, send("GET", "/api/manage/entries", "garbage.token.value", null).statusCode());
    }

    @Test
    void wrongCredentialsAreRejectedWithoutRevealingWhichPartWasWrong() throws Exception {
        HttpResponse<String> badPassword = send("POST", "/api/auth/login", null,
                "{\"username\":\"author\",\"password\":\"nope\"}");
        HttpResponse<String> badUser = send("POST", "/api/auth/login", null,
                "{\"username\":\"someone\",\"password\":\"correct-horse-battery\"}");
        assertEquals(401, badPassword.statusCode());
        assertEquals(401, badUser.statusCode());
        assertEquals(badPassword.body(), badUser.body().replace("someone", "author"));
    }

    @Test
    void draftLifecycleWithOptimisticLocking() throws Exception {
        HttpResponse<String> created = send("POST", "/api/manage/entries", token, entryJson(
                "First", "Hello **world**.", "REFLECTION", "PRIVATE", "[\"Notes\",\"notes\"]", null));
        assertEquals(201, created.statusCode());
        String id = extract(created.body(), "\"id\":\"([^\"]+)\"");
        assertEquals("0", extract(created.body(), "\"version\":(\\d+)"));
        assertTrue(created.body().contains("\"status\":\"DRAFT\""));
        assertTrue(created.body().contains("\"tags\":[\"notes\"]"), "tags are lower-cased and de-duplicated");
        assertTrue(created.body().contains("\"excerpt\":\"Hello world.\""));

        HttpResponse<String> updated = send("PUT", "/api/manage/entries/" + id, token, entryJson(
                "First", "Hello again.", "IDEA", "PRIVATE", "[]", 0L));
        assertEquals(200, updated.statusCode());
        assertEquals("1", extract(updated.body(), "\"version\":(\\d+)"));

        // Re-sending the same content with the current version is a no-op: version stays put.
        HttpResponse<String> noop = send("PUT", "/api/manage/entries/" + id, token, entryJson(
                "First", "Hello again.", "IDEA", "PRIVATE", "[]", 1L));
        assertEquals(200, noop.statusCode());
        assertEquals("1", extract(noop.body(), "\"version\":(\\d+)"));

        // A stale version is rejected.
        HttpResponse<String> stale = send("PUT", "/api/manage/entries/" + id, token, entryJson(
                "First", "Overwrite", "IDEA", "PRIVATE", "[]", 0L));
        assertEquals(409, stale.statusCode());

        assertEquals(200, send("GET", "/api/manage/entries/" + id, token, null).statusCode());
        assertEquals(404, send("GET", "/api/manage/entries/00000000-0000-0000-0000-000000000000", token, null).statusCode());
        assertEquals(400, send("GET", "/api/manage/entries/not-a-uuid", token, null).statusCode());
    }

    @Test
    void updateWithoutVersionAndInvalidBodiesAreBadRequests() throws Exception {
        HttpResponse<String> created = send("POST", "/api/manage/entries", token, entryJson(
                null, "", "ESSAY", "PRIVATE", "[]", null));
        assertEquals(201, created.statusCode());
        String id = extract(created.body(), "\"id\":\"([^\"]+)\"");

        assertEquals(400, send("PUT", "/api/manage/entries/" + id, token, entryJson(
                null, "x", "ESSAY", "PRIVATE", "[]", null)).statusCode());
        assertEquals(400, send("POST", "/api/manage/entries", token,
                "{\"content\":\"x\",\"entryType\":\"NOPE\",\"visibility\":\"PRIVATE\"}").statusCode());
    }

    @Test
    void listFiltersByStatusAndType() throws Exception {
        send("POST", "/api/manage/entries", token, entryJson("Filter me", "body", "OBSERVATION", "PRIVATE", "[]", null));
        HttpResponse<String> drafts = send("GET", "/api/manage/entries?status=DRAFT&type=OBSERVATION", token, null);
        assertEquals(200, drafts.statusCode());
        assertTrue(drafts.body().contains("Filter me"));
        HttpResponse<String> published = send("GET", "/api/manage/entries?status=PUBLISHED", token, null);
        assertEquals("[]", published.body());
    }

    // --- helpers ---

    private static String entryJson(String title, String content, String type, String visibility, String tags, Long version) {
        return "{"
                + (title == null ? "" : "\"title\":\"" + title + "\",")
                + "\"content\":\"" + content + "\","
                + "\"entryType\":\"" + type + "\","
                + "\"visibility\":\"" + visibility + "\","
                + "\"tags\":" + tags
                + (version == null ? "" : ",\"version\":" + version)
                + "}";
    }

    private HttpResponse<String> send(String method, String path, String bearer, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json");
        if (bearer != null) {
            builder.header("Authorization", "Bearer " + bearer);
        }
        builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String extract(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        assertTrue(m.find(), "pattern not found: " + regex + " in " + text);
        return m.group(1);
    }
}
