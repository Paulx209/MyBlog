package cn.timothy.blog.service;

import org.springframework.web.multipart.MultipartFile;

public interface StorageService {

    StoredFile saveImage(MultipartFile file);

    /** Local filesystem readiness or availability of unexpired cloud credentials; not a cloud write probe. */
    boolean isReady();
}
