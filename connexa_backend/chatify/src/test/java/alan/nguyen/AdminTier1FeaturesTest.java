package alan.nguyen;

import alan.nguyen.common.SystemRole;
import alan.nguyen.common.PostMediaType;
import alan.nguyen.common.ReportTargetType;
import alan.nguyen.dto.admin.LockUserRequestDTO;
import alan.nguyen.dto.admin.AdminPostResponseDTO;
import alan.nguyen.dto.PageResponseDTO;
import alan.nguyen.dto.chatify.user.LoginRequestDTO;
import alan.nguyen.dto.connexa.post.PostResponseDTO;
import alan.nguyen.entity.Post;
import alan.nguyen.entity.PostComment;
import alan.nguyen.entity.PostMedia;
import alan.nguyen.entity.Report;
import alan.nguyen.entity.User;
import alan.nguyen.repository.PostCommentRepo;
import alan.nguyen.repository.ReportRepo;
import alan.nguyen.repository.PostReactionRepo;
import alan.nguyen.repository.PostRepo;
import alan.nguyen.repository.UserRepo;
import alan.nguyen.service.PostService;
import alan.nguyen.service.UserService;
import alan.nguyen.service.auth.JwtService;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
public class AdminTier1FeaturesTest {

    @Inject
    UserService userService;

    @Inject
    UserRepo userRepo;

    @Inject
    PostService postService;

    @Inject
    PostRepo postRepo;

    @Inject
    PostCommentRepo postCommentRepo;

    @Inject
    PostReactionRepo postReactionRepo;

    @Inject
    ReportRepo reportRepo;

    @Inject
    JwtService jwtService;

    private User testNormalUser;
    private User testAdminUser;
    private Post testPost;
    private Post testAdminPost;
    private List<Post> filterTestPosts;
    private List<UUID> feedOrderingPostIds;

    @BeforeEach
    @Transactional
    public void setup() {
        filterTestPosts = new ArrayList<>();
        feedOrderingPostIds = new ArrayList<>();
        testNormalUser = new User();
        testNormalUser.setUsername("test_user_" + UUID.randomUUID().toString().substring(0, 8));
        testNormalUser.setEmail(testNormalUser.getUsername() + "@test.com");
        testNormalUser.setPassword("password123");
        testNormalUser.setRole(SystemRole.USER);
        testNormalUser.setCreated_at(LocalDateTime.now());
        userRepo.persist(testNormalUser);

        testAdminUser = new User();
        testAdminUser.setUsername("test_admin_" + UUID.randomUUID().toString().substring(0, 8));
        testAdminUser.setEmail(testAdminUser.getUsername() + "@test.com");
        testAdminUser.setPassword("admin123");
        testAdminUser.setRole(SystemRole.ADMIN);
        testAdminUser.setCreated_at(LocalDateTime.now());
        userRepo.persist(testAdminUser);

        testPost = Post.builder()
                .author(testNormalUser)
                .content("Nội dung bài viết kiểm thử Mức 1")
                .privacy(alan.nguyen.common.PostPrivacy.PUBLIC)
                .isDeleted(false)
                .isPinned(false)
                .build();
        postRepo.persist(testPost);
    }

