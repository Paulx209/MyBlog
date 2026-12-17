package cn.timothy.blog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "presence_minutes")
public class PresenceMinute {
    @Id
    @Column(name = "observed_minute")
    private LocalDateTime observedMinute;

    @Column(nullable = false, length = 16)
    private String category;

    protected PresenceMinute() {}

    public PresenceMinute(LocalDateTime observedMinute, String category) {
        this.observedMinute = observedMinute;
        this.category = category;
    }

    public LocalDateTime getObservedMinute() { return observedMinute; }
    public String getCategory() { return category; }
}
