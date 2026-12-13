package tech.pedronhamirre.fileapi.exceptions.files;

/**
 * No file with the requested id exists, either in the database or on disk.
 */
public class StoredFileNotFoundException extends RuntimeException {

    public StoredFileNotFoundException(String message) {
        super(message);
    }
}