    @Test
    @Transactional
    @DisplayName("Admin DTO ánh xạ role, media, trạng thái và metrics từ nguồn dữ liệu hiện có")
    public void testAdminPostResponseMapping() {
        Post postUnderTest = postRepo.findById(testPost.getId());
        postUnderTest.setLike_count(7);
        postUnderTest.setComment_count(3);
        postUnderTest.set_edited(true);
        postUnderTest.setPinned(true);
        postUnderTest.addMedia(PostMedia.builder()
                .media_url("https://example.com/post-image.jpg")
                .media_type(PostMediaType.IMAGE)
                .display_order(0)
                .build());

        Report report = Report.builder()
                .reporter(testAdminUser)
                .targetType(ReportTargetType.POST)
                .targetId(testPost.getId())
                .reason("Nội dung cần xem xét")
                .build();
        reportRepo.persist(report);

        testAdminPost = Post.builder()
                .author(testAdminUser)
                .content("Bài đăng từ quản trị viên")
                .privacy(alan.nguyen.common.PostPrivacy.PRIVATE)
                .isDeleted(false)
                .build();
        postRepo.persist(testAdminPost);

        PageResponseDTO<AdminPostResponseDTO> result = postService.getAdminPosts(0, 50, null, false);
        AdminPostResponseDTO userPost = result.items().stream()
                .filter(post -> post.id().equals(testPost.getId()))
                .findFirst()
                .orElseThrow();
        AdminPostResponseDTO adminAuthoredPost = result.items().stream()
                .filter(post -> post.id().equals(testAdminPost.getId()))
                .findFirst()
                .orElseThrow();

        assertEquals(SystemRole.USER, userPost.author().role());
        assertEquals(7, userPost.metrics().likes());
        assertEquals(3, userPost.metrics().comments());
        assertEquals(1, userPost.metrics().reportsCount());
        assertTrue(userPost.isPinned());
        assertTrue(userPost.isEdited());
        assertEquals(1, userPost.media().size());
        assertEquals("https://example.com/post-image.jpg", userPost.media().get(0).url());
        assertEquals(SystemRole.ADMIN, adminAuthoredPost.author().role());
        assertEquals(alan.nguyen.common.PostPrivacy.PRIVATE, adminAuthoredPost.visibility());
        assertEquals(50, result.size());
    }

    @Test
    @DisplayName("GET /api/admin/posts trả về cấu trúc AdminPostResponseDTO")
    public void testAdminPostsEndpointSerialization() {
        String adminToken = jwtService.generateJwt(testAdminUser.getId(), SystemRole.ADMIN.name());
        List<Map<String, Object>> items = RestAssured.given()
                .header("Authorization", "Bearer " + adminToken)
                .queryParam("page", 0)
                .queryParam("size", 50)
                .queryParam("keyword", "mỨc 1")
                .queryParam("pinnedOnly", false)
                .when()
                .get("/api/admin/posts")
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getList("data.items");

        Map<String, Object> responsePost = items.stream()
                .filter(item -> testPost.getId().toString().equals(item.get("id")))
                .findFirst()
                .orElseThrow();
        Map<String, Object> author = (Map<String, Object>) responsePost.get("author");
        Map<String, Object> metrics = (Map<String, Object>) responsePost.get("metrics");

        assertEquals("USER", author.get("role"));
        assertEquals("PUBLIC", responsePost.get("visibility"));
        assertNotNull(responsePost.get("createdAt"));
        assertNotNull(responsePost.get("updatedAt"));
        assertNotNull(responsePost.get("isPinned"));
        assertNotNull(responsePost.get("isEdited"));
        assertNotNull(responsePost.get("media"));
        assertNotNull(responsePost.get("hashtags"));
        assertNotNull(metrics.get("likes"));
        assertNotNull(metrics.get("comments"));
        assertNotNull(metrics.get("reportsCount"));

        postService.setPinPost(testPost.getId(), true);
        RestAssured.given()
                .header("Authorization", "Bearer " + adminToken)
                .queryParam("page", 0)
                .queryParam("size", 50)
                .queryParam("keyword", "mức 1")
                .queryParam("pinnedOnly", true)
                .when()
                .get("/api/admin/posts")
                .then()
                .statusCode(200)
                .body("data.total_elements", org.hamcrest.Matchers.equalTo(1));
    }

