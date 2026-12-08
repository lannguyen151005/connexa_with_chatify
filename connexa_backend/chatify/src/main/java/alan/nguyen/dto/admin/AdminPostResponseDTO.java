package alan.nguyen.dto.admin;

import alan.nguyen.common.PostPrivacy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record AdminPostResponseDTO(
        UUID id,
        AdminPostAuthorDTO author,
        String content,
        PostPrivacy visibility,
        List<AdminPostMediaDTO> media,
        List<String> hashtags,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean isPinned,
        boolean isEdited,
        AdminPostMetricsDTO metrics
) {
}
