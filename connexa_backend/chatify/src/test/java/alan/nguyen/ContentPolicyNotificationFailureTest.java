package alan.nguyen;

import alan.nguyen.common.PostPrivacy;
import alan.nguyen.common.SystemRole;
import alan.nguyen.dto.connexa.post.CreatePostRequestDTO;
import alan.nguyen.entity.User;
import alan.nguyen.exception.ContentPolicyViolationException;
import alan.nguyen.repository.PostRepo;
import alan.nguyen.repository.UserRepo;
import alan.nguyen.service.NotificationService;
import alan.nguyen.service.PostService;
import alan.nguyen.service.moderation.ModerationKeywordService;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class ContentPolicyNotificationFailureTest {

    @Inject PostService postService;
    @Inject ModerationKeywordService keywordService;
    @Inject PostRepo postRepo;
    @Inject UserRepo userRepo;

    private User author;
    private UUID keywordId;
    private String blockedContent;

    @BeforeEach
    @Transactional
    void setup() {
        author = new User();
        author.setUsername("policy_failure_" + UUID.randomUUID().toString().substring(0, 8));
        author.setEmail(author.getUsername() + "@test.com");
        author.setPassword("pass123");
        author.setRole(SystemRole.USER);
        author.setCreated_at(LocalDateTime.now());
        userRepo.persist(author);

        blockedContent = "blocked notification failure " + UUID.randomUUID().toString().substring(0, 8);
        keywordId = keywordService.createKeyword(
                blockedContent, "Test", "HIGH", "ACCENT_INSENSITIVE", author.getId()).getId();
    }

    @AfterEach
    @Transactional
    void cleanup() {
        try {
            keywordService.deleteKeyword(keywordId);
        } catch (IllegalArgumentException ignored) {
        }
        keywordService.refreshCache();
        postRepo.delete("author.id = ?1", author.getId());
        userRepo.deleteById(author.getId());
    }

    @Test
    void notificationPersistenceFailureStillReturnsPolicyViolationAndRollsBackPost() {
        QuarkusMock.installMockForType(new NotificationService() {
            @Override
            public void notifyContentPolicyViolation(UUID receiverId, UUID actorId, String message) {
                throw new IllegalStateException("simulated notification persistence failure");
            }
        }, NotificationService.class);

        assertThrows(ContentPolicyViolationException.class, () -> postService.createPost(
                author.getId(), CreatePostRequestDTO.builder()
                        .content(blockedContent)
                        .privacy(PostPrivacy.PUBLIC)
                        .build()));

        assertEquals(0, postRepo.count("content = ?1 and author.id = ?2", blockedContent, author.getId()),
                "Notification failure không được làm post vi phạm được persist");
    }
}