    @Test
    @Transactional
    @DisplayName("Admin post filters search by content/username and paginate filtered pinned results")
    public void testAdminPostFiltersAndPagination() {
        String keyword = "admin-filter-" + UUID.randomUUID().toString().substring(0, 8);
        Post contentPostOne = createPost(testNormalUser, keyword + " alpha", false);
        Post contentPostTwo = createPost(testNormalUser, keyword + " beta", true);
        Post contentPostThree = createPost(testNormalUser, keyword + " gamma", false);
        Post authorSearchPost = createPost(testAdminUser, "author-only content", true);

        PageResponseDTO<AdminPostResponseDTO> unfilteredPage =
                postService.getAdminPosts(0, 2, null, false);
        PageResponseDTO<AdminPostResponseDTO> allPosts =
                postService.getAdminPosts(0, 50, null, false);
        assertEquals(allPosts.total_elements(), unfilteredPage.total_elements());
        assertEquals(2, unfilteredPage.items().size());
        assertEquals((int) Math.ceil(allPosts.total_elements() / 2.0), unfilteredPage.total_pages());

        PageResponseDTO<AdminPostResponseDTO> contentMatches =
                postService.getAdminPosts(0, 10, keyword.toUpperCase(), false);
        assertEquals(3, contentMatches.total_elements());
        assertTrue(contentMatches.items().stream().anyMatch(post -> post.id().equals(contentPostOne.getId())));

        PageResponseDTO<AdminPostResponseDTO> authorMatches =
                postService.getAdminPosts(0, 10, testAdminUser.getUsername().toUpperCase(), false);
        assertTrue(authorMatches.items().stream().anyMatch(post -> post.id().equals(authorSearchPost.getId())));
        assertFalse(authorMatches.items().stream().anyMatch(post -> post.id().equals(contentPostOne.getId())));

        PageResponseDTO<AdminPostResponseDTO> noMatches =
                postService.getAdminPosts(0, 10, keyword + "-missing", false);
        assertTrue(noMatches.items().isEmpty());
        assertEquals(0, noMatches.total_elements());

        PageResponseDTO<AdminPostResponseDTO> pinnedMatches =
                postService.getAdminPosts(0, 10, keyword, true);
        assertEquals(1, pinnedMatches.total_elements());
        assertEquals(contentPostTwo.getId(), pinnedMatches.items().get(0).id());

        PageResponseDTO<AdminPostResponseDTO> falsePinnedFilter =
                postService.getAdminPosts(0, 10, keyword, false);
        assertEquals(3, falsePinnedFilter.total_elements());

        PageResponseDTO<AdminPostResponseDTO> firstPage =
                postService.getAdminPosts(0, 2, keyword, false);
        PageResponseDTO<AdminPostResponseDTO> secondPage =
                postService.getAdminPosts(1, 2, keyword, false);
        assertEquals(3, firstPage.total_elements());
        assertEquals(2, firstPage.total_pages());
        assertEquals(1, secondPage.items().size());
        assertEquals(3, firstPage.items().size() + secondPage.items().size());
        assertTrue(firstPage.items().stream().noneMatch(first ->
                secondPage.items().stream().anyMatch(second -> second.id().equals(first.id()))));
        assertEquals(
                Set.of(contentPostOne.getId(), contentPostTwo.getId(), contentPostThree.getId()),
                Stream.concat(firstPage.items().stream(), secondPage.items().stream())
                        .map(AdminPostResponseDTO::id)
                        .collect(Collectors.toSet())
        );
    }

    private Post createPost(User author, String content, boolean pinned) {
        Post post = Post.builder()
                .author(author)
                .content(content)
                .privacy(alan.nguyen.common.PostPrivacy.PUBLIC)
                .isPinned(pinned)
                .isDeleted(false)
                .build();
        postRepo.persist(post);
        filterTestPosts.add(post);
        return post;
    }

