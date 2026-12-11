package alan.nguyen.controller.admin;

import alan.nguyen.common.ApiResponse;
import alan.nguyen.dto.admin.*;
import alan.nguyen.entity.ModerationKeyword;
import alan.nguyen.service.moderation.ModerationKeywordService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Controller quản lý từ khóa kiểm duyệt (Bad Words).
 * Tất cả API yêu cầu quyền ADMIN.
 */
@Path("/api/admin/system/bad-words")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed("ADMIN")
public class ModerationKeywordController {

    @Inject
    ModerationKeywordService keywordService;

    @Inject
    JsonWebToken jwt;

    /**
     * Lấy danh sách tất cả từ khóa kiểm duyệt.
     * Trả về định dạng tương thích với frontend BadWordSettings.
     */
    @GET
    public Response getBadWords() {
        List<ModerationKeyword> keywords = keywordService.getAllKeywords();

        List<BadWordItemDTO> words = keywords.stream()
                .map(k -> new BadWordItemDTO(
                        k.getId(),
                        k.getKeyword(),
                        k.getSeverity(),
                        k.getCategory(),
                        k.getCreatedAt() != null ? k.getCreatedAt().toString() : null
                ))
                .collect(Collectors.toList());

        BadWordSettingsResponse response = new BadWordSettingsResponse(
                words,
                keywordService.getAction(),
                List.of("POST", "COMMENT")
        );

        return Response.ok(ApiResponse.success("Lấy danh sách từ khóa thành công", response)).build();
    }

    /**
     * Thêm từ khóa kiểm duyệt mới.
     * Kiểm tra trùng sau chuẩn hóa, không cho từ khóa rỗng.
     */
    @POST
    public Response createKeyword(@Valid CreateModerationKeywordRequestDTO dto) {
        UUID adminId = UUID.fromString(jwt.getSubject());
        ModerationKeyword created = keywordService.createKeyword(
                dto.keyword(), dto.category(), dto.severity(), dto.matchMode(), adminId
        );

        return Response.status(Response.Status.CREATED)
                .entity(ApiResponse.success("Đã thêm từ khóa cấm thành công", toDTO(created)))
                .build();
    }

    /**
     * Cập nhật từ khóa kiểm duyệt theo ID.
     * Không cho cập nhật ID không tồn tại, kiểm tra trùng sau chuẩn hóa.
     */
    @PUT
    @Path("/{id}")
    public Response updateKeyword(@PathParam("id") UUID id,
                                  @Valid UpdateModerationKeywordRequestDTO dto) {
        ModerationKeyword updated = keywordService.updateKeyword(
                id, dto.keyword(), dto.category(), dto.severity(), dto.matchMode()
        );
        return Response.ok(ApiResponse.success("Đã cập nhật từ khóa cấm thành công", toDTO(updated))).build();
    }

    /**
     * Bật/tắt trạng thái từ khóa (soft deactivate).
     */
    @PATCH
    @Path("/{id}/status")
    public Response toggleStatus(@PathParam("id") UUID id,
                                 @Valid KeywordStatusToggleDTO dto) {
        keywordService.toggleStatus(id, dto.enabled());
        return Response.ok(ApiResponse.success(
                dto.enabled() ? "Đã kích hoạt từ khóa" : "Đã tắt từ khóa", null
        )).build();
    }

    /**
     * Cập nhật hành động xử lý toàn cục (FLAG_FOR_REVIEW / AUTO_HIDE).
     * Tương thích với endpoint PATCH /api/admin/system/bad-words/action của frontend.
     */
    @PATCH
    @Path("/action")
    public Response updateAction(java.util.Map<String, String> request) {
        String action = request.get("action");
        if (action == null || (!action.equals("FLAG_FOR_REVIEW") && !action.equals("AUTO_HIDE"))) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("Hành động không hợp lệ: FLAG_FOR_REVIEW hoặc AUTO_HIDE"))
                    .build();
        }
        if ("AUTO_HIDE".equals(action)) {
            return Response.status(Response.Status.NOT_IMPLEMENTED)
                    .entity(ApiResponse.error("AUTO_HIDE chưa được triển khai trong Giai đoạn 1.1; cấu hình vẫn là FLAG_FOR_REVIEW"))
                    .build();
        }
        return Response.ok(ApiResponse.success("Đã cập nhật hành động xử lý", keywordService.updateAction(action))).build();
    }

    /**
     * Xóa từ khóa kiểm duyệt theo ID (xóa vật lý).
     */
    @DELETE
    @Path("/{id}")
    public Response deleteKeyword(@PathParam("id") UUID id) {
        keywordService.deleteKeyword(id);
        return Response.ok(ApiResponse.success("Đã xóa từ khóa cấm thành công", null)).build();
    }

    private ModerationKeywordDTO toDTO(ModerationKeyword k) {
        return new ModerationKeywordDTO(
                k.getId(),
                k.getKeyword(),
                k.getNormalizedKeyword(),
                k.getCategory(),
                k.getSeverity(),
                k.getMatchMode(),
                k.isEnabled(),
                k.getCreatedBy(),
                k.getCreatedAt(),
                k.getUpdatedAt()
        );
    }
}
