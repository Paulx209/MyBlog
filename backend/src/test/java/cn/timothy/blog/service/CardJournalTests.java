package cn.timothy.blog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import cn.timothy.blog.domain.PresenceMinute;
import cn.timothy.blog.repository.PresenceMinuteRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class CardJournalTests {
    @Test
    void journalGroupsOnlyAdjacentSamplesWithinBeijingDay() {
        var minutes = mock(PresenceMinuteRepository.class);
        var journal = new ActivityJournal(Clock.fixed(Instant.parse("2026-01-01T16:02:00Z"), ZoneOffset.UTC), minutes);
        var midnight = LocalDate.of(2026, 1, 2).atStartOfDay();
        when(minutes.findByObservedMinuteGreaterThanEqualAndObservedMinuteLessThanOrderByObservedMinute(
            midnight, midnight.plusDays(1))).thenReturn(List.of(
                new PresenceMinute(midnight, "browse"), new PresenceMinute(midnight.plusMinutes(1), "browse"),
                new PresenceMinute(midnight.plusMinutes(4), "browse"), new PresenceMinute(midnight.plusMinutes(5), "other")
            ));
        assertThat(journal.day(0).spans()).containsExactly(new ActivityJournal.Span(0, 2, "browse"),
            new ActivityJournal.Span(4, 5, "browse"), new ActivityJournal.Span(5, 6, "other"));
        journal.purge();
        verify(minutes).deleteExpired(midnight.minusDays(6));
    }
}