    @Test
    @DisplayName("Newsfeed serializes pinned state as boolean and keeps pinned posts first across pages")
    public void testFeedPinnedSerializationAndPaginationOrder() {
        String contentMarker = "feed-order-" + UUID.randomUUID();
        QuarkusTransaction.requiringNew().run(() -> {
            User author = userRepo.findById(testNormalUser.getId());
            for (int index = 0; index < 22; index++) {
                boolean pinned = index < 12;
                Post post = Post.builder()
                        .author(author)
                        .content(contentMarker + "-" + index)
                        .privacy(alan.nguyen.common.PostPrivacy.PUBLIC)
                        .isPinned(pinned)
                        .isDeleted(false)
                        .build();
                postRepo.persist(post);
                feedOrderingPostIds.add(post.getId());
            }
        });

        String userToken = jwtService.generateJwt(testNormalUser.getId(), SystemRole.USER.name());
        List<Map<String, Object>> firstPage = getFeedPage(userToken, 0);
        List<Map<String, Object>> secondPage = getFeedPage(userToken, 1);
        List<Map<String, Object>> thirdPage = getFeedPage(userToken, 2);

        List<Map<String, Object>> feedPosts = Stream.of(firstPage, secondPage, thirdPage)
                .flatMap(List::stream)
                .filter(post -> feedOrderingPostIds.contains(UUID.fromString((String) post.get("id"))))
                .toList();

        assertEquals(22, feedPosts.size());
        assertEquals(22, feedPosts.stream().map(post -> post.get("id")).distinct().count());

        for (Map<String, Object> post : feedPosts) {
            assertInstanceOf(Boolean.class, post.get("isPinned"), "Feed JSON: " + post);
            assertEquals(post.get("_pinned"), post.get("isPinned"));
            assertEquals(post.get("pinned"), post.get("isPinned"));
        }

        List<Map<String, Object>> markerFirstPage = firstPage.stream()
                .filter(post -> feedOrderingPostIds.contains(UUID.fromString((String) post.get("id"))))
                .toList();
        List<Map<String, Object>> markerSecondPage = secondPage.stream()
                .filter(post -> feedOrderingPostIds.contains(UUID.fromString((String) post.get("id"))))
                .toList();
        assertEquals(10, markerFirstPage.size());
        assertTrue(markerFirstPage.stream().allMatch(post -> Boolean.TRUE.equals(post.get("isPinned"))));
        assertEquals(2, markerSecondPage.stream()
                .filter(post -> Boolean.TRUE.equals(post.get("isPinned")))
                .count());

        List<Map<String, Object>> pageTwoPinned = secondPage.stream()
                .filter(post -> Boolean.TRUE.equals(post.get("isPinned")))
                .toList();
        List<Map<String, Object>> pageTwoUnpinned = secondPage.stream()
                .filter(post -> Boolean.FALSE.equals(post.get("isPinned")))
                .toList();
        if (!pageTwoUnpinned.isEmpty()) {
            assertTrue(secondPage.indexOf(pageTwoPinned.get(pageTwoPinned.size() - 1))
                    < secondPage.indexOf(pageTwoUnpinned.get(0)));
        }
    }

