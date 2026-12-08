package alan.nguyen.dto.admin;

import alan.nguyen.common.SystemRole;

import java.util.UUID;

public record AdminPostAuthorDTO(
        UUID id,
        String username,
        String avatarUrl,
        SystemRole role
) {
}
