package alan.nguyen.exception;

import alan.nguyen.common.ApiResponse;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class DuplicateModerationKeywordMapper implements ExceptionMapper<DuplicateModerationKeywordException> {
    @Override
    public Response toResponse(DuplicateModerationKeywordException exception) {
        return Response.status(Response.Status.CONFLICT)
                .type(MediaType.APPLICATION_JSON)
                .entity(ApiResponse.error(exception.getMessage()))
                .build();
    }
}
