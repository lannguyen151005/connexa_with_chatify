
package alan.nguyen.websocket;

import io.quarkus.websockets.next.WebSocketConnection;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class NotificationConnectionRegistry {

    private final Map<String, UUID> connections =
            new ConcurrentHashMap<>();

    private final Map<UUID, Set<WebSocketConnection>> userConnections =
            new ConcurrentHashMap<>();

    public void register(
            WebSocketConnection connection,
            UUID userId
    ) {
        connections.put(connection.id(), userId);

        userConnections.computeIfAbsent(
                userId,
                key -> ConcurrentHashMap.newKeySet()
        ).add(connection);

        System.out.println(
                "Registered WebSocket for user: " + userId
        );
    }

    public void unregister(String connectionId) {
        UUID userId = connections.remove(connectionId);

        if (userId == null) {
            return;
        }

        Set<WebSocketConnection> sockets =
                userConnections.get(userId);

        if (sockets != null) {
            sockets.removeIf(
                    socket -> socket.id().equals(connectionId)
            );

            if (sockets.isEmpty()) {
                userConnections.remove(userId, sockets);
            }
        }

        System.out.println(
                "Unregistered WebSocket for user: " + userId
        );
    }

    public UUID getUserId(String connectionId) {
        return connections.get(connectionId);
    }

    public void sendToUser(UUID userId, String message) {

        Set<WebSocketConnection> sockets =
                userConnections.get(userId);

        if (sockets == null || sockets.isEmpty()) {
            System.out.println(
                    "User is not connected: " + userId
            );
            return;
        }

        for (WebSocketConnection socket : sockets) {
            socket.sendText(message)
                    .subscribe()
                    .with(
                            ignored -> System.out.println(
                                    "Notification sent to: " + userId
                            ),
                            error -> System.err.println(
                                    "Cannot send notification: "
                                            + error.getMessage()
                            )
                    );
        }
    }
}
