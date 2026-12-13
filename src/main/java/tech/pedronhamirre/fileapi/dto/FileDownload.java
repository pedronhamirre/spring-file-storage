package tech.pedronhamirre.fileapi.dto;

import org.springframework.core.io.Resource;

/**
 * Everything the download endpoint needs to stream a stored file back to the client.
 *
 * @param resource     the file on disk
 * @param originalName name to suggest to the client in {@code Content-Disposition}
 */
public record FileDownload(Resource resource, String originalName) {
}
