package alan.nguyen.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Từ khóa kiểm duyệt lưu trong cơ sở dữ liệu.
 * Quản lý động bởi Admin qua API, dùng cho ModerationKeywordFilter.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "moderation_keywords")
public class ModerationKeyword {

    public enum MatchMode {
        ACCENT_INSENSITIVE, // Bỏ dấu khi khớp (mặc định)
        ACCENT_SENSITIVE,   // Giữ dấu khi khớp
        REVIEW_ONLY         // Chỉ gắn cờ, không tự động xử lý
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "keyword", nullable = false, length = 255)
    private String keyword;

    @Column(name = "normalized_keyword", nullable = false, length = 255)
    private String normalizedKeyword;

    @Column(name = "category", nullable = false, length = 100)
    private String category;

    @Column(name = "severity", nullable = false, length = 20)
    private String severity;

    @Column(name = "enabled", nullable = false)
    @Builder.Default
    private boolean enabled = true;

    @Column(name = "match_mode", nullable = false, length = 30)
    @Builder.Default
    private String matchMode = MatchMode.ACCENT_INSENSITIVE.name();

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = LocalDateTime.now();
        }
        if (this.severity == null || this.severity.isBlank()) {
            this.severity = "HIGH";
        }
        if (this.category == null || this.category.isBlank()) {
            this.category = "OTHER";
        }
        if (this.matchMode == null || this.matchMode.isBlank()) {
            this.matchMode = MatchMode.ACCENT_INSENSITIVE.name();
        }
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
