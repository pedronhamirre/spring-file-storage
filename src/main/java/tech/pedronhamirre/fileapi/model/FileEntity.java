package tech.pedronhamirre.fileapi.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Metadata of an uploaded file. The bytes live on disk, under the upload directory, as {@link #getStoredName()}.
 */
@Entity
@Table(name = "files")
public class FileEntity {

    /**
     * UUID version 7: random, but ordered by creation time, so new rows are appended to the primary key index
     * instead of being scattered across it (as happens with random version 4 UUIDs).
     */
    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private @Nullable UUID id;

    /** Name sent by the client; only used for display and for the download file name. */
    @Column(nullable = false)
    private String originalName;

    /** Random name used on disk, so client input never becomes part of a path. */
    @Column(nullable = false, unique = true)
    private String storedName;

    /** Size in bytes. */
    @Column(nullable = false)
    private long size;

    @Column(nullable = false)
    private String contentType;

    /** Lower-case extension, without the dot. */
    @Column(nullable = false)
    private String extension;

    @Column(nullable = false, updatable = false)
    private @Nullable Instant uploadTime;

    /** Used by JPA only; it fills the fields itself when loading a row. */
    @SuppressWarnings("NullAway.Init")
    protected FileEntity() {
    }

    public FileEntity(String originalName, String storedName, long size, String contentType, String extension) {
        this.originalName = originalName;
        this.storedName = storedName;
        this.size = size;
        this.contentType = contentType;
        this.extension = extension;
    }

    @PrePersist
    void onCreate() {
        if (uploadTime == null) {
            // PostgreSQL stores microseconds; truncate so the value returned on upload matches later reads.
            uploadTime = Instant.now().truncatedTo(ChronoUnit.MICROS);
        }
    }

    /** {@code null} until the entity is saved. */
    public @Nullable UUID getId() {
        return id;
    }

    public String getOriginalName() {
        return originalName;
    }

    public String getStoredName() {
        return storedName;
    }

    public long getSize() {
        return size;
    }

    public String getContentType() {
        return contentType;
    }

    public String getExtension() {
        return extension;
    }

    /** {@code null} until the entity is saved. */
    public @Nullable Instant getUploadTime() {
        return uploadTime;
    }
}