    @Test
    @DisplayName("Pinned posts precede trending and discover rank without bypassing privacy filters")
    public void testPinnedPriorityInTrendingAndDiscover() {
        String contentMarker = "pin-modes-" + UUID.randomUUID();
        List<UUID> pinnedIds = new ArrayList<>();
        List<UUID> unpinnedIds = new ArrayList<>();
        List<UUID> restrictedPostIds = new ArrayList<>();
        QuarkusTransaction.requiringNew().run(() -> {
            User stranger = userRepo.findById(testAdminUser.getId());
            LocalDateTime now = LocalDateTime.now();

            for (int index = 0; index < 4; index++) {
                boolean pinned = index < 2;
                Post post = Post.builder()
                        .author(stranger)
                        .content(contentMarker + "-" + index)
                        .privacy(alan.nguyen.common.PostPrivacy.PUBLIC)
                        .isPinned(pinned)
                        .isDeleted(false)
                        .like_count(pinned ? 0 : 500)
                        .comment_count(pinned ? 0 : 500)
                        .build();
                postRepo.persist(post);
                filterTestPosts.add(post);
                (pinned ? pinnedIds : unpinnedIds).add(post.getId());

                LocalDateTime createdAt = pinned
                        ? now.minusDays(2).plusMinutes(index)
                        : now.minusDays(1).plusMinutes(index);
                postRepo.getEntityManager()
                        .createNativeQuery("update posts set created_at = ?1 where id = ?2")
                        .setParameter(1, createdAt)
                        .setParameter(2, post.getId())
                        .executeUpdate();
            }

            Post privatePost = Post.builder()
                    .author(stranger)
                    .content(contentMarker + "-private")
                    .privacy(alan.nguyen.common.PostPrivacy.PRIVATE)
                    .isPinned(true)
                    .isDeleted(false)
                    .build();
            postRepo.persist(privatePost);
            filterTestPosts.add(privatePost);

            Post friendsOnlyPost = Post.builder()
                    .author(stranger)
                    .content(contentMarker + "-friends-only")
                    .privacy(alan.nguyen.common.PostPrivacy.FRIENDS_ONLY)
                    .isPinned(true)
                    .isDeleted(false)
                    .build();
            postRepo.persist(friendsOnlyPost);
            filterTestPosts.add(friendsOnlyPost);
            restrictedPostIds.add(privatePost.getId());
            restrictedPostIds.add(friendsOnlyPost.getId());
        });

        String userToken = jwtService.generateJwt(testNormalUser.getId(), SystemRole.USER.name());
        String authorToken = jwtService.generateJwt(testAdminUser.getId(), SystemRole.ADMIN.name());
        List<Map<String, Object>> trending = getPostPage(userToken, "/api/v1/posts/trending");
        List<Map<String, Object>> discover = getPostPage(userToken, "/api/v1/posts/discover");
        List<Map<String, Object>> regularFeed = getPostPage(userToken, "/api/v1/posts/feed");
        List<Map<String, Object>> authorFeed = getPostPage(authorToken, "/api/v1/posts/feed");

        assertPinnedFirst(trending, pinnedIds, unpinnedIds);
        assertPinnedFirst(discover, pinnedIds, unpinnedIds);
        Set<String> regularFeedIds = regularFeed.stream()
                .map(post -> (String) post.get("id"))
                .collect(Collectors.toSet());
        Set<String> authorFeedIds = authorFeed.stream()
                .map(post -> (String) post.get("id"))
                .collect(Collectors.toSet());

        assertTrue(regularFeedIds.containsAll(Stream.concat(pinnedIds.stream(), unpinnedIds.stream())
                .map(UUID::toString)
                .toList()));
        assertTrue(restrictedPostIds.stream().map(UUID::toString).noneMatch(regularFeedIds::contains));
        assertFalse(trending.stream().anyMatch(post ->
                restrictedPostIds.stream().anyMatch(id -> id.toString().equals(post.get("id")))));
        assertFalse(discover.stream().anyMatch(post ->
                restrictedPostIds.stream().anyMatch(id -> id.toString().equals(post.get("id")))));
        assertTrue(restrictedPostIds.stream().map(UUID::toString).allMatch(authorFeedIds::contains));
    }

    private List<Map<String, Object>> getPostPage(String token, String endpoint) {
        return RestAssured.given()
                .header("Authorization", "Bearer " + token)
                .queryParam("page", 0)
                .queryParam("size", 50)
                .when()
                .get(endpoint)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getList("data.items");
    }

    private void assertPinnedFirst(
            List<Map<String, Object>> posts,
            List<UUID> pinnedIds,
            List<UUID> unpinnedIds) {
        List<Map<String, Object>> modePosts = posts.stream()
                .filter(post -> {
                    UUID id = UUID.fromString((String) post.get("id"));
                    return pinnedIds.contains(id) || unpinnedIds.contains(id);
                })
                .toList();

        assertEquals(pinnedIds.size() + unpinnedIds.size(), modePosts.size());
        boolean foundUnpinned = false;
        for (Map<String, Object> post : modePosts) {
            assertInstanceOf(Boolean.class, post.get("isPinned"));
            UUID id = UUID.fromString((String) post.get("id"));
            assertEquals(pinnedIds.contains(id), post.get("isPinned"));
            if (Boolean.FALSE.equals(post.get("isPinned"))) {
                foundUnpinned = true;
            } else {
                assertFalse(foundUnpinned, "Pinned posts must remain ahead of unpinned posts");
            }
        }

        assertEquals(
                List.of(pinnedIds.get(1), pinnedIds.get(0), unpinnedIds.get(1), unpinnedIds.get(0)),
                modePosts.stream()
                        .map(post -> UUID.fromString((String) post.get("id")))
                        .toList()
        );
    }

