package com.mercadolibre.bff.shared.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Unwraps CompletionException so ItemAggregatorService failures return the correct HTTP code.
     * Without this, all CompletableFuture join() exceptions would fall through to 500.
     */
    @ExceptionHandler(CompletionException.class)
    public ResponseEntity<ErrorResponse> handleCompletionException(
            final CompletionException ex,
            final HttpServletRequest request) {

        final Throwable cause = ex.getCause();
        if (cause instanceof ItemNotFoundException e) {
            return handleItemNotFound(e, request);
        }
        if (cause instanceof UnauthorizedSellerException e) {
            return handleUnauthorizedSeller(e, request);
        }
        if (cause instanceof ReviewForbiddenException e) {
            return handleReviewForbidden(e, request);
        }
        if (cause instanceof InvalidPriceException e) {
            return handleInvalidPrice(e, request);
        }
        if (cause instanceof ItemAlreadyDeletedException e) {
            return handleItemAlreadyDeleted(e, request);
        }
        log.error("Unhandled CompletionException cause", cause);
        return internalServerError(cause != null ? cause.getMessage() : ex.getMessage(), request);
    }

    @ExceptionHandler(ItemNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleItemNotFound(
            final ItemNotFoundException ex, final HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", ex.getMessage(), request);
    }

    @ExceptionHandler(ItemAlreadyDeletedException.class)
    public ResponseEntity<ErrorResponse> handleItemAlreadyDeleted(
            final ItemAlreadyDeletedException ex, final HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", ex.getMessage(), request);
    }

    @ExceptionHandler(UnauthorizedSellerException.class)
    public ResponseEntity<ErrorResponse> handleUnauthorizedSeller(
            final UnauthorizedSellerException ex, final HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN", ex.getMessage(), request);
    }

    @ExceptionHandler(ReviewForbiddenException.class)
    public ResponseEntity<ErrorResponse> handleReviewForbidden(
            final ReviewForbiddenException ex, final HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN", ex.getMessage(), request);
    }

    @ExceptionHandler({InvalidPriceException.class, ReviewValidationException.class})
    public ResponseEntity<ErrorResponse> handleInvalidPrice(
            final DomainException ex, final HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(
            final MethodArgumentNotValidException ex, final HttpServletRequest request) {
        final String details = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                "Validation failed: " + details, request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(
            final ConstraintViolationException ex, final HttpServletRequest request) {
        final String details = ex.getConstraintViolations().stream()
                .map(cv -> cv.getPropertyPath() + ": " + cv.getMessage())
                .collect(Collectors.joining("; "));
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                details.isBlank() ? ex.getMessage() : details, request);
    }

    // AccessDeniedException from @PreAuthorize must be handled explicitly here so it
    // returns 403 — without this, the catch-all Exception handler maps it to 500.
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(
            final AccessDeniedException ex, final HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access Denied", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(
            final DataIntegrityViolationException ex, final HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "CONFLICT", "Data integrity violation", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(
            final Exception ex, final HttpServletRequest request) {
        log.error("Unhandled exception at {}", request.getRequestURI(), ex);
        return internalServerError(ex.getMessage(), request);
    }

    private ResponseEntity<ErrorResponse> internalServerError(
            final String message, final HttpServletRequest request) {
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", message, request);
    }

    private ResponseEntity<ErrorResponse> build(final HttpStatus status,
                                                 final String error,
                                                 final String message,
                                                 final HttpServletRequest request) {
        final ErrorResponse body = new ErrorResponse(
                Instant.now().toString(),
                status.value(),
                error,
                message,
                request.getRequestURI()
        );
        return ResponseEntity.status(status).body(body);
    }
}
