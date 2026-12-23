package alan.nguyen.dto.admin;

import java.time.LocalDateTime;
import java.util.UUID;

public record ModerationKeywordDTO(
        UUID id,
        String keyword,
        String normalizedKeyword,
        String category,
        String severity,
        String matchMode,
        boolean enabled,
        UUID createdBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}