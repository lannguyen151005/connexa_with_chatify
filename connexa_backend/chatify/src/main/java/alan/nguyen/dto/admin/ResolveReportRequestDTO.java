package alan.nguyen.dto.admin;

import alan.nguyen.common.ReportActionTaken;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResolveReportRequestDTO {

    @NotNull(message = "Biện pháp xử lý không được để trống")
    @Size(min = 1, message = "Phải chọn ít nhất một biện pháp xử lý")
    private List<ReportActionTaken> actionsTaken;

    private String resolutionNotes;

    /**
     * Thời hạn khóa tài khoản (áp dụng khi chọn hành động LOCK_USER).
     * Các giá trị hợp lệ: 3, 7, 30 (ngày). Nếu null => khóa vĩnh viễn.
     */
    private Integer lockDurationDays;
}
