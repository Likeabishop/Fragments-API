package xyz.justkarabo.fragments.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.math.BigDecimal;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * End-to-end through the real HTTP stack and security filter chain, against
 * in-memory H2.
 * Uses only JDK classes for the client so the test does not depend on Boot
 * test-support packages.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class JournalApiIT {

        @Value("${local.server.port}")
        int port;

        final HttpClient client = HttpClient.newHttpClient();
        String token;

        @MockitoBean
        CloudinaryStorageService storageService;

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

                // Re-sending the same content with the current version is a no-op: version
                // stays put.
                HttpResponse<String> noop = send("PUT", "/api/manage/entries/" + id, token, entryJson(
                                "First", "Hello again.", "IDEA", "PRIVATE", "[]", 1L));
                assertEquals(200, noop.statusCode());
                assertEquals("1", extract(noop.body(), "\"version\":(\\d+)"));

                // A stale version is rejected.
                HttpResponse<String> stale = send("PUT", "/api/manage/entries/" + id, token, entryJson(
                                "First", "Overwrite", "IDEA", "PRIVATE", "[]", 0L));
                assertEquals(409, stale.statusCode());

                assertEquals(200, send("GET", "/api/manage/entries/" + id, token, null).statusCode());
                assertEquals(404, send("GET", "/api/manage/entries/00000000-0000-0000-0000-000000000000", token, null)
                                .statusCode());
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
                send("POST", "/api/manage/entries", token,
                                entryJson("Filter me", "body", "OBSERVATION", "PRIVATE", "[]", null));
                HttpResponse<String> drafts = send("GET", "/api/manage/entries?status=DRAFT&type=OBSERVATION", token,
                                null);
                assertEquals(200, drafts.statusCode());
                assertTrue(drafts.body().contains("Filter me"));
                HttpResponse<String> published = send("GET", "/api/manage/entries?status=PUBLISHED", token, null);
                assertEquals(200, published.statusCode());
                assertFalse(published.body().contains("Filter me"));
                assertTrue(published.body().contains("\"status\":\"PUBLISHED\""));
        }

        @Test
        void authenticatedAuthorCanUploadAndListImageMedia() throws Exception {
                HttpResponse<String> created = send(
                                "POST",
                                "/api/manage/entries",
                                token,
                                entryJson("Media test", "Testing image uploads.", "REFLECTION", "PRIVATE", "[]", null));

                assertEquals(201, created.statusCode());

                String entryId = extract(created.body(), "\"id\":\"([^\"]+)\"");

                byte[] png = new byte[] {
                                (byte) 0x89, 0x50, 0x4E, 0x47,
                                0x0D, 0x0A, 0x1A, 0x0A
                };

                when(storageService.upload(any(byte[].class), anyString(), eq(MediaKind.IMAGE)))
                                .thenReturn(new CloudinaryUploadResult(
                                                "fragments/journal/test-image",
                                                "image",
                                                "https://res.cloudinary.com/test-cloud/image/upload/test-image.png",
                                                "png",
                                                png.length,
                                                null));

                HttpResponse<String> uploaded = sendMultipart(
                                "/api/manage/entries/" + entryId + "/media",
                                token,
                                "IMAGE",
                                "test.png",
                                "image/png",
                                png);

                assertEquals(201, uploaded.statusCode());
                assertTrue(uploaded.body().contains("\"kind\":\"IMAGE\""));
                assertTrue(uploaded.body().contains("\"format\":\"png\""));
                assertTrue(uploaded.body().contains("\"fileSizeBytes\":8"));
                assertTrue(uploaded.body().contains("https://res.cloudinary.com/test-cloud/"));

                String mediaId = extract(uploaded.body(), "\"id\":\"([^\"]+)\"");

                HttpResponse<String> listed = send(
                                "GET",
                                "/api/manage/entries/" + entryId + "/media",
                                token,
                                null);

                assertEquals(200, listed.statusCode());
                assertTrue(listed.body().contains(mediaId));

                verify(storageService).upload(any(byte[].class), anyString(), eq(MediaKind.IMAGE));
        }

        @Test
        void publicSearchMatchesTitleAndContentCaseInsensitively() throws Exception {
                createPublishedEntry(
                                "Quantum Creativity Journal",
                                "Exploring ideas and imagination.",
                                "PUBLIC");

                createPublishedEntry(
                                "Personal Reflection",
                                "My thoughts about personal growth.",
                                "PUBLIC");

                createPublishedEntry(
                                "Quantum Private Notes",
                                "Private thoughts about quantum theory.",
                                "PRIVATE");

                createPublishedEntry(
                                "Quantum Unlisted Notes",
                                "Unlisted thoughts about quantum theory.",
                                "UNLISTED");

                HttpResponse<String> titleSearch = send(
                                "GET",
                                "/api/public/entries?q=QUANTUM",
                                null,
                                null);

                assertEquals(200, titleSearch.statusCode());
                assertTrue(titleSearch.body().contains("Quantum Creativity Journal"));
                assertFalse(titleSearch.body().contains("Personal Reflection"));

                assertFalse(titleSearch.body().contains("Quantum Private Notes"));
                assertFalse(titleSearch.body().contains("Quantum Unlisted Notes"));

                HttpResponse<String> contentSearch = send(
                                "GET",
                                "/api/public/entries?q=IMAGINATION",
                                null,
                                null);

                assertEquals(200, contentSearch.statusCode());
                assertTrue(contentSearch.body().contains("Quantum Creativity Journal"));
                assertFalse(contentSearch.body().contains("Personal Reflection"));
        }

        @Test
        void publicMediaRespectsEntryVisibility() throws Exception {
                when(storageService.upload(any(byte[].class), anyString(), eq(MediaKind.IMAGE)))
                                .thenReturn(
                                                new CloudinaryUploadResult(
                                                                "fragments/journal/public-test", "image",
                                                                "https://res.cloudinary.com/test-cloud/image/upload/public-test.png",
                                                                "png", 8, null),
                                                new CloudinaryUploadResult(
                                                                "fragments/journal/unlisted-test", "image",
                                                                "https://res.cloudinary.com/test-cloud/image/upload/unlisted-test.png",
                                                                "png", 8, null),
                                                new CloudinaryUploadResult(
                                                                "fragments/journal/private-test", "image",
                                                                "https://res.cloudinary.com/test-cloud/image/upload/private-test.png",
                                                                "png", 8, null));

                String publicSlug = createPublishedEntryWithImage("Public article", "PUBLIC");
                String unlistedSlug = createPublishedEntryWithImage("Unlisted article", "UNLISTED");
                String privateSlug = createPublishedEntryWithImage("Private article", "PRIVATE");

                HttpResponse<String> publicEntry = send(
                                "GET", "/api/public/entries/" + publicSlug, null, null);

                assertEquals(200, publicEntry.statusCode());
                assertTrue(publicEntry.body().contains("\"kind\":\"IMAGE\""));
                assertTrue(publicEntry.body().contains("public-test.png"));

                HttpResponse<String> unlistedEntry = send(
                                "GET", "/api/public/entries/" + unlistedSlug, null, null);

                assertEquals(200, unlistedEntry.statusCode());
                assertTrue(unlistedEntry.body().contains("\"kind\":\"IMAGE\""));
                assertTrue(unlistedEntry.body().contains("unlisted-test.png"));

                HttpResponse<String> privateEntry = send(
                                "GET", "/api/public/entries/" + privateSlug, null, null);

                assertEquals(404, privateEntry.statusCode());

                HttpResponse<String> listing = send(
                                "GET", "/api/public/entries", null, null);

                assertEquals(200, listing.statusCode());
                assertTrue(listing.body().contains("Public article"));
                assertFalse(listing.body().contains("Unlisted article"));
                assertFalse(listing.body().contains("Private article"));

                verify(storageService, org.mockito.Mockito.times(3))
                                .upload(any(byte[].class), anyString(), eq(MediaKind.IMAGE));
        }

        private String createPublishedEntry(
                        String title,
                        String content,
                        String visibility) throws Exception {
                return createPublishedEntry(title, content, visibility, "[]");
        }

        private String createPublishedEntry(
                        String title,
                        String content,
                        String visibility,
                        String tags) throws Exception {

                HttpResponse<String> created = send(
                                "POST",
                                "/api/manage/entries",
                                token,
                                entryJson(title, content, "REFLECTION", visibility, tags, null));

                assertEquals(201, created.statusCode());

                String entryId = extract(created.body(), "\"id\":\"([^\"]+)\"");

                HttpResponse<String> published = send(
                                "POST",
                                "/api/manage/entries/" + entryId + "/publish",
                                token,
                                "{\"version\":0}");

                assertEquals(200, published.statusCode());

                return extract(published.body(), "\"slug\":\"([^\"]+)\"");
        }

        private String createPublishedEntryWithImage(String title, String visibility)
                        throws Exception {

                HttpResponse<String> created = send(
                                "POST", "/api/manage/entries", token,
                                entryJson(title, "Testing visibility and media.", "REFLECTION",
                                                visibility, "[]", null));

                assertEquals(201, created.statusCode());

                String entryId = extract(created.body(), "\"id\":\"([^\"]+)\"");

                byte[] png = new byte[] {
                                (byte) 0x89, 0x50, 0x4E, 0x47,
                                0x0D, 0x0A, 0x1A, 0x0A
                };

                HttpResponse<String> uploaded = sendMultipart(
                                "/api/manage/entries/" + entryId + "/media",
                                token, "IMAGE", "test.png", "image/png", png);

                assertEquals(201, uploaded.statusCode());

                HttpResponse<String> published = send(
                                "POST", "/api/manage/entries/" + entryId + "/publish",
                                token, "{\"version\":0}");

                assertEquals(200, published.statusCode());

                return extract(published.body(), "\"slug\":\"([^\"]+)\"");
        }
        // --- helpers ---

        private static String entryJson(String title, String content, String type, String visibility, String tags,
                        Long version) {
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
                builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                                : HttpRequest.BodyPublishers.ofString(body));
                return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        }

        private static String extract(String text, String regex) {
                Matcher m = Pattern.compile(regex).matcher(text);
                assertTrue(m.find(), "pattern not found: " + regex + " in " + text);
                return m.group(1);
        }

        private HttpResponse<String> sendMultipart(
                        String path,
                        String bearer,
                        String kind,
                        String filename,
                        String contentType,
                        byte[] fileBytes) throws Exception {

                String boundary = "----FragmentsTestBoundary12345";

                ByteArrayOutputStream body = new ByteArrayOutputStream();

                String fields = "--" + boundary + "\r\n"
                                + "Content-Disposition: form-data; name=\"kind\"\r\n\r\n"
                                + kind + "\r\n"
                                + "--" + boundary + "\r\n"
                                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + filename + "\"\r\n"
                                + "Content-Type: " + contentType + "\r\n\r\n";

                body.write(fields.getBytes(StandardCharsets.UTF_8));
                body.write(fileBytes);
                body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

                HttpRequest.Builder builder = HttpRequest.newBuilder(
                                URI.create("http://localhost:" + port + path))
                                .header("Content-Type", "multipart/form-data; boundary=" + boundary);

                if (bearer != null) {
                        builder.header("Authorization", "Bearer " + bearer);
                }

                HttpRequest request = builder
                                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                                .build();

                return client.send(request, HttpResponse.BodyHandlers.ofString());
        }

        @Test
        void authenticatedAuthorCannotUploadAudioMedia() throws Exception {
                HttpResponse<String> created = send(
                                "POST",
                                "/api/manage/entries",
                                token,
                                entryJson("Audio rejection test", "Audio is unsupported.", "REFLECTION", "PRIVATE",
                                                "[]", null));

                assertEquals(201, created.statusCode());

                String entryId = extract(created.body(), "\"id\":\"([^\"]+)\"");

                byte[] audio = new byte[] {
                                0x49, 0x44, 0x33
                };

                HttpResponse<String> response = sendMultipart(
                                "/api/manage/entries/" + entryId + "/media",
                                token,
                                "AUDIO",
                                "test.mp3",
                                "audio/mpeg",
                                audio);

                assertEquals(400, response.statusCode());

                verify(storageService, never()).upload(
                                any(byte[].class),
                                anyString(),
                                eq(MediaKind.AUDIO));
        }

        @Test
        void invalidImageContentIsRejectedBeforeCloudinaryUpload() throws Exception {
                HttpResponse<String> created = send(
                                "POST",
                                "/api/manage/entries",
                                token,
                                entryJson("Invalid media test", "Testing validation.", "REFLECTION", "PRIVATE", "[]",
                                                null));

                String entryId = extract(created.body(), "\"id\":\"([^\"]+)\"");

                HttpResponse<String> response = sendMultipart(
                                "/api/manage/entries/" + entryId + "/media",
                                token,
                                "IMAGE",
                                "not-an-image.txt",
                                "text/plain",
                                "This is not an image.".getBytes(StandardCharsets.UTF_8));

                assertEquals(400, response.statusCode());

                verify(storageService, never())
                                .upload(any(byte[].class), anyString(), eq(MediaKind.IMAGE));
        }

        @Test
        void unauthenticatedAuthorCannotUploadMedia() throws Exception {
                HttpResponse<String> created = send(
                                "POST",
                                "/api/manage/entries",
                                token,
                                entryJson("Unauthorized media test", "Testing authentication.", "REFLECTION", "PRIVATE",
                                                "[]", null));

                String entryId = extract(created.body(), "\"id\":\"([^\"]+)\"");

                byte[] png = new byte[] {
                                (byte) 0x89, 0x50, 0x4E, 0x47,
                                0x0D, 0x0A, 0x1A, 0x0A
                };

                HttpResponse<String> response = sendMultipart(
                                "/api/manage/entries/" + entryId + "/media",
                                null,
                                "IMAGE",
                                "test.png",
                                "image/png",
                                png);

                assertEquals(401, response.statusCode());

                verify(storageService, never())
                                .upload(any(byte[].class), anyString(), eq(MediaKind.IMAGE));
        }

        @Test
        void authenticatedAuthorCanUploadVideoMedia() throws Exception {
                HttpResponse<String> created = send(
                                "POST",
                                "/api/manage/entries",
                                token,
                                entryJson("Video test", "Testing video uploads.", "REFLECTION", "PRIVATE", "[]", null));

                assertEquals(201, created.statusCode());

                String entryId = extract(created.body(), "\"id\":\"([^\"]+)\"");

                byte[] mp4 = new byte[] {
                                0x00, 0x00, 0x00, 0x10,
                                0x66, 0x74, 0x79, 0x70,
                                0x69, 0x73, 0x6F, 0x6D,
                                0x00, 0x00, 0x00, 0x00
                };

                when(storageService.upload(any(byte[].class), anyString(), eq(MediaKind.VIDEO)))
                                .thenReturn(new CloudinaryUploadResult(
                                                "fragments/journal/test-video",
                                                "video",
                                                "https://res.cloudinary.com/test-cloud/video/upload/test-video.mp4",
                                                "mp4",
                                                mp4.length,
                                                null));

                HttpResponse<String> uploaded = sendMultipart(
                                "/api/manage/entries/" + entryId + "/media",
                                token,
                                "VIDEO",
                                "test.mp4",
                                "video/mp4",
                                mp4);

                assertEquals(201, uploaded.statusCode());
                assertTrue(uploaded.body().contains("\"kind\":\"VIDEO\""));
                assertTrue(uploaded.body().contains("\"format\":\"mp4\""));
                assertTrue(uploaded.body().contains("\"fileSizeBytes\":16"));

                verify(storageService).upload(
                                any(byte[].class),
                                anyString(),
                                eq(MediaKind.VIDEO));
        }

        @Test
        void authenticatedAuthorCanDeleteMedia() throws Exception {
                HttpResponse<String> created = send(
                                "POST",
                                "/api/manage/entries",
                                token,
                                entryJson("Media deletion test", "Testing deletion.", "REFLECTION", "PRIVATE", "[]",
                                                null));

                assertEquals(201, created.statusCode());

                String entryId = extract(created.body(), "\"id\":\"([^\"]+)\"");

                byte[] png = new byte[] {
                                (byte) 0x89, 0x50, 0x4E, 0x47,
                                0x0D, 0x0A, 0x1A, 0x0A
                };

                when(storageService.upload(any(byte[].class), anyString(), eq(MediaKind.IMAGE)))
                                .thenReturn(new CloudinaryUploadResult(
                                                "fragments/journal/delete-test",
                                                "image",
                                                "https://res.cloudinary.com/test-cloud/image/upload/delete-test.png",
                                                "png",
                                                png.length,
                                                null));

                HttpResponse<String> uploaded = sendMultipart(
                                "/api/manage/entries/" + entryId + "/media",
                                token,
                                "IMAGE",
                                "delete-test.png",
                                "image/png",
                                png);

                assertEquals(201, uploaded.statusCode());

                String mediaId = extract(uploaded.body(), "\"id\":\"([^\"]+)\"");

                HttpResponse<String> deleted = send(
                                "DELETE",
                                "/api/manage/media/" + mediaId,
                                token,
                                null);

                assertEquals(204, deleted.statusCode());

                HttpResponse<String> listed = send(
                                "GET",
                                "/api/manage/entries/" + entryId + "/media",
                                token,
                                null);

                assertEquals(200, listed.statusCode());
                assertFalse(listed.body().contains(mediaId));

                verify(storageService).delete(
                                "fragments/journal/delete-test",
                                "image");
        }

        @Test
        void publicTagsAreDiscoverableAndCanFilterEntries() throws Exception {
                createPublishedEntry(
                                "Java Notes",
                                "Backend engineering.",
                                "PUBLIC",
                                "[\"java\",\"programming\"]");

                createPublishedEntry(
                                "AI Reflection",
                                "Artificial intelligence.",
                                "PUBLIC",
                                "[\"ai\",\"programming\"]");

                createPublishedEntry(
                                "Private Notes",
                                "Confidential content.",
                                "PRIVATE",
                                "[\"secret\"]");

                createPublishedEntry(
                                "Unlisted Notes",
                                "Hidden content.",
                                "UNLISTED",
                                "[\"hidden\"]");

                HttpResponse<String> tags = send(
                                "GET",
                                "/api/public/tags",
                                null,
                                null);

                assertEquals(200, tags.statusCode());
                assertTrue(tags.body().contains("\"java\""));
                assertTrue(tags.body().contains("\"ai\""));
                assertTrue(tags.body().contains("\"programming\""));
                assertFalse(tags.body().contains("\"secret\""));
                assertFalse(tags.body().contains("\"hidden\""));

                HttpResponse<String> programmingEntries = send(
                                "GET",
                                "/api/public/entries?tag=programming",
                                null,
                                null);

                assertEquals(200, programmingEntries.statusCode());
                assertTrue(programmingEntries.body().contains("Java Notes"));
                assertTrue(programmingEntries.body().contains("AI Reflection"));

                HttpResponse<String> javaEntries = send(
                                "GET",
                                "/api/public/entries?tag=JAVA",
                                null,
                                null);

                assertEquals(200, javaEntries.statusCode());
                assertTrue(javaEntries.body().contains("Java Notes"));
                assertFalse(javaEntries.body().contains("AI Reflection"));
                assertTrue(javaEntries.body().contains("\"tags\":[\"java\",\"programming\"]"));

                HttpResponse<String> combinedFilter = send(
                                "GET",
                                "/api/public/entries?q=Backend&tag=java",
                                null,
                                null);

                assertEquals(200, combinedFilter.statusCode());
                assertTrue(combinedFilter.body().contains("Java Notes"));
                assertFalse(combinedFilter.body().contains("AI Reflection"));

                HttpResponse<String> privateEntries = send(
                                "GET",
                                "/api/public/entries?tag=secret",
                                null,
                                null);

                assertEquals(200, privateEntries.statusCode());
                assertFalse(privateEntries.body().contains("Private Notes"));

                HttpResponse<String> unlistedEntries = send(
                                "GET",
                                "/api/public/entries?tag=hidden",
                                null,
                                null);

                assertEquals(200, unlistedEntries.statusCode());
                assertFalse(unlistedEntries.body().contains("Unlisted Notes"));
        }

        @Test
        void publicSearchWithBlankQueryReturnsAllPublicEntries() throws Exception {
                createPublishedEntry(
                                "First Public Entry",
                                "First entry content.",
                                "PUBLIC");

                createPublishedEntry(
                                "Second Public Entry",
                                "Second entry content.",
                                "PUBLIC");

                HttpResponse<String> response = send(
                                "GET",
                                "/api/public/entries?q=%20%20",
                                null,
                                null);

                assertEquals(200, response.statusCode());
                assertTrue(response.body().contains("First Public Entry"));
                assertTrue(response.body().contains("Second Public Entry"));
        }

        @Test
        void deletingNonExistentMediaReturnsNotFound() throws Exception {
                UUID mediaId = UUID.randomUUID();

                HttpResponse<String> response = send(
                                "DELETE",
                                "/api/manage/media/" + mediaId,
                                token,
                                null);

                assertEquals(404, response.statusCode());

                verify(storageService, never()).delete(anyString(), anyString());
        }
}
