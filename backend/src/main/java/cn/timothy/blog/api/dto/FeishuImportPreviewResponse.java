package cn.timothy.blog.api.dto;

import java.util.List;

public record FeishuImportPreviewResponse(
    String title,
    String slug,
    String summary,
    String contentMarkdown,
    String coverUrl,
    List<FeishuImportWarning> warnings
) {}
