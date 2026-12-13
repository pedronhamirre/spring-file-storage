package tech.pedronhamirre.fileapi.exceptions;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tech.pedronhamirre.fileapi.exceptions.files.FileStorageException;
import tech.pedronhamirre.fileapi.exceptions.files.InvalidFileException;
import tech.pedronhamirre.fileapi.exceptions.files.StoredFileNotFoundException;

/**
 * Turns exceptions into RFC 9457 "Problem Details" responses ({@code application/problem+json}).
 * <p>
 * Extending {@link ResponseEntityExceptionHandler} also covers Spring MVC's own errors with the same format,
 * e.g. missing {@code file} part (400), invalid UUID (400), unsupported API version (400) and upload over the size
 * limit (413).
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(StoredFileNotFoundException.class)
    public ProblemDetail handleNotFound(StoredFileNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(InvalidFileException.class)
    public ProblemDetail handleInvalidFile(InvalidFileException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /** Unknown property in the {@code sort} query parameter. */
    @ExceptionHandler(PropertyReferenceException.class)
    public ProblemDetail handleInvalidSort(PropertyReferenceException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(FileStorageException.class)
    public ProblemDetail handleStorage(FileStorageException ex) {
        log.error("File storage failure", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno inesperado");
    }
}
