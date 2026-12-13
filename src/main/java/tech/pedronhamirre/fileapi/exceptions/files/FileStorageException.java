package tech.pedronhamirre.fileapi.exceptions.files;

/**
 * A server-side failure while reading or writing files on disk.
 */
public class FileStorageException extends RuntimeException {

    public FileStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
