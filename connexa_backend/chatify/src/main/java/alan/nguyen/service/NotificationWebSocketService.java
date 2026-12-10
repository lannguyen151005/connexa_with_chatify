package alan.nguyen.service;

import alan.nguyen.dto.connexa.nortification.NotificationCreatedEvent;
import alan.nguyen.websocket.NotificationConnectionRegistry;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.quarkus.websockets.next.OpenConnections;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.inject.Inject;

import java.util.Map;
import java.util.UUID;

@ApplicationScoped
public class NotificationWebSocketService {

    @Inject
    OpenConnections connections;

    @Inject
    NotificationConnectionRegistry registry;

    @Inject
    ObjectMapper objectMapper;

    public void onNotificationCreated(
            @Observes(during = TransactionPhase.AFTER_SUCCESS)
            NotificationCreatedEvent event
    ) {

        UUID receiverId = event.getReceiverId();

        try {

            String json = objectMapper.writeValueAsString(
                    Map.of(
                            "type", "NEW_NOTIFICATION",
                            "data", event.getNotification()
                    )
            );

            connections.forEach(connection -> {

                UUID connectedUserId =
                        registry.getUserId(connection.id());

                if (receiverId.equals(connectedUserId)) {

                    try {
                        connection.sendTextAndAwait(json);
                    } catch (Exception e) {
                        System.err.println(
                                "Notification send error: "
                                        + e.getMessage()
                        );
                    }
                }
            });

        } catch (Exception e) {

            System.err.println(
                    "Notification serialization error: "
                            + e.getMessage()
            );
        }
    }
}