package cn.timothy.blog.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "presence_status_snapshot")
public class PresenceStatusSnapshot {

    @Id
    private Long id;

    @Column(name = "last_seen_at")
    private LocalDateTime lastSeenAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    @Column(name = "share_music", nullable = false)
    private boolean shareMusic;

    public boolean isShareMusic() { return shareMusic; }
    public void setShareMusic(boolean shareMusic) { this.shareMusic = shareMusic; }

    @OneToMany(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PresenceActivity> activities = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDateTime getLastSeenAt() {
        return lastSeenAt;
    }

    public void setLastSeenAt(LocalDateTime lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public List<PresenceActivity> getActivities() {
        return activities;
    }

    public void replaceActivities(List<PresenceActivity> nextActivities) {
        activities.clear();
        for (PresenceActivity activity : nextActivities) {
            activity.setSnapshot(this);
            activities.add(activity);
        }
    }
}
