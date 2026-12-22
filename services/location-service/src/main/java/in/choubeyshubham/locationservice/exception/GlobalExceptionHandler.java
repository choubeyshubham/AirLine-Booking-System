package in.choubeyshubham.locationservice.exception;

import in.choubeyshubham.exception.AirportException;
import in.choubeyshubham.exception.CityException;
import in.choubeyshubham.exception.OperationNotPermittedException;
import in.choubeyshubham.exception.ResourceNotFoundException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Centralized exception handler for location-service REST controllers.
 * Translates domain, validation, persistence, and request-parsing exceptions
 * into consistent {@link ErrorResponse} payloads with appropriate HTTP statuses.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Handles missing-resource exceptions ({@link ResourceNotFoundException} and
     * {@link EntityNotFoundException}) and returns {@code 404 Not Found}.
     *
     * @param ex the thrown exception
     * @return a 404 error response carrying the exception message
     */
    @ExceptionHandler({ResourceNotFoundException.class, EntityNotFoundException.class})
    public ResponseEntity<ErrorResponse> handleNotFound(Exception ex) {
        return buildResponse(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /**
     * Handles {@link AirportException} and {@link CityException}.
     * Because these exceptions are reused for both missing records and uniqueness
     * conflicts, the HTTP status is inferred from the message: messages containing
     * {@code "not found"} (case-insensitive) map to {@code 404 Not Found}, while
     * all others map to {@code 409 Conflict}.
     *
     * @param ex the thrown domain exception
     * @return a 404 or 409 error response carrying the exception message
     */
    @ExceptionHandler({AirportException.class, CityException.class})
    public ResponseEntity<ErrorResponse> handleDomainException(Exception ex) {
        String message = ex.getMessage();
        HttpStatus status = (message != null && message.toLowerCase(Locale.ROOT).contains("not found"))
                ? HttpStatus.NOT_FOUND
                : HttpStatus.CONFLICT;
        return buildResponse(status, message);
    }

    /**
     * Handles {@link OperationNotPermittedException} and returns {@code 409 Conflict}.
     *
     * @param ex the thrown exception
     * @return a 409 error response carrying the exception message
     */
    @ExceptionHandler(OperationNotPermittedException.class)
    public ResponseEntity<ErrorResponse> handleConflict(OperationNotPermittedException ex) {
        return buildResponse(HttpStatus.CONFLICT, ex.getMessage());
    }

    /**
     * Handles database constraint violations and returns {@code 409 Conflict}
     * with a generic message to avoid exposing low-level persistence details.
     *
     * @param ex the thrown exception
     * @return a 409 error response with a sanitized message
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        return buildResponse(HttpStatus.CONFLICT, "Data integrity violation");
    }

    /**
     * Handles request-body validation failures ({@code @Valid}) and returns
     * {@code 400 Bad Request} with comma-separated {@code field: message} details.
     *
     * @param ex the validation exception containing field errors
     * @return a 400 error response summarizing each invalid field
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return buildResponse(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * Handles bean-validation constraint violations (for example on path variables
     * or query parameters) and returns {@code 400 Bad Request} with comma-separated
     * {@code propertyPath: message} details.
     *
     * @param ex the exception containing constraint violations
     * @return a 400 error response summarizing each violation
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
        String message = ex.getConstraintViolations().stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .collect(Collectors.joining(", "));
        return buildResponse(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * Handles invalid arguments and malformed or unreadable request payloads,
     * returning {@code 400 Bad Request}.
     *
     * @param ex the thrown {@link IllegalArgumentException} or {@link HttpMessageNotReadableException}
     * @return a 400 error response carrying the exception message
     */
    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ErrorResponse> handleBadRequest(Exception ex) {
        return buildResponse(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /**
     * Builds an {@link ErrorResponse} stamped with the current local time and wraps
     * it in a {@link ResponseEntity} with the given HTTP status.
     *
     * @param status  the HTTP status to return
     * @param message the error detail message
     * @return the formatted error response entity
     */
    private ResponseEntity<ErrorResponse> buildResponse(HttpStatus status, String message) {
        ErrorResponse body = new ErrorResponse(
                status.value(),
                status.getReasonPhrase(),
                message,
                LocalDateTime.now()
        );
        return ResponseEntity.status(status).body(body);
    }

    /**
     * Standard error payload returned by all handlers in this class.
     *
     * @param status    numeric HTTP status code
     * @param error     HTTP status reason phrase
     * @param message   human-readable error detail, or {@code null} if unavailable
     * @param timestamp server local time when the error response was created
     */
    public record ErrorResponse(int status, String error, String message, LocalDateTime timestamp) {
    }
}
