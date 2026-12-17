package cn.timothy.blog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "presence_activities")
public class PresenceActivity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "snapshot_id", nullable = false)
    private PresenceStatusSnapshot snapshot;

    @Column(name = "activity_type", nullable = false, length = 48)
    private String type;

    @Column(nullable = false, length = 160)
    private String label;

    @Column(length = 160)
    private String detail;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    @Column(columnDefinition = "TEXT", length = 32768)
    private String artwork;

    public String getArtwork() { return artwork; }
    public void setArtwork(String artwork) { this.artwork = artwork; }

    public Long getId() {
        return id;
    }

    public PresenceStatusSnapshot getSnapshot() {
        return snapshot;
    }

    public void setSnapshot(PresenceStatusSnapshot snapshot) {
        this.snapshot = snapshot;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
