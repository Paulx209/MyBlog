package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.ShortNotePage;
import cn.timothy.blog.api.dto.ShortNoteRequest;
import cn.timothy.blog.api.dto.ShortNoteResponse;
import cn.timothy.blog.domain.ShortNote;
import cn.timothy.blog.repository.ShortNoteRepository;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ShortNoteService {

    private final ShortNoteRepository notes;

    public ShortNoteService(ShortNoteRepository notes) {
        this.notes = notes;
    }

    public ShortNotePage list(long before) {
        var page = notes.findByIdLessThanOrderByIdDesc(before, PageRequest.of(0, 20));
        return new ShortNotePage(page.map(this::response).getContent(), page.hasNext());
    }

    @Transactional
    public ShortNoteResponse publish(ShortNoteRequest request) {
        var now = LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0);
        return response(notes.save(new ShortNote(request.content(), now)));
    }

    @Transactional
    public ShortNoteResponse update(long id, ShortNoteRequest request) {
        ShortNote note = find(id);
        note.setContent(request.content());
        return response(note);
    }

    @Transactional
    public void delete(long id) {
        notes.delete(find(id));
    }

    private ShortNote find(long id) {
        return notes.findById(id).orElseThrow(() -> BlogException.notFound("随笔不存在"));
    }

    private ShortNoteResponse response(ShortNote note) {
        return new ShortNoteResponse(note.getId(), note.getContent(), note.getPublishedAt());
    }
}
