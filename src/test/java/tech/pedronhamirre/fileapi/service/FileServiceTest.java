package tech.pedronhamirre.fileapi.service;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import tech.pedronhamirre.fileapi.config.FileStorageProperties;
import tech.pedronhamirre.fileapi.exceptions.files.InvalidFileException;
import tech.pedronhamirre.fileapi.model.FileEntity;
import tech.pedronhamirre.fileapi.repository.FileRepository;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests: real file system (a temp dir), mocked repository.
 */
@ExtendWith(MockitoExtension.class)
class FileServiceTest {

    @TempDir
    Path uploadDir;

    @Mock
    FileRepository repository;

    FileService service;

    @BeforeEach
    void setUp() {
        service = new FileService(repository, new FileStorageProperties(uploadDir));
    }

    @Test
    void storesFileUnderRandomNameAndKeepsOriginalNameAsMetadata() {
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        FileEntity saved = service.upload(file("../../etc/Photo.PNG", "image/png"));

        assertThat(saved.getOriginalName()).isEqualTo("Photo.PNG");
        assertThat(saved.getExtension()).isEqualTo("png");
        assertThat(saved.getStoredName()).matches("[0-9a-f-]{36}\\.png");
        assertThat(uploadDir.resolve(saved.getStoredName())).hasContent("content");
    }

    @Test
    void missingContentTypeFallsBackToOctetStream() {
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        FileEntity saved = service.upload(file("data.bin", null));

        assertThat(saved.getContentType()).isEqualTo("application/octet-stream");
    }

    @ParameterizedTest
    @ValueSource(strings = {"no-extension", "trailing-dot.", "weird.ex/t", "bad.ext$"})
    void rejectsNamesWithoutAValidExtension(String name) {
        assertThatThrownBy(() -> service.upload(file(name, "text/plain")))
                .isInstanceOf(InvalidFileException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void acceptsNamesUpToTheColumnSize() {
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        String name = "é".repeat(251) + ".txt"; // 255 characters, more than 255 bytes in UTF-8

        assertThat(service.upload(file(name, "text/plain")).getOriginalName()).isEqualTo(name);
    }

    @Test
    void rejectsNamesLongerThanTheColumnSize() {
        String name = "a".repeat(252) + ".txt"; // 256 characters

        assertThatThrownBy(() -> service.upload(file(name, "text/plain")))
                .isInstanceOf(InvalidFileException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsTooLongContentTypeBeforeWritingToDisk() {
        String contentType = "text/" + "x".repeat(251); // 256 characters

        assertThatThrownBy(() -> service.upload(file("a.txt", contentType)))
                .isInstanceOf(InvalidFileException.class);
        assertThat(uploadDir).isEmptyDirectory();
        verifyNoInteractions(repository);
    }

    @Test
    void removesFileFromDiskWhenMetadataCannotBeSaved() {
        when(repository.save(any(FileEntity.class))).thenThrow(new IllegalStateException("database down"));

        assertThatThrownBy(() -> service.upload(file("a.txt", "text/plain")))
                .isInstanceOf(IllegalStateException.class);
        assertThat(uploadDir).isEmptyDirectory();
    }

    private static MockMultipartFile file(String name, @Nullable String contentType) {
        return new MockMultipartFile("file", name, contentType, "content".getBytes());
    }
}
