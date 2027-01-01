package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.ShortNotePage;
import cn.timothy.blog.api.dto.ShortNoteRequest;
import cn.timothy.blog.api.dto.ShortNoteResponse;
import cn.timothy.blog.service.BlogException;
import cn.timothy.blog.service.ShortNoteService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ShortNoteController {

    private final ShortNoteService notes;

    public ShortNoteController(ShortNoteService notes) {
        this.notes = notes;
    }

    @GetMapping("/notes")
    ShortNotePage list(@RequestParam(required = false) String before) {
        return notes.list(before == null ? Long.MAX_VALUE : noteId(before));
    }

    @PostMapping("/admin/notes")
    ShortNoteResponse publish(@Valid @RequestBody ShortNoteRequest request) {
        return notes.publish(request);
    }

    @PutMapping("/admin/notes/{id}")
    ShortNoteResponse update(@PathVariable String id, @Valid @RequestBody ShortNoteRequest request) {
        return notes.update(noteId(id), request);
    }

    @DeleteMapping("/admin/notes/{id}")
    void delete(@PathVariable String id) {
        notes.delete(noteId(id));
    }

    private long noteId(String value) {
        try {
            long id = Long.parseLong(value);
            if (id > 0) return id;
        } catch (NumberFormatException ignored) {
            // Malformed and out-of-range cursors are both invalid input.
        }
        throw BlogException.badRequest("随笔编号无效");
    }
}
