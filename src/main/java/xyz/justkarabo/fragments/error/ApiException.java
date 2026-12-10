package xyz.justkarabo.fragments.error;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** An error rendered as an RFC 9457 problem document by {@link ApiExceptionHandler}. */
public class ApiException extends ErrorResponseException {

    private final HttpHeaders responseHeaders;

    private ApiException(HttpStatus status, String detail, HttpHeaders responseHeaders) {
        super(status, ProblemDetail.forStatusAndDetail(status, detail), null);
        this.responseHeaders = responseHeaders;
    }

    @Override
    public HttpHeaders getHeaders() {
        return responseHeaders;
    }

    public static ApiException badRequest(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, detail, new HttpHeaders());
    }

    public static ApiException unauthorized(String detail) {
        return new ApiException(HttpStatus.UNAUTHORIZED, detail, new HttpHeaders());
    }

    public static ApiException notFound(String detail) {
        return new ApiException(HttpStatus.NOT_FOUND, detail, new HttpHeaders());
    }

    public static ApiException conflict(String detail) {
        return new ApiException(HttpStatus.CONFLICT, detail, new HttpHeaders());
    }

    public static ApiException tooManyRequests(long retryAfterSeconds) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many failed sign-in attempts. Try again later.", headers);
    }
}
