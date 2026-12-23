package alan.nguyen.websocket;

import io.quarkus.security.Authenticated;
import io.quarkus.websockets.next.*;
import jakarta.inject.Inject;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.UUID;

@WebSocket(path = "/ws/notifications")
@Authenticated
public class NotificationWebSocket {

    @Inject
    JsonWebToken jwt;

    @Inject
    NotificationConnectionRegistry registry;

    @OnOpen
    public void onOpen(WebSocketConnection connection) {
        UUID userId = UUID.fromString(jwt.getSubject());

        registry.register(connection, userId);

        System.out.println(
                "Notification connected: " + userId
        );
    }

    @OnClose
    public void onClose(WebSocketConnection connection) {

        UUID userId = registry.getUserId(connection.id());

        registry.unregister(connection.id());

        System.out.println(
                "Notification disconnected: " + userId
        );
    }
}