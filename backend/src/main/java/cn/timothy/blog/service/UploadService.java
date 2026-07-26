package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.UploadedFileResponse;
import cn.timothy.blog.domain.UploadedFile;
import cn.timothy.blog.repository.UploadedFileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UploadService {

    private final StorageService storageService;
    private final UploadedFileRepository uploadedFileRepository;

    public UploadService(StorageService storageService, UploadedFileRepository uploadedFileRepository) {
        this.storageService = storageService;
        this.uploadedFileRepository = uploadedFileRepository;
    }

    @Transactional
    public UploadedFileResponse uploadImage(MultipartFile file) {
        StoredFile storedFile = storageService.saveImage(file);
        UploadedFile uploadedFile = new UploadedFile();
        uploadedFile.setOriginalFilename(storedFile.originalFilename());
        uploadedFile.setStoredFilename(storedFile.storedFilename());
        uploadedFile.setStorageKey(storedFile.storageKey());
        uploadedFile.setPublicUrl(storedFile.publicUrl());
        uploadedFile.setContentType(storedFile.contentType());
        uploadedFile.setSizeBytes(storedFile.size());
        return toResponse(uploadedFileRepository.save(uploadedFile));
    }

    private UploadedFileResponse toResponse(UploadedFile file) {
        return new UploadedFileResponse(
            file.getId(),
            file.getPublicUrl(),
            file.getOriginalFilename(),
            file.getContentType(),
            file.getSizeBytes()
        );
    }
}
