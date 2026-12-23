package alan.nguyen.dto.admin;

import java.util.List;

public record BadWordSettingsResponse(
        List<BadWordItemDTO> words,
        String action,
        List<String> scope
) {
}