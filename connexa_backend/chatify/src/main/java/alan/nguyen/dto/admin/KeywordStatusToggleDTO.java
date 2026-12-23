package alan.nguyen.dto.admin;

import jakarta.validation.constraints.NotNull;

public record KeywordStatusToggleDTO(
        @NotNull(message = "Trạng thái không được để trống")
        boolean enabled
) {
}