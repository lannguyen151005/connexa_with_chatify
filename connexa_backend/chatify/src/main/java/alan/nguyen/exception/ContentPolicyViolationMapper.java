package alan.nguyen.exception;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.Map;

@Provider
public class ContentPolicyViolationMapper implements ExceptionMapper<ContentPolicyViolationException> {
    @Override
    public Response toResponse(ContentPolicyViolationException exception) {
        return Response.status(422)
                .type(MediaType.APPLICATION_JSON)
                .entity(Map.of(
                        "success", false,
                        "code", "CONTENT_POLICY_VIOLATION",
                        "message", exception.getMessage(),
                        "data", Map.of("category", exception.getCategory())
                ))
                .build();
    }
}
