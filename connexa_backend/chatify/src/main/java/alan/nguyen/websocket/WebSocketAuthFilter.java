package alan.nguyen.websocket;

import io.quarkus.vertx.web.RouteFilter;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class WebSocketAuthFilter {

    @RouteFilter(10000)
    public void addTokenToHeader(RoutingContext rc) {

        String token = rc.request().getParam("token");

        String path = rc.request().path();

        boolean isWebSocketEndpoint =
                path.startsWith("/chat/") ||
                        path.equals("/ws/notifications");

        if (token != null && isWebSocketEndpoint) {

            rc.request().headers().add(
                    "Authorization",
                    "Bearer " + token
            );
        }

        rc.next();
    }
}