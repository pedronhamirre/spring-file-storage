package tech.pedronhamirre.fileapi.service;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import tech.pedronhamirre.fileapi.config.FileStorageProperties;
import tech.pedronhamirre.fileapi.dto.FileDownload;
import tech.pedronhamirre.fileapi.exceptions.files.FileStorageException;
import tech.pedronhamirre.fileapi.exceptions.files.InvalidFileException;
import tech.pedronhamirre.fileapi.exceptions.files.StoredFileNotFoundException;
import tech.pedronhamirre.fileapi.model.FileEntity;
import tech.pedronhamirre.fileapi.repository.FileRepository;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Stores uploaded files on the local disk and their metadata in the database.
 * <p>
 * Files are saved under a random name ({@code <uuid>.<extension>}), so the name sent by the client is never used
 * to build a path. The original name is kept only as metadata.
 */
@Service
public class FileService {

    private static final Logger log = LoggerFactory.getLogger(FileService.class);

    /** Extensions are used in the stored file name, so only short alphanumeric ones are accepted. */
    private static final Pattern VALID_EXTENSION = Pattern.compile("[a-z0-9]{1,20}");

    /** Size of the text columns in the database (VARCHAR(255) counts characters, i.e. code points). */
    private static final int MAX_TEXT_LENGTH = 255;

    private final FileRepository fileRepository;
    private final Path storageDir;

    public FileService(FileRepository fileRepository, FileStorageProperties properties) {
        this.fileRepository = fileRepository;
        this.storageDir = properties.uploadDir().toAbsolutePath().normalize();
        try {
            Files.createDirectories(storageDir);
        } catch (IOException e) {
            throw new FileStorageException("Não foi possível criar o diretório de uploads: " + storageDir, e);
        }
    }

    public FileEntity upload(MultipartFile file) {
        if (file.isEmpty()) {
            throw new InvalidFileException("O arquivo está vazio");
        }
        String originalName = cleanOriginalName(file.getOriginalFilename());
        String extension = extractExtension(originalName);
        String contentType = contentTypeOrDefault(file.getContentType());
        String storedName = UUID.randomUUID() + "." + extension;
        Path target = storageDir.resolve(storedName);

        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target);
        } catch (IOException e) {
            throw new FileStorageException("Erro ao salvar o arquivo", e);
        }

        FileEntity entity = new FileEntity(originalName, storedName, file.getSize(), contentType, extension);
        try {
            entity = fileRepository.save(entity);
        } catch (RuntimeException e) {
            // Do not leave an orphan file on disk when the metadata could not be saved.
            deleteQuietly(target);
            throw e;
        }
        log.info("Stored '{}' as {} ({} bytes)", originalName, storedName, entity.getSize());
        return entity;
    }

    public FileEntity getFile(UUID id) {
        return fileRepository.findById(id)
                .orElseThrow(() -> new StoredFileNotFoundException("Arquivo não encontrado: " + id));
    }

    public Page<FileEntity> listFiles(Pageable pageable) {
        return fileRepository.findAll(pageable);
    }

    public FileDownload download(UUID id) {
        FileEntity entity = getFile(id);
        Path path = storageDir.resolve(entity.getStoredName());
        if (!Files.isRegularFile(path)) {
            throw new StoredFileNotFoundException("Arquivo não encontrado no armazenamento: " + id);
        }
        return new FileDownload(new FileSystemResource(path), entity.getOriginalName());
    }

    /**
     * Deletes the metadata first (committed by the repository) and only then the bytes. If the disk delete fails the
     * file is only orphaned (and logged); metadata never points at missing data.
     */
    public void delete(UUID id) {
        FileEntity entity = getFile(id);
        fileRepository.delete(entity);
        deleteQuietly(storageDir.resolve(entity.getStoredName()));
        log.info("Deleted file {} ({})", id, entity.getStoredName());
    }

    /** Keeps only the file name, dropping any directory part a client may have sent. */
    private static String cleanOriginalName(@Nullable String name) {
        String fileName = StringUtils.getFilename(StringUtils.cleanPath(name == null ? "" : name));
        if (fileName == null || fileName.isBlank()) {
            throw new InvalidFileException("O nome do arquivo é obrigatório");
        }
        if (exceedsMaxLength(fileName)) {
            throw new InvalidFileException("O nome do arquivo pode ter no máximo " + MAX_TEXT_LENGTH + " caracteres");
        }
        return fileName;
    }

    private static String extractExtension(String fileName) {
        String extension = StringUtils.getFilenameExtension(fileName);
        if (extension == null || !VALID_EXTENSION.matcher(extension.toLowerCase(Locale.ROOT)).matches()) {
            throw new InvalidFileException("O arquivo precisa de uma extensão válida (ex.: .pdf, .png)");
        }
        return extension.toLowerCase(Locale.ROOT);
    }

    private static String contentTypeOrDefault(@Nullable String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }
        if (exceedsMaxLength(contentType)) {
            throw new InvalidFileException("Tipo de conteúdo inválido");
        }
        return contentType;
    }

    private static boolean exceedsMaxLength(String value) {
        return value.codePointCount(0, value.length()) > MAX_TEXT_LENGTH;
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Could not delete file {}", path, e);
        }
    }
}
