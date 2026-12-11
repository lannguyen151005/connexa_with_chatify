package alan.nguyen.service.impl;

import alan.nguyen.common.NortificationType;
import alan.nguyen.common.PostMediaType;
import alan.nguyen.common.PostPrivacy;
import alan.nguyen.common.SystemRole;
import alan.nguyen.dto.PageResponseDTO;
import alan.nguyen.dto.admin.AdminPostAuthorDTO;
import alan.nguyen.dto.admin.AdminPostMediaDTO;
import alan.nguyen.dto.admin.AdminPostMetricsDTO;
import alan.nguyen.dto.admin.AdminPostResponseDTO;
import alan.nguyen.dto.connexa.post.CreatePostRequestDTO;
import alan.nguyen.dto.connexa.post.PostMediaDTO;
import alan.nguyen.dto.connexa.post.PostResponseDTO;
import alan.nguyen.dto.connexa.post.UpdatePostRequestDTO;
import alan.nguyen.entity.Post;
import alan.nguyen.entity.PostMedia;
import alan.nguyen.entity.User;
import alan.nguyen.repository.FriendshipRepo;
import alan.nguyen.repository.PostRepo;
import alan.nguyen.repository.PostMediaRepo;
import alan.nguyen.repository.ReportRepo;
import alan.nguyen.repository.UserRepo;
import alan.nguyen.service.FriendshipService;
import alan.nguyen.service.NotificationService;
import alan.nguyen.service.PostService;
import alan.nguyen.service.moderation.PostSubmittedForModerationEvent;
import alan.nguyen.service.moderation.ModerationKeywordFilter;
import alan.nguyen.exception.ContentPolicyViolationException;
import io.quarkus.hibernate.orm.panache.PanacheQuery;
import io.quarkus.panache.common.Page;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotFoundException;

import java.util.List;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@ApplicationScoped
public class PostServiceImpl implements PostService {

    @Inject
    PostRepo postRepo;

    @Inject
    PostMediaRepo postMediaRepo;

    @Inject
    ReportRepo reportRepo;

    @Inject
    UserRepo userRepo;

    @Inject
    alan.nguyen.service.HashtagService hashtagService;
    @Inject
    NotificationService notificationService;
    @Inject
    FriendshipRepo friendshipRepo;
    @Inject
    FriendshipService friendshipService;

    @Inject
    Event<PostSubmittedForModerationEvent> moderationEvent;

    @Inject
    ModerationKeywordFilter keywordFilter;

