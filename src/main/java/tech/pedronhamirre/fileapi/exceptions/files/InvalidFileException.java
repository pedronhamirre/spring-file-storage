package tech.pedronhamirre.fileapi.exceptions.files;

/**
 * The uploaded file was rejected because of something the client sent (empty file, missing name or extension).
 */
public class InvalidFileException extends RuntimeException {

    public InvalidFileException(String message) {
        super(message);
    }
}
