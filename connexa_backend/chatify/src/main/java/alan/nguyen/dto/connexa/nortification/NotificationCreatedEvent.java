package alan.nguyen.dto.connexa.nortification;

import alan.nguyen.dto.connexa.nortification.NotificationRealtimeDTO;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.UUID;

@Getter
@AllArgsConstructor
public class NotificationCreatedEvent {

    private UUID receiverId;

    private NotificationRealtimeDTO notification;
}