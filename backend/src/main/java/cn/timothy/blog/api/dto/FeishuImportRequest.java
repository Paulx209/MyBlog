package cn.timothy.blog.api.dto;

import jakarta.validation.constraints.NotBlank;

public record FeishuImportRequest(
    @NotBlank(message = "飞书文档 URL 不能为空")
    String feishuUrl,
    Long categoryId
) {}