    private List<Map<String, Object>> getFeedPage(String token, int page) {
        return RestAssured.given()
                .header("Authorization", "Bearer " + token)
                .queryParam("page", page)
                .queryParam("size", 10)
                .when()
                .get("/api/v1/posts/feed")
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getList("data.items");
    }

    @AfterEach
    @Transactional
    public void cleanup() {
        if (testPost != null && testPost.getId() != null) {
            reportRepo.delete("targetId = ?1", testPost.getId());
            postCommentRepo.delete("post.id", testPost.getId());
            postReactionRepo.delete("post.id", testPost.getId());
            postRepo.deleteById(testPost.getId());
        }
        if (testAdminPost != null && testAdminPost.getId() != null) {
            postRepo.deleteById(testAdminPost.getId());
        }
        for (Post post : filterTestPosts) {
            if (post.getId() != null) {
                postRepo.deleteById(post.getId());
            }
        }
        for (UUID postId : feedOrderingPostIds) {
            postRepo.deleteById(postId);
        }
        if (testNormalUser != null && testNormalUser.getId() != null) {
            userRepo.deleteById(testNormalUser.getId());
        }
        if (testAdminUser != null && testAdminUser.getId() != null) {
            userRepo.deleteById(testAdminUser.getId());
        }
    }

    // ==========================================
    // 1. KIỂM THỬ GHIM / BỎ GHIM BÀI VIẾT
    // ==========================================

    @Test
    @DisplayName("Admin ghim và bỏ ghim bài viết thành công")
    public void testPinAndUnpinPost() {
        // Ghim bài viết
        PostResponseDTO pinnedDto = postService.setPinPost(testPost.getId(), true);
        assertTrue(pinnedDto.getIsPinned(), "Bài viết phải có isPinned = true");

        postRepo.getEntityManager().clear();
        Post reloaded = postRepo.findById(testPost.getId());
        assertTrue(reloaded.isPinned(), "Entity trong database phải có isPinned = true");

        // Bỏ ghim bài viết
        PostResponseDTO unpinnedDto = postService.setPinPost(testPost.getId(), false);
        assertFalse(unpinnedDto.getIsPinned(), "Bài viết phải có isPinned = false sau khi gỡ ghim");

        postRepo.getEntityManager().clear();
        reloaded = postRepo.findById(testPost.getId());
        assertFalse(reloaded.isPinned(), "Entity trong database phải có isPinned = false");
    }

    // ==========================================
    // 2. KIỂM THỬ KHÓA / MỞ KHÓA NGƯỜI DÙNG & VALIDATION
    // ==========================================

    @Test
    @DisplayName("Khóa tạm thời với số ngày hợp lệ (3, 7, 30 ngày) và từ chối số ngày không hợp lệ")
    public void testTemporaryLockValidation() {
        // Thử khóa với 5 ngày (không hợp lệ)
        LockUserRequestDTO invalidDto = new LockUserRequestDTO("TEMPORARY", 5, "Vi phạm quy tắc");
        Response invalidResp = userService.lockUser(testNormalUser.getId(), invalidDto, testAdminUser.getId());
        assertEquals(400, invalidResp.getStatus(), "Thời hạn 5 ngày phải bị từ chối với 400 Bad Request");

        // Thử khóa với 7 ngày (hợp lệ)
        LockUserRequestDTO validDto = new LockUserRequestDTO("TEMPORARY", 7, "Spam nội dung");
        Response validResp = userService.lockUser(testNormalUser.getId(), validDto, testAdminUser.getId());
        assertEquals(200, validResp.getStatus(), "Khóa 7 ngày phải thành công");

        User updated = userRepo.findById(testNormalUser.getId());
        assertTrue(updated.is_locked(), "Người dùng phải ở trạng thái is_locked = true");
        assertNotNull(updated.getLock_until(), "lock_until không được null khi khóa tạm thời");
        assertEquals("Spam nội dung", updated.getLock_reason());
    }

