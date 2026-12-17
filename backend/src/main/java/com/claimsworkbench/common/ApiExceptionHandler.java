package com.claimsworkbench.common;

import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.claimsworkbench.claim.ClaimClosedException;
import com.claimsworkbench.claim.EvidenceRequiredException;
import com.claimsworkbench.claim.IllegalTransitionException;
import com.claimsworkbench.document.FileTooLargeException;
import com.claimsworkbench.document.UnsupportedFileTypeException;
import com.claimsworkbench.message.MessageNotRetryableException;

/**
 * Returns every error as a ProblemDetail with an added {@code code}, as set out in DESIGN.md section 5.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    public static final String VALIDATION_FAILED = "VALIDATION_FAILED";
    public static final String NOT_FOUND = "NOT_FOUND";
    public static final String STALE_VERSION = "STALE_VERSION";
    public static final String ILLEGAL_TRANSITION = "ILLEGAL_TRANSITION";
    public static final String CLAIM_CLOSED = "CLAIM_CLOSED";
    public static final String EVIDENCE_REQUIRED = "EVIDENCE_REQUIRED";
    public static final String FILE_TOO_LARGE = "FILE_TOO_LARGE";
    public static final String UNSUPPORTED_FILE_TYPE = "UNSUPPORTED_FILE_TYPE";
    public static final String METHOD_NOT_ALLOWED = "METHOD_NOT_ALLOWED";
    public static final String UNSUPPORTED_MEDIA_TYPE = "UNSUPPORTED_MEDIA_TYPE";
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail handleNotFound(NotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "Not found", ex.getMessage(), NOT_FOUND);
    }

    @ExceptionHandler(ValidationFailedException.class)
    ProblemDetail handleValidationFailed(ValidationFailedException ex) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", ex.getMessage(), VALIDATION_FAILED);
    }

    /** Both the explicit version check and a {@code @Version} conflict on save give the same answer. */
    @ExceptionHandler({StaleVersionException.class, OptimisticLockingFailureException.class})
    ProblemDetail handleStaleVersion(RuntimeException ex) {
        return problem(HttpStatus.CONFLICT, "Claim was changed by someone else",
                "Refresh to see the latest version, then try again.", STALE_VERSION);
    }

    @ExceptionHandler(IllegalTransitionException.class)
    ProblemDetail handleIllegalTransition(IllegalTransitionException ex) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "Status change not allowed", ex.getMessage(),
                ILLEGAL_TRANSITION);
    }

    @ExceptionHandler(ClaimClosedException.class)
    ProblemDetail handleClaimClosed(ClaimClosedException ex) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "Claim is closed", ex.getMessage(), CLAIM_CLOSED);
    }

    @ExceptionHandler(EvidenceRequiredException.class)
    ProblemDetail handleEvidenceRequired(EvidenceRequiredException ex) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "New evidence required", ex.getMessage(), EVIDENCE_REQUIRED);
    }

    @ExceptionHandler(MessageNotRetryableException.class)
    ProblemDetail handleMessageNotRetryable(MessageNotRetryableException ex) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "Message cannot be retried", ex.getMessage(),
                ILLEGAL_TRANSITION);
    }

    @ExceptionHandler(FileTooLargeException.class)
    ProblemDetail handleFileTooLarge(FileTooLargeException ex) {
        return problem(HttpStatus.CONTENT_TOO_LARGE, "File too large", ex.getMessage(), FILE_TOO_LARGE);
    }

    @ExceptionHandler(UnsupportedFileTypeException.class)
    ProblemDetail handleUnsupportedFileType(UnsupportedFileTypeException ex) {
        return problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported file type", ex.getMessage(),
                UNSUPPORTED_FILE_TYPE);
    }

    /**
     * Anything not handled above. The exception is logged with the request; the response says only that
     * something went wrong, so no internal detail reaches the client.
     */
    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error",
                "Something went wrong on the server. Please try again later.", INTERNAL_ERROR);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> result.getMethodParameter().getParameterName() + ": " + error.getDefaultMessage()))
                .collect(Collectors.joining("; "));
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (response != null && response.getBody() instanceof ProblemDetail problem
                && (problem.getProperties() == null || !problem.getProperties().containsKey("code"))) {
            if (statusCode.value() == 400) {
                problem.setTitle("Invalid request");
                problem.setProperty("code", VALIDATION_FAILED);
            } else if (statusCode.value() == 404) {
                problem.setProperty("code", NOT_FOUND);
            } else if (statusCode.value() == 413) {
                // Upload refused by the multipart limit before it reached the controller.
                problem.setTitle("File too large");
                problem.setDetail("The file is larger than the 10 MB limit.");
                problem.setProperty("code", FILE_TOO_LARGE);
            } else if (statusCode.value() == 405) {
                problem.setProperty("code", METHOD_NOT_ALLOWED);
            } else if (statusCode.value() == 415) {
                // The request body's Content-Type; a file with the wrong content is UNSUPPORTED_FILE_TYPE.
                problem.setProperty("code", UNSUPPORTED_MEDIA_TYPE);
            } else {
                // Any other error Spring raises: the name of its HTTP status, so every error has a code.
                HttpStatus known = HttpStatus.resolve(statusCode.value());
                problem.setProperty("code", known != null ? known.name() : "HTTP_" + statusCode.value());
            }
        }
        return response;
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail, String code) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("code", code);
        return problem;
    }
}
