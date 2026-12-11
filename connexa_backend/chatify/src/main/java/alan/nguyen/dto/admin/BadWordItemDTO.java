package alan.nguyen.dto.admin;

import java.util.UUID;

public record BadWordItemDTO(
        UUID id,
        String keyword,
        String severity,
        String category,
        String createdAt
) {
}