    @Test
    @DisplayName("Khóa vĩnh viễn: is_locked = true và lock_until = null")
    public void testPermanentLock() {
        LockUserRequestDTO permDto = new LockUserRequestDTO("PERMANENT", null, "Lừa đảo");
        Response resp = userService.lockUser(testNormalUser.getId(), permDto, testAdminUser.getId());
        assertEquals(200, resp.getStatus(), "Khóa vĩnh viễn phải thành công");

        User updated = userRepo.findById(testNormalUser.getId());
        assertTrue(updated.is_locked());
        assertNull(updated.getLock_until(), "lock_until phải là null khi khóa vĩnh viễn");
        assertEquals("Lừa đảo", updated.getLock_reason());
    }

    @Test
    @DisplayName("Mở khóa thủ công: xóa cờ is_locked, lock_until và reason")
    public void testManualUnlock() {
        // Khóa trước
        LockUserRequestDTO permDto = new LockUserRequestDTO("PERMANENT", null, "Lý do khóa");
        userService.lockUser(testNormalUser.getId(), permDto, testAdminUser.getId());

        // Mở khóa
        Response unlockResp = userService.unlockUser(testNormalUser.getId());
        assertEquals(200, unlockResp.getStatus());

        User updated = userRepo.findById(testNormalUser.getId());
        assertFalse(updated.is_locked());
        assertNull(updated.getLock_until());
        assertNull(updated.getLock_reason());
    }

    @Test
    @DisplayName("Chính sách bảo vệ tài khoản Admin: Không thể khóa hoặc xóa tài khoản ADMIN")
    public void testAdminProtectionPolicy() {
        // Thử khóa Admin -> phải bị từ chối 400
        LockUserRequestDTO dto = new LockUserRequestDTO("PERMANENT", null, "Cố tình khóa Admin");
        Response lockResp = userService.lockUser(testAdminUser.getId(), dto, testAdminUser.getId());
        assertEquals(400, lockResp.getStatus(), "Không được phép khóa tài khoản Admin");

        // Thử xóa/ẩn danh Admin -> phải ném exception hoặc từ chối
        assertThrows(WebApplicationException.class, () -> {
            userService.anonymizeUser(testAdminUser.getId());
        }, "Không được phép xóa tài khoản Admin");
    }

    // ==========================================
    // 3. KIỂM THỬ ĐĂNG NHẬP VỚI TÀI KHOẢN BỊ KHÓA & TỰ ĐỘNG MỞ KHÓA
    // ==========================================

    @Test
    @DisplayName("Tài khoản khóa vĩnh viễn hoặc khóa tạm thời chưa hết hạn bị chặn đăng nhập (403 Forbidden)")
    public void testLoginBlockedForLockedUsers() {
        LoginRequestDTO loginDto = new LoginRequestDTO();
        loginDto.username = testNormalUser.getUsername();
        loginDto.password = "password123";

        // 1. Khóa vĩnh viễn
        LockUserRequestDTO permDto = new LockUserRequestDTO("PERMANENT", null, "Vi phạm nghiêm trọng");
        userService.lockUser(testNormalUser.getId(), permDto, testAdminUser.getId());

        Response permLoginResp = jwtService.getToken(loginDto);
        assertEquals(403, permLoginResp.getStatus(), "Khóa vĩnh viễn phải trả về 403 Forbidden khi đăng nhập");

        // 2. Khóa tạm thời chưa hết hạn
        LockUserRequestDTO tempDto = new LockUserRequestDTO("TEMPORARY", 3, "Spam bình luận");
        userService.lockUser(testNormalUser.getId(), tempDto, testAdminUser.getId());

        Response tempLoginResp = jwtService.getToken(loginDto);
        assertEquals(403, tempLoginResp.getStatus(), "Khóa tạm thời chưa hết hạn phải trả về 403 Forbidden khi đăng nhập");
    }

