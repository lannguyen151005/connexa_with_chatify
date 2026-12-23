package alan.nguyen.dto.connexa.friendship;

import alan.nguyen.entity.Friendship;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FriendshipRequestItemDTO {

    private UUID id;

    private UUID senderId;

    private String username;

    private String avatarUrl;

    private LocalDateTime createdAt;

    public static FriendshipRequestItemDTO from(Friendship friendship) {

        return FriendshipRequestItemDTO.builder()
                .id(friendship.getId())
                .senderId(friendship.getSender().getId())
                .username(friendship.getSender().getUsername())
                .avatarUrl(friendship.getSender().getAvatar_url())
                .createdAt(friendship.getCreatedAt())
                .build();
    }
}