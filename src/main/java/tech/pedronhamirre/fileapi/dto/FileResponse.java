package tech.pedronhamirre.fileapi.dto;

import tech.pedronhamirre.fileapi.model.FileEntity;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * File metadata returned by the API.
 *
 * @param size         size in bytes
 * @param readableSize size formatted for people, e.g. {@code "1.5 MB"}
 * @param extension    extension with the leading dot, e.g. {@code ".pdf"}
 * @param downloadUrl  absolute URL of the download endpoint
 */
public record FileResponse(
        UUID id,
        String originalName,
        long size,
        String readableSize,
        String contentType,
        String extension,
        String downloadUrl,
        Instant uploadTime
) {

    /** Maps a saved entity (id and upload time are always set once it is persisted). */
    public static FileResponse from(FileEntity entity, String downloadUrl) {
        return new FileResponse(
                Objects.requireNonNull(entity.getId(), "entity is not saved"),
                entity.getOriginalName(),
                entity.getSize(),
                readableSize(entity.getSize()),
                entity.getContentType(),
                "." + entity.getExtension(),
                downloadUrl,
                Objects.requireNonNull(entity.getUploadTime(), "entity is not saved")
        );
    }

    static String readableSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        String[] units = {"KB", "MB", "GB"};
        double value = bytes;
        int unit = -1;
        while (value >= 1024 && unit < units.length - 1) {
            value /= 1024;
            unit++;
        }
        return String.format(Locale.ROOT, "%.1f %s", value, units[unit]);
    }
}
