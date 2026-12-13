package tech.pedronhamirre.fileapi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/**
 * Upload limits are enforced by the embedded Tomcat while it parses the multipart request, which MockMvc skips.
 * These tests therefore start the real server on a random port and call it over HTTP with {@link RestTestClient}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
class UploadLimitsIntegrationTests {

    private static final int MAX_FILE_SIZE = 25 * 1024 * 1024; // spring.servlet.multipart.max-file-size

    @TempDir
    static Path uploadDir;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("file.upload-dir", uploadDir::toString);
    }

    @Autowired
    RestTestClient client;

    @Test
    void fileOfExactlyTheMaximumSizeIsAccepted() {
        upload("max.bin", new byte[MAX_FILE_SIZE]).expectStatus().isCreated();
    }

    @Test
    void fileOverTheMaximumSizeIsRejected() {
        upload("too-big.bin", new byte[MAX_FILE_SIZE + 1]).expectStatus().isEqualTo(413);
    }

    @Test
    void longestAllowedNameWithAccentsIsAccepted() {
        String name = "é".repeat(251) + ".txt"; // 255 characters, 506 bytes in UTF-8

        upload(name, new byte[]{1}).expectStatus().isCreated()
                .expectBody().jsonPath("$.originalName").isEqualTo(name);
    }

    @Test
    void nameOverTheLimitIsRejectedWithAClearMessage() {
        String name = "é".repeat(252) + ".txt"; // 256 characters

        upload(name, new byte[]{1}).expectStatus().isBadRequest()
                .expectBody().jsonPath("$.detail").isEqualTo("O nome do arquivo pode ter no máximo 255 caracteres");
    }

    /**
     * Builds the multipart body by hand so the file name is sent as raw UTF-8, exactly like browsers and curl do.
     */
    private RestTestClient.ResponseSpec upload(String fileName, byte[] content) {
        String boundary = "test-boundary";
        byte[] head = ("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);

        byte[] body = new byte[head.length + content.length + tail.length];
        System.arraycopy(head, 0, body, 0, head.length);
        System.arraycopy(content, 0, body, head.length, content.length);
        System.arraycopy(tail, 0, body, head.length + content.length, tail.length);

        return client.post().uri("/api/v1/files")
                .contentType(MediaType.parseMediaType("multipart/form-data; boundary=" + boundary))
                .body(body)
                .exchange();
    }
}
