package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.FeishuImportPreviewResponse;
import cn.timothy.blog.api.dto.FeishuImportRequest;
import cn.timothy.blog.api.dto.PostDetailResponse;
import cn.timothy.blog.service.FeishuImportService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@RestController
@ConditionalOnProperty(prefix = "blog.feishu", name = "enabled", havingValue = "true")
@RequestMapping("/api/admin/import")
public class AdminFeishuImportController {

    private final FeishuImportService feishuImportService;

    public AdminFeishuImportController(FeishuImportService feishuImportService) {
        this.feishuImportService = feishuImportService;
    }

    @PostMapping("/feishu/preview")
    public FeishuImportPreviewResponse preview(@Valid @RequestBody FeishuImportRequest request) {
        return feishuImportService.previewImport(request.feishuUrl());
    }

    @PostMapping("/feishu/confirm")
    public PostDetailResponse confirm(@Valid @RequestBody FeishuImportRequest request) {
        return feishuImportService.confirmImport(request);
    }
}
