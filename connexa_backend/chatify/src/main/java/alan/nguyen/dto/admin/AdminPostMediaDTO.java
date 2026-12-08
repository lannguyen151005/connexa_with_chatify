package alan.nguyen.dto.admin;

import alan.nguyen.common.PostMediaType;
import alan.nguyen.entity.PostMedia;

import java.util.UUID;

public record AdminPostMediaDTO(
        UUID id,
        String url,
        PostMediaType type,
        int displayOrder
) {
    public static AdminPostMediaDTO fromEntity(PostMedia media) {
        return new AdminPostMediaDTO(
                media.getId(),
                media.getMedia_url(),
                media.getMedia_type(),
                media.getDisplay_order()
        );
    }
}
