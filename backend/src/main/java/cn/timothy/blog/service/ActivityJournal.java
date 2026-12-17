package cn.timothy.blog.service;

import cn.timothy.blog.domain.PresenceMinute;
import cn.timothy.blog.repository.PresenceMinuteRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityJournal {
    static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");
    private final Clock clock;
    private final PresenceMinuteRepository minutes;

    public record Span(int start, int end, String category) {}
    public record Day(LocalDate date, List<Span> spans) {}

    public ActivityJournal(Clock clock, PresenceMinuteRepository minutes) {
        this.clock = clock.withZone(BEIJING);
        this.minutes = minutes;
    }

    // One sample per minute, never infer activity between missing heartbeats.
    @Transactional
    public void record(String type) {
        String category = switch (type) {
            case "IDEA", "WEBSTORM", "PYCHARM", "VSCODE", "CURSOR", "CODEX",
                "WINDOWS_TERMINAL", "CMD", "TERMINAL", "POWERSHELL" -> "code";
            case "CHROME", "EDGE", "BROWSER" -> "browse";
            case "FEISHU", "WECHAT" -> "chat";
            default -> "other";
        };
        minutes.save(new PresenceMinute(LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES), category));
    }

    @Transactional(readOnly = true)
    public Day day(int daysAgo) {
        if (daysAgo < 0 || daysAgo > 6) throw BlogException.badRequest("只能查看最近七天");
        LocalDate date = LocalDate.now(clock).minusDays(daysAgo);
        List<Span> spans = new ArrayList<>();
        for (var sample : minutes.findByObservedMinuteGreaterThanEqualAndObservedMinuteLessThanOrderByObservedMinute(
                date.atStartOfDay(), date.plusDays(1).atStartOfDay())) {
            int at = sample.getObservedMinute().toLocalTime().toSecondOfDay() / 60;
            int last = spans.size() - 1;
            if (last >= 0 && spans.get(last).end() == at && spans.get(last).category().equals(sample.getCategory())) {
                spans.set(last, new Span(spans.get(last).start(), at + 1, sample.getCategory()));
            } else {
                spans.add(new Span(at, at + 1, sample.getCategory()));
            }
        }
        return new Day(date, spans);
    }

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Shanghai")
    @Transactional
    public void purge() {
        minutes.deleteExpired(LocalDate.now(clock).minusDays(6).atStartOfDay());
    }
}
