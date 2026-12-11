package edu.cit.sertipiko.exception;

import edu.cit.sertipiko.dto.ApiError;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Errors raised outside controllers (for example inside a servlet filter) are forwarded to
 * /error. This answers with the same JSON shape as {@link GlobalExceptionHandler} instead of
 * Spring Boot's default body, and never includes exception messages or stack traces.
 */
@RestController
public class JsonErrorController implements ErrorController {

    @RequestMapping("/error")
    public ResponseEntity<ApiError> error(HttpServletRequest request) {
        Object code = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        HttpStatus status = HttpStatus.resolve(code instanceof Integer i ? i : 500);
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        String message = switch (status) {
            case BAD_REQUEST -> "The request is invalid.";
            case UNAUTHORIZED -> "You need to sign in to access this resource.";
            case FORBIDDEN -> "You do not have permission to access this resource.";
            case NOT_FOUND -> "Not found.";
            default -> status.is5xxServerError() ? "Something went wrong. Please try again." : status.getReasonPhrase();
        };
        return ResponseEntity.status(status).body(ApiError.of(status.value(), message));
    }
}
