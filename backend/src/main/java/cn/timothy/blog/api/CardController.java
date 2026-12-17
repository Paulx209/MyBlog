package cn.timothy.blog.api;

import cn.timothy.blog.service.ActivityJournal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/presence")
public class CardController {
    private final ActivityJournal journal;

    public CardController(ActivityJournal journal) {
        this.journal = journal;
    }

    @GetMapping("/day")
    ActivityJournal.Day day(@RequestParam(defaultValue = "0") int daysAgo) {
        return journal.day(daysAgo);
    }
}