    @Override
    @Transactional
    public PostResponseDTO createPost(UUID currentUserId, CreatePostRequestDTO dto) {
        User author = userRepo.findByIdOptional(currentUserId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy thông tin người dùng"));

        String content = dto.getContent().trim();
        enforceKeywordPolicy(currentUserId, content);

        Post post = Post.builder()
                .author(author)
                .content(content)
                .privacy(dto.getPrivacy() != null ? dto.getPrivacy() : PostPrivacy.PUBLIC)
                .like_count(0)
                .comment_count(0)
                .is_edited(false)
                .isDeleted(false)
                .build();

        // Xử lý danh sách media nếu có
        if (dto.getMedia_list() != null && !dto.getMedia_list().isEmpty()) {
            for (int i = 0; i < dto.getMedia_list().size(); i++) {
                PostMediaDTO mediaDTO = dto.getMedia_list().get(i);
                PostMedia media = PostMedia.builder()
                        .media_url(mediaDTO.getMedia_url().trim())
                        .media_type(mediaDTO.getMedia_type() != null ? mediaDTO.getMedia_type() : PostMediaType.IMAGE)
                        .display_order(mediaDTO.getDisplay_order() > 0 ? mediaDTO.getDisplay_order() : i)
                        .build();
                post.addMedia(media);
            }
        }

        postRepo.persist(post);

        List<UUID> friendIds =
                friendshipService.findFriendIdsByUserId(currentUserId);

        for (UUID friendId : friendIds) {
            notificationService.notifyUser(
                    friendId,
                    currentUserId,
                    NortificationType.NEW_POST,
                    post.getId(),
                    null
            );
        }

        // Tự động trích xuất và đồng bộ hashtags
        hashtagService.syncPostHashtags(post, post.getContent());
        List<String> tags = hashtagService.getHashtagNamesByPostId(post.getId());

        moderationEvent.fire(new PostSubmittedForModerationEvent(
                post.getId(),
                author.getId(),
                author.getRole(),
                post.getPrivacy(),
                post.getContent(),
                tags,
                false
        ));

        return PostResponseDTO.fromEntity(post, tags);
    }

    @Override
    public PostResponseDTO getPostDetail(UUID currentUserId, UUID postId) {
        Post post = postRepo.findActiveByIdWithDetails(postId)
                .orElseThrow(() -> new NotFoundException("Bài viết không tồn tại hoặc đã bị xóa"));

        // Kiểm tra quyền xem bài viết riêng tư
        if (post.getPrivacy() == PostPrivacy.PRIVATE && !post.getAuthor().getId().equals(currentUserId)) {
            throw new ForbiddenException("Bạn không có quyền xem bài viết riêng tư này");
        }

        List<String> tags = hashtagService.getHashtagNamesByPostId(post.getId());
        return PostResponseDTO.fromEntity(post, tags);
    }

    @Override
    public PageResponseDTO<PostResponseDTO> getNewsfeed(UUID currentUserId, int page, int size) {
        int pageIndex = Math.max(0, page);
        int pageSize = Math.min(Math.max(1, size), 50);

        Page pageable = Page.of(pageIndex, pageSize);
        PanacheQuery<Post> query = postRepo.findFeed(currentUserId, pageable);

        List<PostResponseDTO> items = query.list().stream()
                .map(p -> PostResponseDTO.fromEntity(p, hashtagService.getHashtagNamesByPostId(p.getId())))
                .toList();

        return PageResponseDTO.of(items, query.page().index, query.page().size, query.count(), query.pageCount());
    }

    @Override
    public PageResponseDTO<PostResponseDTO> getUserTimeline(UUID currentUserId, UUID targetUserId, int page, int size) {
        // Kiểm tra người dùng có tồn tại không
        if (userRepo.findByIdOptional(targetUserId).isEmpty()) {
            throw new NotFoundException("Không tìm thấy người dùng này");
        }

        int pageIndex = Math.max(0, page);
        int pageSize = Math.min(Math.max(1, size), 50);

        Page pageable = Page.of(pageIndex, pageSize);
        PanacheQuery<Post> query = postRepo.findUserTimeline(currentUserId, targetUserId, pageable);

        List<PostResponseDTO> items = query.list().stream()
                .map(p -> PostResponseDTO.fromEntity(p, hashtagService.getHashtagNamesByPostId(p.getId())))
                .toList();

        return PageResponseDTO.of(items, query.page().index, query.page().size, query.count(), query.pageCount());
    }

    @Override
    public PageResponseDTO<PostResponseDTO> getNewPosts(
            UUID currentUserId,
            int page,
            int size
    ) {
        int pageIndex = Math.max(0, page);
        int pageSize = Math.min(Math.max(1, size), 50);

        Page pageable = Page.of(pageIndex, pageSize);

        PanacheQuery<Post> query =
                postRepo.findDiscoverPosts(currentUserId, pageable);

        List<PostResponseDTO> items = query.list()
                .stream()
                .map(p -> PostResponseDTO.fromEntity(
                        p,
                        hashtagService.getHashtagNamesByPostId(p.getId())
                ))
                .toList();

        return PageResponseDTO.of(
                items,
                query.page().index,
                query.page().size,
                query.count(),
                query.pageCount()
        );
    }

    @Override
    @Transactional
    public PostResponseDTO updatePost(UUID currentUserId, UUID postId, UpdatePostRequestDTO dto) {
        Post post = postRepo.findActiveByIdWithDetails(postId)
                .orElseThrow(() -> new NotFoundException("Bài viết không tồn tại hoặc đã bị xóa"));

        // Strict Ownership Check: Chỉ chính tác giả mới được sửa
        if (!post.getAuthor().getId().equals(currentUserId)) {
            throw new ForbiddenException("Bạn không có quyền chỉnh sửa bài viết của người khác");
        }

        String previousContent = post.getContent();
        PostPrivacy previousPrivacy = post.getPrivacy();
        String trimmedContent = dto.getContent().trim();

        boolean contentChanged = !Objects.equals(previousContent, trimmedContent);
        if (contentChanged) {
            enforceKeywordPolicy(currentUserId, trimmedContent);
        }

        post.setContent(trimmedContent);
        if (dto.getPrivacy() != null) {
            post.setPrivacy(dto.getPrivacy());
        }
        post.set_edited(true);

        // Cập nhật lại hashtags khi nội dung bài viết thay đổi
        hashtagService.syncPostHashtags(post, post.getContent());
        List<String> tags = hashtagService.getHashtagNamesByPostId(post.getId());

        boolean openedFromPrivate = previousPrivacy == PostPrivacy.PRIVATE && post.getPrivacy() != PostPrivacy.PRIVATE;
        if (contentChanged || openedFromPrivate) {
            moderationEvent.fire(new PostSubmittedForModerationEvent(
                    post.getId(),
                    post.getAuthor().getId(),
                    post.getAuthor().getRole(),
                    post.getPrivacy(),
                    post.getContent(),
                    tags,
                    true
            ));
        }

        return PostResponseDTO.fromEntity(post, tags);
    }

    private void enforceKeywordPolicy(UUID authorId, String content) {
        try {
            keywordFilter.checkForBlocking(content, List.of())
                    .ifPresent(result -> {
                        String category = result.category() == null || result.category().isBlank()
                                ? "OTHER" : result.category();
                        try {
                            notificationService.notifyContentPolicyViolation(
                                    authorId,
                                    authorId,
                                    "Bài viết không được chấp nhận vì vi phạm Chính sách cộng đồng (" + category + ")."
                            );
                        } catch (RuntimeException notificationFailure) {
                            // Không được làm cho nội dung vi phạm được lưu thành công nếu cảnh báo lỗi.
                        }
                        throw new ContentPolicyViolationException(category);
                    });
        } catch (ContentPolicyViolationException violation) {
            throw violation;
        } catch (RuntimeException filterFailure) {
            // Không fail-open khi Database/cache moderation gặp lỗi trong luồng đăng bài.
            throw filterFailure;
        }
    }

    @Override
    @Transactional
    public void deletePost(UUID currentUserId, UUID postId) {
        Post post = postRepo.findActiveById(postId)
                .orElseThrow(() -> new NotFoundException("Bài viết không tồn tại hoặc đã bị xóa"));

        User currentUser = userRepo.findByIdOptional(currentUserId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy thông tin người dùng thực hiện thao tác"));

        boolean isAuthor = post.getAuthor().getId().equals(currentUserId);
        boolean isAdmin = currentUser.getRole() == SystemRole.ADMIN;

        // Chỉ tác giả hoặc ADMIN mới được xóa
        if (!isAuthor && !isAdmin) {
            throw new ForbiddenException("Bạn không có quyền xóa bài viết này");
        }

        // Xóa mềm: Bật cờ is_deleted = true
        post.set_deleted(true);

        // Giảm usage_count và gỡ liên kết hashtag
        hashtagService.removePostHashtags(post.getId());
    }

    @Override
    @Transactional
    public PostResponseDTO setPinPost(UUID postId, boolean isPinned) {
        Post post = postRepo.findActiveByIdWithDetails(postId)
                .orElseThrow(() -> new NotFoundException("Bài viết không tồn tại hoặc đã bị xóa"));

        post.setPinned(isPinned);
        postRepo.persist(post);

        List<String> hashtags = hashtagService.getHashtagNamesByPostId(postId);
        return PostResponseDTO.fromEntity(post, hashtags);
    }

    @Override
    public PageResponseDTO<AdminPostResponseDTO> getAdminPosts(
            int page,
            int size,
            String keyword,
            boolean pinnedOnly
    ) {
        int pageIndex = Math.max(0, page);
        int pageSize = Math.min(Math.max(1, size), 50);

        Page pageable = Page.of(pageIndex, pageSize);
        PanacheQuery<Post> query = postRepo.findAdminPosts(pageable, keyword, pinnedOnly);
        List<Post> posts = query.list();

        if (posts.isEmpty()) {
            return PageResponseDTO.of(
                    Collections.emptyList(),
                    query.page().index,
                    query.page().size,
                    query.count(),
                    query.pageCount()
            );
        }

        List<UUID> postIds = posts.stream()
                .map(Post::getId)
                .toList();
        Map<UUID, List<String>> hashtagsByPost = hashtagService.getHashtagNamesByPostIds(postIds);
        Map<UUID, List<AdminPostMediaDTO>> mediaByPost = postMediaRepo.findByPostIds(postIds).stream()
                .collect(Collectors.groupingBy(
                        media -> media.getPost().getId(),
                        Collectors.mapping(AdminPostMediaDTO::fromEntity, Collectors.toList())
                ));
        Map<UUID, Long> reportsByPost = reportRepo.countPostReportsByTargetIds(postIds);

        List<AdminPostResponseDTO> items = posts.stream()
                .map(post -> new AdminPostResponseDTO(
                        post.getId(),
                        new AdminPostAuthorDTO(
                                post.getAuthor().getId(),
                                post.getAuthor().getUsername(),
                                post.getAuthor().getAvatar_url(),
                                post.getAuthor().getRole()
                        ),
                        post.getContent(),
                        post.getPrivacy(),
                        mediaByPost.getOrDefault(post.getId(), Collections.emptyList()),
                        hashtagsByPost.getOrDefault(post.getId(), Collections.emptyList()),
                        post.getCreatedAt(),
                        post.getUpdatedAt(),
                        post.isPinned(),
                        post.is_edited(),
                        new AdminPostMetricsDTO(
                                post.getLike_count(),
                                post.getComment_count(),
                                reportsByPost.getOrDefault(post.getId(), 0L)
                        )
                ))
                .toList();

        return PageResponseDTO.of(items, query.page().index, query.page().size, query.count(), query.pageCount());
    }

    @Override
    public PageResponseDTO<PostResponseDTO> getTrendingPosts(
            int page,
            int size
    ) {
        int pageIndex = Math.max(0, page);
        int pageSize = Math.min(Math.max(1, size), 50);

        Page pageable = Page.of(pageIndex, pageSize);

        PanacheQuery<Post> query =
                postRepo.findTrendingPosts(pageable);

        List<PostResponseDTO> items = query.list()
                .stream()
                .map(p -> PostResponseDTO.fromEntity(
                        p,
                        hashtagService.getHashtagNamesByPostId(p.getId())
                ))
                .toList();

        return PageResponseDTO.of(
                items,
                query.page().index,
                query.page().size,
                query.count(),
                query.pageCount()
        );
    }


}

