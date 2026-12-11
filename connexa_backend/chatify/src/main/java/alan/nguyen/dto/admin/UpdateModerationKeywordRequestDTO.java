package alan.nguyen.dto.admin;

import jakarta.validation.constraints.Size;

public record UpdateModerationKeywordRequestDTO(
        @Size(min = 1, max = 255, message = "Từ khóa phải từ 1 đến 255 ký tự")
        String keyword,

        String category,

        String severity,

        String matchMode
) {
}