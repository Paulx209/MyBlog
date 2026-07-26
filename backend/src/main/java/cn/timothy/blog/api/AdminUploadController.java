package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.UploadedFileResponse;
import cn.timothy.blog.logging.SecurityEventLogger;
import cn.timothy.blog.service.BlogException;
import cn.timothy.blog.service.UploadService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin/uploads")
public class AdminUploadController {

    private final UploadService uploadService;
    private final SecurityEventLogger securityEventLogger;

    public AdminUploadController(UploadService uploadService, SecurityEventLogger securityEventLogger) {
        this.uploadService = uploadService;
        this.securityEventLogger = securityEventLogger;
    }

    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    UploadedFileResponse uploadImage(
        @RequestPart("file") MultipartFile file,
        HttpServletRequest request
    ) {
        try {
            return uploadService.uploadImage(file);
        } catch (BlogException ex) {
            if (ex.getStatus().is5xxServerError()) {
                securityEventLogger.uploadFailed(request, ex.getCode(), fileSize(file), contentType(file));
            } else {
                securityEventLogger.uploadRejected(request, ex.getCode(), fileSize(file), contentType(file));
            }
            throw ex;
        } catch (RuntimeException ex) {
            securityEventLogger.uploadFailed(
                request,
                ex.getClass().getSimpleName(),
                fileSize(file),
                contentType(file)
            );
            throw ex;
        }
    }

    private long fileSize(MultipartFile file) {
        return file == null ? -1L : file.getSize();
    }

    private String contentType(MultipartFile file) {
        return file == null ? null : file.getContentType();
    }
}
