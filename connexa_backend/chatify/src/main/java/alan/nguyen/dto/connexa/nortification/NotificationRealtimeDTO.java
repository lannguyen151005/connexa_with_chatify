package alan.nguyen.dto.connexa.nortification;

import alan.nguyen.common.NortificationType;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class NotificationRealtimeDTO {

    public UUID id;
    public UUID actorId;
    public String actorName;
    public String actorAvatar;

    public NortificationType type;

    public UUID postId;
    public UUID commentId;
    public String message;

    public boolean isRead;
    public LocalDateTime createdAt;
}
