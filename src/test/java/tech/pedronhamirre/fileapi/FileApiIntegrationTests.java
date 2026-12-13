package tech.pedronhamirre.fileapi;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end tests through the HTTP layer, against a real PostgreSQL (Testcontainers) and a temporary upload dir.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class FileApiIntegrationTests {

    private static final String FILES = "/api/v1/files";

    @TempDir
    static Path uploadDir;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("file.upload-dir", uploadDir::toString);
    }

    @Autowired
    MockMvcTester mvc;

    @Test
    void uploadThenReadMetadataDownloadAndDelete() throws Exception {
        byte[] content = "olá mundo".getBytes(StandardCharsets.UTF_8);
        MvcTestResult upload = mvc.post().uri(FILES).multipart()
                .file(new MockMultipartFile("file", "relatório.txt", MediaType.TEXT_PLAIN_VALUE, content))
                .exchange();

        assertThat(upload).hasStatus(HttpStatus.CREATED);
        assertThat(upload).bodyJson().extractingPath("$.originalName").isEqualTo("relatório.txt");
        assertThat(upload).bodyJson().extractingPath("$.size").isEqualTo(content.length);
        assertThat(upload).bodyJson().extractingPath("$.extension").isEqualTo(".txt");
        String id = JsonPath.read(upload.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id");
        assertThat(upload).headers().hasValue(HttpHeaders.LOCATION, "http://localhost" + FILES + "/" + id);

        assertThat(mvc.get().uri(FILES + "/{id}", id))
                .hasStatusOk()
                .bodyJson().extractingPath("$.downloadUrl")
                .isEqualTo("http://localhost" + FILES + "/" + id + "/download");

        MvcTestResult download = mvc.get().uri(FILES + "/{id}/download", id).exchange();
        assertThat(download).hasStatusOk().hasContentType(MediaType.APPLICATION_OCTET_STREAM);
        assertThat(download.getResponse().getContentAsByteArray()).isEqualTo(content);
        assertThat(download.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .startsWith("attachment;")
                .contains("filename*=UTF-8''relat%C3%B3rio.txt");

        assertThat(mvc.get().uri(FILES)).hasStatusOk()
                .bodyJson().extractingPath("$.content[*].id").asArray().contains(id);

        long filesOnDisk = countFilesOnDisk();
        assertThat(mvc.delete().uri(FILES + "/{id}", id)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri(FILES + "/{id}", id)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(countFilesOnDisk()).isEqualTo(filesOnDisk - 1);
    }

    private static long countFilesOnDisk() throws IOException {
        try (Stream<Path> files = Files.list(uploadDir)) {
            return files.count();
        }
    }

    @Test
    void downloadIsResumableWithRangeRequests() throws Exception {
        MvcTestResult upload = mvc.post().uri(FILES).multipart()
                .file(new MockMultipartFile("file", "abc.bin", null, "abcdef".getBytes(StandardCharsets.UTF_8)))
                .exchange();
        String id = JsonPath.read(upload.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id");

        assertThat(mvc.get().uri(FILES + "/{id}/download", id).header(HttpHeaders.RANGE, "bytes=2-"))
                .hasStatus(HttpStatus.PARTIAL_CONTENT)
                .hasBodyTextEqualTo("cdef");
    }

    @Test
    void unknownFileReturnsProblemDetail() {
        assertThat(mvc.get().uri(FILES + "/{id}", UUID.randomUUID()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.status").isEqualTo(404);
    }

    @Test
    void emptyFileIsRejected() {
        assertThat(mvc.post().uri(FILES).multipart()
                .file(new MockMultipartFile("file", "empty.txt", MediaType.TEXT_PLAIN_VALUE, new byte[0])))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo("O arquivo está vazio");
    }

    @Test
    void missingFilePartIsRejected() {
        assertThat(mvc.post().uri(FILES).multipart().param("other", "value"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void invalidIdIsRejected() {
        assertThat(mvc.get().uri(FILES + "/not-a-uuid")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void invalidSortIsRejected() {
        assertThat(mvc.get().uri(FILES).param("sort", "doesNotExist")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void unsupportedApiVersionIsRejected() {
        assertThat(mvc.get().uri("/api/v2/files"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void healthEndpointIsUp() {
        assertThat(mvc.get().uri("/actuator/health/readiness"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.status").isEqualTo("UP");
    }

    @Test
    void openApiDocumentIsPublished() {
        assertThat(mvc.get().uri("/v3/api-docs"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.paths").asMap().containsKey(FILES);
    }
}
