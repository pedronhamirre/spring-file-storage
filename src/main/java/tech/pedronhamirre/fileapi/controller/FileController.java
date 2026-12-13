package tech.pedronhamirre.fileapi.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tech.pedronhamirre.fileapi.dto.FileDownload;
import tech.pedronhamirre.fileapi.dto.FileResponse;
import tech.pedronhamirre.fileapi.model.FileEntity;
import tech.pedronhamirre.fileapi.service.FileService;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * REST API of the service: upload, list, read metadata, download and delete files.
 * <p>
 * Versioned with Spring 7's native API versioning (see {@code ApiVersioningConfig}). {@code version = "1+"} is a
 * <em>baseline</em>: these endpoints serve v1 and every later version until a method declares a newer one. So a
 * future v2 only needs new methods for the endpoints that actually change, e.g.
 * {@code @GetMapping(path = "/{id}", version = "2")}; everything else keeps working under {@code /api/v2/...}.
 */
@Tag(name = "Files")
@RestController
@RequestMapping(path = "/api/v{version}/files", version = "1+")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @Operation(summary = "Upload a file", description = "Multipart upload in the `file` field.")
    @ApiResponse(responseCode = "201", description = "Created; the `Location` header points at the new file")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<FileResponse> upload(@RequestPart("file") MultipartFile file) {
        FileResponse response = toResponse(fileService.upload(file));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "List files", description = "Paginated, newest first by default.")
    @GetMapping
    public PagedModel<FileResponse> list(
            @ParameterObject
            @PageableDefault(size = 20, sort = "uploadTime", direction = Sort.Direction.DESC) Pageable pageable) {
        return new PagedModel<>(fileService.listFiles(pageable).map(this::toResponse));
    }

    @Operation(summary = "Get file metadata")
    @GetMapping("/{id}")
    public FileResponse get(@PathVariable UUID id) {
        return toResponse(fileService.getFile(id));
    }

    /**
     * Streams the file as an attachment. Returning a {@link Resource} lets Spring answer
     * {@code Range} requests, so interrupted downloads can be resumed.
     * <p>
     * The content type is always {@code application/octet-stream}: the stored type comes from the client and is
     * not trusted, so a browser never renders an uploaded file (e.g. HTML) inline.
     */
    @Operation(summary = "Download a file", description = "Supports `Range` requests (resumable downloads).")
    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable UUID id) {
        FileDownload download = fileService.download(id);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(download.originalName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(download.resource());
    }

    @Operation(summary = "Delete a file")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        fileService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /** The download link points at v1, which stays valid for every later version (baseline {@code 1+}). */
    private FileResponse toResponse(FileEntity entity) {
        String downloadUrl = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/files/{id}/download")
                .buildAndExpand(entity.getId())
                .toUriString();
        return FileResponse.from(entity, downloadUrl);
    }
}
