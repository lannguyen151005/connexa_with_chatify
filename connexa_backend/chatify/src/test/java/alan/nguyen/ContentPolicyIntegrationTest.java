package alan.nguyen;

import alan.nguyen.common.NortificationType;
import alan.nguyen.common.PostPrivacy;
import alan.nguyen.common.PostMediaType;
import alan.nguyen.common.SystemRole;
import alan.nguyen.dto.connexa.post.CreatePostRequestDTO;
import alan.nguyen.dto.connexa.post.PostMediaDTO;
import alan.nguyen.dto.connexa.post.PostResponseDTO;
import alan.nguyen.dto.connexa.post.UpdatePostRequestDTO;
import alan.nguyen.entity.Notification;
import alan.nguyen.entity.Post;
import alan.nguyen.entity.User;
import alan.nguyen.exception.ContentPolicyViolationException;
import alan.nguyen.repository.HashtagRepo;
import alan.nguyen.repository.NotificationRepo;
import alan.nguyen.repository.PostHashtagRepo;
import alan.nguyen.repository.PostMediaRepo;
import alan.nguyen.repository.PostRepo;
import alan.nguyen.repository.UserRepo;
import alan.nguyen.service.NotificationService;
import alan.nguyen.service.PostService;
import alan.nguyen.service.moderation.ModerationKeywordService;
import alan.nguyen.websocket.NotificationConnectionRegistry;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class ContentPolicyIntegrationTest {

    @Inject PostService postService;
    @Inject NotificationService notificationService;
    @Inject ModerationKeywordService keywordService;
    @Inject PostRepo postRepo;
    @Inject PostMediaRepo postMediaRepo;
    @Inject PostHashtagRepo postHashtagRepo;
    @Inject HashtagRepo hashtagRepo;
    @Inject NotificationRepo notificationRepo;
    @Inject UserRepo userRepo;

    private User author;
    private User receiver;
    private final List<UUID> keywordIds = new ArrayList<>();
    private final List<UUID> postIds = new ArrayList<>();

    @BeforeEach
    @Transactional
    void setup() {
        author = user("policy_author");
        receiver = user("policy_receiver");
        userRepo.persist(author);
        userRepo.persist(receiver);
    }

    @AfterEach
    @Transactional
    void cleanup() {
        for (UUID postId : postIds) {
            postHashtagRepo.deleteByPostId(postId);
            postMediaRepo.deleteByPostId(postId);
            postRepo.deleteById(postId);
        }
        if (author != null) {
            notificationRepo.delete("receiver_id = ?1 or actor_id = ?1", author.getId());
        }
        if (receiver != null) {
            notificationRepo.delete("receiver_id = ?1 or actor_id = ?1", receiver.getId());
        }
        for (UUID id : keywordIds) {
            try {
                keywordService.deleteKeyword(id);
            } catch (IllegalArgumentException ignored) {
                // The test may already have disabled the keyword.
            }
        }
        keywordService.refreshCache();
        if (author != null) userRepo.deleteById(author.getId());
        if (receiver != null) userRepo.deleteById(receiver.getId());
    }

    @Test
    void blockedCreateDoesNotPersistPostMediaHashtagOrAiWork() {
        String keyword = unique("blocked create");
        addKeyword(keyword, "ACCENT_INSENSITIVE");
        String tag = unique("policy-tag").replace(' ', '-');
        String content = keyword + " #" + tag;

        assertThrows(ContentPolicyViolationException.class, () -> postService.createPost(
                author.getId(), CreatePostRequestDTO.builder()
                        .content(content)
                        .privacy(PostPrivacy.PUBLIC)
                        .media_list(List.of(PostMediaDTO.builder()
                                .media_url("https://example.test/policy.png")
                                .media_type(PostMediaType.IMAGE)
                                .build()))
                        .build()));

        assertEquals(0, postRepo.count("content = ?1 and author.id = ?2", content, author.getId()));
        assertEquals(0, postMediaRepo.count("post.author.id = ?1 and post.content = ?2", author.getId(), content));
        assertEquals(0, postHashtagRepo.count("hashtag.name = ?1 and post.author.id = ?2", tag, author.getId()));
        assertTrue(notificationRepo.find("receiver_id = ?1 and type = ?2 and message like ?3",
                author.getId(), NortificationType.SYSTEM_WARNING, "%Chính sách cộng đồng%").count() > 0);
    }

    @Test
    void blockedUpdateKeepsOriginalContentTimestampMediaAndHashtag() {
        String originalTag = unique("kept-tag").replace(' ', '-');
        PostResponseDTO created = postService.createPost(author.getId(), CreatePostRequestDTO.builder()
                .content("Nội dung hợp lệ #" + originalTag)
                .privacy(PostPrivacy.PUBLIC)
                .media_list(List.of(PostMediaDTO.builder()
                        .media_url("https://example.test/original.png")
                        .media_type(PostMediaType.IMAGE)
                        .build()))
                .build());
        postIds.add(created.getId());

        Post before = postRepo.findById(created.getId());
        LocalDateTime updatedAt = before.getUpdatedAt();
        long mediaCount = postMediaRepo.count("post.id = ?1", created.getId());
        long hashtagCount = postHashtagRepo.count("post.id = ?1", created.getId());
        String blocked = unique("blocked update");
        addKeyword(blocked, "ACCENT_INSENSITIVE");

        assertThrows(ContentPolicyViolationException.class, () -> postService.updatePost(
                author.getId(), created.getId(), UpdatePostRequestDTO.builder()
                        .content(blocked + " #new-tag")
                        .privacy(PostPrivacy.PUBLIC)
                        .build()));

        postRepo.getEntityManager().clear();
        Post after = postRepo.findById(created.getId());
        assertEquals(before.getContent(), after.getContent());
        assertEquals(updatedAt, after.getUpdatedAt());
        assertEquals(mediaCount, postMediaRepo.count("post.id = ?1", created.getId()));
        assertEquals(hashtagCount, postHashtagRepo.count("post.id = ?1", created.getId()));
    }

    @Test
    void reviewOnlyKeywordDoesNotBlockCreate() {
        String keyword = unique("review only");
        addKeyword(keyword, "REVIEW_ONLY");

        PostResponseDTO created = postService.createPost(author.getId(), CreatePostRequestDTO.builder()
                .content(keyword)
                .privacy(PostPrivacy.PRIVATE)
                .build());
        postIds.add(created.getId());

        assertNotNull(postRepo.findById(created.getId()));
    }

    @Test
    void requiresNewNotificationSurvivesOuterRollback() {
        String message = "policy-test-" + UUID.randomUUID();
        assertThrows(RuntimeException.class, () -> QuarkusTransaction.requiringNew().run(() -> {
            notificationService.notifyContentPolicyViolation(author.getId(), author.getId(), message);
            throw new RuntimeException("rollback post transaction");
        }));

        Notification saved = notificationRepo.find(
                "receiver_id = ?1 and type = ?2 and message = ?3",
                author.getId(), NortificationType.SYSTEM_WARNING, message).firstResult();
        assertNotNull(saved, "REQUIRES_NEW notification phải tồn tại sau rollback outer transaction");
    }

    @Test
    void websocketFailureDoesNotRollbackNotification() {
        QuarkusMock.installMockForType(new NotificationConnectionRegistry() {
            @Override
            public void sendToUser(UUID userId, String message) {
                throw new IllegalStateException("simulated websocket failure");
            }
        }, NotificationConnectionRegistry.class);

        notificationService.notifyUser(receiver.getId(), author.getId(),
                NortificationType.SYSTEM_WARNING, null, null);

        assertTrue(notificationRepo.find("receiver_id = ?1 and actor_id = ?2 and type = ?3",
                receiver.getId(), author.getId(), NortificationType.SYSTEM_WARNING).count() > 0);
    }

    private void addKeyword(String keyword, String matchMode) {
        keywordIds.add(keywordService.createKeyword(
                keyword, "Test", "HIGH", matchMode, author.getId()).getId());
    }

    private String unique(String prefix) {
        return prefix + " " + UUID.randomUUID().toString().substring(0, 8);
    }

    private User user(String prefix) {
        User user = new User();
        user.setUsername(prefix + "_" + UUID.randomUUID().toString().substring(0, 8));
        user.setEmail(user.getUsername() + "@test.com");
        user.setPassword("pass123");
        user.setRole(SystemRole.USER);
        user.setCreated_at(LocalDateTime.now());
        return user;
    }
}
