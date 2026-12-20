package io.github.romanigda.gym_spring.web.error;

import io.github.romanigda.gym_spring.exception.AccessDeniedException;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.exception.DuplicateEntityException;
import io.github.romanigda.gym_spring.exception.EntityNotFoundException;
import io.github.romanigda.gym_spring.exception.ValidationException;
import io.github.romanigda.gym_spring.web.dto.ApiError;
import io.github.romanigda.gym_spring.web.filter.RestRequestLoggingFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;

@RestControllerAdvice
public class RestExceptionHandler extends ResponseEntityExceptionHandler {
    public static final String BASIC_CHALLENGE = "Basic realm=\"gym\", charset=\"UTF-8\"";
    private static final Logger log = LoggerFactory.getLogger(RestExceptionHandler.class);

    @ExceptionHandler({AuthenticationException.class, org.springframework.security.core.AuthenticationException.class})
    ResponseEntity<Object> unauthorized(HttpServletRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.WWW_AUTHENTICATE, BASIC_CHALLENGE);
        return error(HttpStatus.UNAUTHORIZED, "Authentication failed", headers, List.of(), request);
    }

    @ExceptionHandler({AccessDeniedException.class, org.springframework.security.access.AccessDeniedException.class})
    ResponseEntity<Object> forbidden(HttpServletRequest request) {
        return error(HttpStatus.FORBIDDEN, "Access denied", new HttpHeaders(), List.of(), request);
    }

    @ExceptionHandler(ValidationException.class)
    ResponseEntity<Object> invalidRequest(HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "Invalid request data", new HttpHeaders(), List.of(), request);
    }

    @ExceptionHandler(EntityNotFoundException.class)
    ResponseEntity<Object> notFound(HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, "Requested resource was not found", new HttpHeaders(), List.of(), request);
    }

    @ExceptionHandler({DuplicateEntityException.class, org.hibernate.exception.ConstraintViolationException.class})
    ResponseEntity<Object> conflict(HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "Account creation conflict", new HttpHeaders(), List.of(), request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> unexpected(Exception exception, HttpServletRequest request) {
        log.error("Unhandled REST error of type {}", exception.getClass().getSimpleName());
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "An internal error occurred",
                new HttpHeaders(), List.of(), request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body, HttpHeaders headers,
                                                              HttpStatusCode status, WebRequest request) {
        var webRequest = (ServletWebRequest) request;
        if (webRequest.getResponse() != null
                && webRequest.getResponse().isCommitted()) {
            return null;
        }

        List<String> fields = exception instanceof MethodArgumentNotValidException invalid
                ? invalid.getBindingResult().getFieldErrors().stream().map(FieldError::getField).distinct().sorted().toList()
                : List.of();
        HttpStatus knownStatus = HttpStatus.resolve(status.value());
        String message = knownStatus == null ? "Request failed" : knownStatus.getReasonPhrase();
        return error(status, message, headers, fields, webRequest.getRequest());
    }

    private ResponseEntity<Object> error(HttpStatusCode status, String message, HttpHeaders headers,
                                         List<String> fields, HttpServletRequest request) {
        request.setAttribute(RestRequestLoggingFilter.RESPONSE_MESSAGE, message);
        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.addAll(headers);
        responseHeaders.setCacheControl(CacheControl.noStore());
        return new ResponseEntity<>(new ApiError(message, MDC.get(RestRequestLoggingFilter.TRANSACTION_ID), fields),
                responseHeaders, status);
    }
}