    @Test
    @Transactional
    @DisplayName("Tài khoản khóa tạm thời khi hết hạn sẽ tự động mở khóa và đăng nhập thành công")
    public void testAutoUnlockOnExpiration() {
        // Đặt thời hạn khóa trong quá khứ (đã hết hạn)
        User u = userRepo.findById(testNormalUser.getId());
        u.set_locked(true);
        u.setLock_until(LocalDateTime.now().minusHours(1));
        u.setLock_reason("Hết hạn hôm qua");
        userRepo.persist(u);

        LoginRequestDTO loginDto = new LoginRequestDTO();
        loginDto.username = testNormalUser.getUsername();
        loginDto.password = "password123";

        Response loginResp = jwtService.getToken(loginDto);
        assertEquals(200, loginResp.getStatus(), "Đăng nhập phải thành công khi thời gian khóa tạm thời đã hết hạn");

        User reloaded = userRepo.findById(testNormalUser.getId());
        assertFalse(reloaded.is_locked(), "Tài khoản phải được tự động chuyển sang is_locked = false");
    }

    // ==========================================
    // 4. KIỂM THỬ CHỈ SỐ DASHBOARD & LOẠI TRỪ DỮ LIỆU ĐÃ XÓA MỀM
    // ==========================================

    @Test
    @Transactional
    @DisplayName("Chỉ số Dashboard: totalPosts và totalInteractions không tính dữ liệu đã xóa mềm")
    public void testDashboardMetricsExcludesSoftDeleted() {
        long postsBefore = postRepo.count("isDeleted = false");
        long commentsBefore = postCommentRepo.count("isDeleted = false and post.isDeleted = false");

        // Thêm 1 bài viết đã xóa mềm
        Post deletedPost = Post.builder()
                .author(testNormalUser)
                .content("Bài viết đã xóa")
                .privacy(alan.nguyen.common.PostPrivacy.PUBLIC)
                .isDeleted(false)
                .build();
        postRepo.persist(deletedPost);
        deletedPost.setDeleted(true);

        // Thêm 1 comment hợp lệ trên bài viết active
        PostComment activeComment = PostComment.builder()
                .post(testPost)
                .author(testNormalUser)
                .content("Bình luận hợp lệ")
                .build();
        postCommentRepo.persist(activeComment);

        // Thêm 1 comment đã bị xóa mềm trên bài viết active
        PostComment deletedComment = PostComment.builder()
                .post(testPost)
                .author(testNormalUser)
                .content("Bình luận đã xóa")
                .build();
        postCommentRepo.persist(deletedComment);
        deletedComment.setDeleted(true);

        // Thêm 1 comment trên bài viết đã bị xóa mềm
        PostComment commentOnDeletedPost = PostComment.builder()
                .post(deletedPost)
                .author(testNormalUser)
                .content("Bình luận trên bài đã xóa")
                .build();
        postCommentRepo.persist(commentOnDeletedPost);

        long postsAfter = postRepo.count("isDeleted = false");
        long commentsAfter = postCommentRepo.count("isDeleted = false and post.isDeleted = false");

        // Bài viết bị xóa mềm không được tăng totalPosts
        assertEquals(postsBefore, postsAfter, "totalPosts không được tính bài viết đã bị xóa mềm");

        // Chỉ comment hợp lệ trên bài viết hợp lệ mới được tính vào activeComments
        assertEquals(commentsBefore + 1, commentsAfter, "Chỉ bình luận chưa xóa trên bài viết chưa xóa mới được tính vào totalInteractions");

        // Dọn dẹp
        postCommentRepo.deleteById(activeComment.getId());
        postCommentRepo.deleteById(deletedComment.getId());
        postCommentRepo.deleteById(commentOnDeletedPost.getId());
        postRepo.deleteById(deletedPost.getId());
    }
}
