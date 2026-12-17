package cn.timothy.blog.service;

import org.springframework.http.HttpStatus;

public class BlogException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public BlogException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public BlogException(HttpStatus status, String code, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public static BlogException notFound(String message) {
        return new BlogException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }

    public static BlogException conflict(String message) {
        return new BlogException(HttpStatus.CONFLICT, "CONFLICT", message);
    }

    public static BlogException badRequest(String message) {
        return new BlogException(HttpStatus.BAD_REQUEST, "BAD_REQUEST", message);
    }

    public static BlogException badRequest(String code, String message) {
        return new BlogException(HttpStatus.BAD_REQUEST, code, message);
    }

    public static BlogException tooManyRequests(String message) {
        return new BlogException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", message);
    }
}
