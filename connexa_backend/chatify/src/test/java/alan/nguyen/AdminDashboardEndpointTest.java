package alan.nguyen;

import alan.nguyen.common.PostPrivacy;
import alan.nguyen.common.ReactionType;
import alan.nguyen.common.SystemRole;
import alan.nguyen.entity.Message;
import alan.nguyen.entity.Post;
import alan.nguyen.entity.PostComment;
import alan.nguyen.entity.PostReaction;
import alan.nguyen.entity.User;
import alan.nguyen.repository.MessageRepo;
import alan.nguyen.repository.PostCommentRepo;
import alan.nguyen.repository.PostReactionRepo;
import alan.nguyen.repository.PostRepo;
import alan.nguyen.repository.UserRepo;
import alan.nguyen.service.auth.JwtService;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class AdminDashboardEndpointTest {

    @Inject
    UserRepo userRepo;

    @Inject
    PostRepo postRepo;

    @Inject
    PostCommentRepo postCommentRepo;

    @Inject
    PostReactionRepo postReactionRepo;

    @Inject
    MessageRepo messageRepo;

    @Inject
    JwtService jwtService;

    private User admin;
    private User member;
    private User previousWeekMember;
    private Post post;
    private UUID messageId;

    @BeforeEach
    @Transactional
    void setUp() {
        admin = createUser("admin", SystemRole.ADMIN, LocalDateTime.now());
        member = createUser("member", SystemRole.USER, LocalDateTime.now());
        previousWeekMember = createUser(
                "previous",
                SystemRole.USER,
                LocalDate.now().minusDays(8).atTime(12, 0));

        post = Post.builder()
                .author(member)
                .content("Dashboard analytics test")
                .privacy(PostPrivacy.PUBLIC)
                .isDeleted(false)
                .build();
        postRepo.persist(post);

        LocalDateTime activityTime = LocalDate.now().minusDays(1).atTime(12, 0);

        Message message = new Message();
        message.setUser_id(member.getId());
        message.setContent("Dashboard analytics test");
        message.setCreated_at(activityTime);
        messageRepo.persist(message);
        messageId = message.getId();

        PostComment comment = PostComment.builder()
                .post(post)
                .author(member)
                .content("Dashboard analytics test")
                .build();
        postCommentRepo.persist(comment);

        PostReaction reaction = PostReaction.builder()
                .post(post)
                .author(member)
                .type(ReactionType.LIKE)
                .build();
        postReactionRepo.persist(reaction);

        var entityManager = postRepo.getEntityManager();
        entityManager.flush();
        entityManager.createNativeQuery("update posts set created_at = ?1 where id = ?2")
                .setParameter(1, activityTime)
                .setParameter(2, post.getId())
                .executeUpdate();
        entityManager.createNativeQuery("update post_comments set created_at = ?1 where post_id = ?2")
                .setParameter(1, activityTime)
                .setParameter(2, post.getId())
                .executeUpdate();
        entityManager.createNativeQuery("update post_reactions set created_at = ?1 where post_id = ?2")
                .setParameter(1, activityTime)
                .setParameter(2, post.getId())
                .executeUpdate();
    }

    private User createUser(String prefix, SystemRole role, LocalDateTime createdAt) {
        User user = new User();
        user.setUsername("dashboard_" + prefix + "_" + UUID.randomUUID().toString().substring(0, 8));
        user.setEmail(user.getUsername() + "@test.com");
        user.setPassword("test-password");
        user.setRole(role);
        user.setCreated_at(createdAt);
        userRepo.persist(user);
        return user;
    }

    @Test
    void returnsRealDashboardMetricsInApiResponseEnvelope() {
        String token = jwtService.generateJwt(admin.getId(), SystemRole.ADMIN.name());

        Map<String, Object> envelope = RestAssured.given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/api/admin/dashboard")
                .then()
                .statusCode(200)
                .extract()
                .as(Map.class);

        assertEquals(Boolean.TRUE, envelope.get("success"));
        Map<String, Object> data = (Map<String, Object>) envelope.get("data");
        assertNotNull(data);

        List<Map<String, Object>> chartData = (List<Map<String, Object>>) data.get("chartData");
        assertEquals(7, chartData.size());
        Map<String, Object> activityDay = chartData.stream()
                .filter(row -> row.get("date").equals(LocalDate.now().minusDays(1)
                        .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM"))))
                .findFirst()
                .orElseThrow();
        assertTrue(((Number) activityDay.get("messages")).longValue() >= 1);
        assertTrue(((Number) activityDay.get("posts")).longValue() >= 1);
        assertTrue(((Number) activityDay.get("interactions")).longValue() >= 2);

        Map<String, Number> usersGrowth = (Map<String, Number>) data.get("usersGrowth");
        assertTrue(usersGrowth.get("current7Days").longValue() >= 2);
        assertTrue(usersGrowth.get("previous7Days").longValue() >= 1);

        Map<String, Number> postsGrowth = (Map<String, Number>) data.get("postsGrowth");
        assertTrue(postsGrowth.get("current7Days").longValue() >= 1);

        assertTrue(data.get("recentReports") instanceof List<?>);
        assertTrue(data.get("isBotEnabled") instanceof Boolean);
        assertTrue(data.get("botTokensUsed") instanceof Number);
        assertFalse(data.containsKey("contentDistribution"));
        assertFalse(data.containsKey("latencyMs"));
        assertFalse(data.containsKey("isLiveConnected"));
    }

    @AfterEach
    @Transactional
    void cleanUp() {
        if (post != null && post.getId() != null) {
            postCommentRepo.delete("post.id", post.getId());
            postReactionRepo.delete("post.id", post.getId());
            postRepo.deleteById(post.getId());
        }
        if (messageId != null) {
            messageRepo.deleteById(messageId);
        }
        if (member != null) userRepo.deleteById(member.getId());
        if (admin != null) userRepo.deleteById(admin.getId());
        if (previousWeekMember != null) userRepo.deleteById(previousWeekMember.getId());
    }
}
