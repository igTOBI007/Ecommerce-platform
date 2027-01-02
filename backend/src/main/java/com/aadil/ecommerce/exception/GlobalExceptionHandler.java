package com.aadil.ecommerce.exception;

import com.aadil.ecommerce.dto.ApiError;
import java.util.Comparator;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    // Our own exceptions. Each one names its status in its @ResponseStatus annotation.
    @ExceptionHandler({
            BadRequestException.class,
            ResourceNotFoundException.class,
            ConflictException.class,
            EmailAlreadyExistsException.class
    })
    public ResponseEntity<Object> handleOurExceptions(RuntimeException ex, WebRequest request) {
        HttpStatus status = AnnotatedElementUtils
                .findMergedAnnotation(ex.getClass(), ResponseStatus.class)
                .code();
        return respond(status, ex.getMessage(), new HttpHeaders(), request);
    }

    // Spring Security turns these into 401 and 403, so pass them on untouched.
    @ExceptionHandler({AuthenticationException.class, AccessDeniedException.class})
    public void leaveToSpringSecurity(RuntimeException ex) {
        throw ex;
    }

    // Anything unexpected: log the details for us, and tell the client nothing about them.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        log.error("Unexpected error", ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR,
                "Something went wrong. Please try again later.", new HttpHeaders(), request);
    }

    // Validation failures: name every invalid field, so a form can show each message in place.
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode statusCode,
            WebRequest request) {
        // A field can break two rules at once. Sorting makes sure we always keep the same message.
        Map<String, String> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .sorted(Comparator.comparing(FieldError::getDefaultMessage))
                .collect(Collectors.toMap(
                        FieldError::getField,
                        FieldError::getDefaultMessage,
                        (first, second) -> first,
                        TreeMap::new));

        ApiError body = ApiError.of(
                HttpStatus.BAD_REQUEST, "Some fields are invalid", pathOf(request), fieldErrors);
        return new ResponseEntity<>(body, headers, HttpStatus.BAD_REQUEST);
    }

    // Every other built-in Spring MVC exception ends up here, for example malformed JSON.
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.valueOf(statusCode.value());
        return respond(status, messageFor(ex, body, status), headers, request);
    }

    private String messageFor(Exception ex, Object body, HttpStatus status) {
        ProblemDetail problem = null;
        if (body instanceof ProblemDetail given) {
            problem = given;
        } else if (ex instanceof ErrorResponse springError) {
            problem = springError.getBody();
        }
        return problem != null && problem.getDetail() != null
                ? problem.getDetail()
                : status.getReasonPhrase();
    }

    private ResponseEntity<Object> respond(
            HttpStatus status, String message, HttpHeaders headers, WebRequest request) {
        return new ResponseEntity<>(ApiError.of(status, message, pathOf(request)), headers, status);
    }

    private String pathOf(WebRequest request) {
        return ((ServletWebRequest) request).getRequest().getRequestURI();
    }
}