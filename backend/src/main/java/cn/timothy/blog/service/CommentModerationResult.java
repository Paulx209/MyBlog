package cn.timothy.blog.service;

public record CommentModerationResult(
    String verdict,
    String riskLevel,
    String reason,
    String provider
) {
    static CommentModerationResult review(String reason, String provider) {
        return new CommentModerationResult("REVIEW", "UNKNOWN", reason, provider);
    }
}
