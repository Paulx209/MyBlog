package cn.timothy.blog.service;

import org.springframework.web.multipart.MultipartFile;

public interface StorageService {

    StoredFile saveImage(MultipartFile file);
}
