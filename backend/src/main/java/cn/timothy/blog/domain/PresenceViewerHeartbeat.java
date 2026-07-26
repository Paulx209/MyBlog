package cn.timothy.blog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "presence_viewer_heartbeats")
public class PresenceViewerHeartbeat {

    @Id
    @Column(name = "visitor_id", length = 96)
    private String visitorId;

    @Column(name = "last_seen_at", nullable = false)
    private LocalDateTime lastSeenAt;

    public String getVisitorId() {
        return visitorId;
    }

    public void setVisitorId(String visitorId) {
        this.visitorId = visitorId;
    }

    public LocalDateTime getLastSeenAt() {
        return lastSeenAt;
    }

    public void setLastSeenAt(LocalDateTime lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
    }
}
