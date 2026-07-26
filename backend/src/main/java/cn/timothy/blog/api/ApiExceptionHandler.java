package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.ErrorResponse;
import cn.timothy.blog.logging.LogSanitizer;
import cn.timothy.blog.logging.SecurityEventLogger;
import cn.timothy.blog.service.BlogException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private final SecurityEventLogger securityEventLogger;

    public ApiExceptionHandler(SecurityEventLogger securityEventLogger) {
        this.securityEventLogger = securityEventLogger;
    }

    @ExceptionHandler(BlogException.class)
    ResponseEntity<ErrorResponse> handleBlogException(BlogException ex, HttpServletRequest request) {
        if (ex.getStatus().is5xxServerError()) {
            LOGGER.error(
                "event=API_FAILURE method={} path={} code={} exception={}",
                LogSanitizer.value(request.getMethod(), 12, "UNKNOWN"),
                LogSanitizer.path(request.getRequestURI()),
                LogSanitizer.value(ex.getCode(), 80, "UNKNOWN"),
                ex.getClass().getSimpleName(),
                ex
            );
        }
        return ResponseEntity
            .status(ex.getStatus())
            .body(new ErrorResponse(ex.getCode(), ex.getMessage(), LocalDateTime.now()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
            .findFirst()
            .map(error -> error.getField() + " " + error.getDefaultMessage())
            .orElse("请求参数不合法");
        return ResponseEntity
            .badRequest()
            .body(new ErrorResponse("VALIDATION_FAILED", message, LocalDateTime.now()));
    }

    @ExceptionHandler(BadCredentialsException.class)
    ResponseEntity<ErrorResponse> handleBadCredentials() {
        return ResponseEntity
            .status(HttpStatus.UNAUTHORIZED)
            .body(new ErrorResponse("BAD_CREDENTIALS", "用户名或密码错误", LocalDateTime.now()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ErrorResponse> handleMaxUploadSize(HttpServletRequest request) {
        securityEventLogger.uploadRejected(request, "MAX_UPLOAD_SIZE", -1L, request.getContentType());
        return ResponseEntity
            .badRequest()
            .body(new ErrorResponse("BAD_REQUEST", "图片不能超过 5MB", LocalDateTime.now()));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        LOGGER.error(
            "event=API_UNHANDLED method={} path={} exception={}",
            LogSanitizer.value(request.getMethod(), 12, "UNKNOWN"),
            LogSanitizer.path(request.getRequestURI()),
            ex.getClass().getSimpleName(),
            ex
        );
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(new ErrorResponse("INTERNAL_ERROR", "服务器暂时无法处理请求", LocalDateTime.now()));
    }
}
