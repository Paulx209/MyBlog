package cn.timothy.blog.api.dto;

import jakarta.validation.constraints.NotBlank;
import org.hibernate.validator.constraints.CodePointLength;

public record ShortNoteRequest(
    @NotBlank @CodePointLength(max = 500) String content
) {
    public ShortNoteRequest {
        if (content != null) {
            content = content.replace("\r\n", "\n").replace('\r', '\n').strip();
        }
    }
}
