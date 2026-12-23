package alan.nguyen.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateModerationKeywordRequestDTO(
        @NotBlank(message = "Từ khóa không được để trống")
        @Size(min = 1, max = 255, message = "Từ khóa phải từ 1 đến 255 ký tự")
        String keyword,

        @NotBlank(message = "Danh mục không được để trống")
        String category,

        @NotBlank(message = "Mức độ nghiêm trọng không được để trống")
        String severity,

        String matchMode
) {
}