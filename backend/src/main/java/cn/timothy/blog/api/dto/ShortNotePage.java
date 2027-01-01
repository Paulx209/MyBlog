package cn.timothy.blog.api.dto;

import java.util.List;

public record ShortNotePage(List<ShortNoteResponse> items, boolean hasMore) {
}
