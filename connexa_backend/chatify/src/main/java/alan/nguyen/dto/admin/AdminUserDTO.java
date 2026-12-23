package alan.nguyen.dto.admin;

import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminUserDTO {

    private UUID id;
    private String username;
    private String email;
    private String avatarUrl;
    private String role;
    private String status;
    private LocalDateTime createdAt;
    private UserMetrics metrics;
    private LockInfo lockInfo;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UserMetrics {
        private long postsCount;
        private long friendsCount;
        private long violationsCount;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class LockInfo {
        private boolean isLocked;
        private String reason;
        private String lockedAt;
        private String lockedUntil;
        private String lockedBy;
    }
}