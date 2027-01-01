package cn.timothy.blog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "short_notes")
public class ShortNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // H2 counts UTF-16 units. A 500-code-point note may need 1,000 of them.
    @Column(nullable = false, length = 1000)
    private String content;

    @Column(name = "published_at", nullable = false, updatable = false)
    private LocalDateTime publishedAt;

    protected ShortNote() {
    }

    public ShortNote(String content, LocalDateTime publishedAt) {
        this.content = content;
        this.publishedAt = publishedAt;
    }

    public Long getId() {
        return id;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }
}
