package alan.nguyen.service.moderation;

import alan.nguyen.dto.moderation.PostModerationResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Bộ lọc tiền kiểm cục bộ (Tầng 1) phát hiện nhanh từ ngữ thô tục, cờ bạc và lừa đảo tiếng Việt
 * (hỗ trợ có dấu, không dấu và ký tự lách luật) mà không phụ thuộc xác suất của LLM.
 * <p>
 * Từ khóa được tải động từ bảng {@code moderation_keywords} qua {@link ModerationKeywordService}.
 * Cache được tải lại ngay khi Admin thay đổi (không cần restart ứng dụng).
 * Thuật toán chuẩn hóa/ký tự lách luật được giữ trong Java; danh sách keyword không nằm trong code.
 */
@ApplicationScoped
public class ModerationKeywordFilter {

    @Inject
    ModerationKeywordService keywordService;

    public Optional<PostModerationResult> check(String content, List<String> hashtags) {
        return checkInternal(content, hashtags, true);
    }

    /** Chỉ trả về match có thể chặn luồng đăng/sửa; REVIEW_ONLY luôn được bỏ qua. */
    public Optional<PostModerationResult> checkForBlocking(String content, List<String> hashtags) {
        return checkInternal(content, hashtags, false);
    }

    private Optional<PostModerationResult> checkInternal(String content, List<String> hashtags,
                                                         boolean includeReviewOnly) {
        if ((content == null || content.isBlank()) && (hashtags == null || hashtags.isEmpty())) {
            return Optional.empty();
        }

        String combined = buildCombinedText(content, hashtags);

        // Keyword cụ thể chỉ được lấy từ Database; Java chỉ thực hiện chuẩn hóa.
        Optional<PostModerationResult> dbResult = checkDatabaseKeywords(combined, includeReviewOnly);
        return dbResult;
    }

    /**
     * Kiểm tra nội dung với danh sách từ khóa đang hoạt động từ Database.
     * Chuẩn hóa văn bản rồi khớp whole-word với normalizedKeyword của mỗi từ khóa.
     */
    private Optional<PostModerationResult> checkDatabaseKeywords(String combined, boolean includeReviewOnly) {
        try {
            List<ModerationKeywordService.KeywordEntry> entries = keywordService.getActiveKeywords();
            for (ModerationKeywordService.KeywordEntry entry : entries) {
                if (!includeReviewOnly && "REVIEW_ONLY".equals(entry.matchMode)) {
                    continue;
                }
                String text = "ACCENT_SENSITIVE".equals(entry.matchMode)
                        ? ModerationKeywordService.normalizeKeepingAccents(combined)
                        : ModerationKeywordService.normalizeKeyword(combined);
                if (entry.pattern.matcher(text).find()) {
                    return Optional.of(new PostModerationResult(
                            true,
                            entry.keyword.getCategory(),
                            "REVIEW_ONLY".equals(entry.matchMode) ? 0.70 : 1.0,
                            "Phát hiện keyword: " + entry.keyword.getKeyword()
                    ));
                }
            }
        } catch (Exception e) {
            // Nếu DB chưa sẵn sàng, không tự động dùng một danh sách keyword dự phòng trong code.
            org.jboss.logging.Logger.getLogger(ModerationKeywordFilter.class)
                    .warnf(e, "Không thể tải từ khóa từ DB");
        }
        return Optional.empty();
    }

    private String buildCombinedText(String content, List<String> hashtags) {
        StringBuilder sb = new StringBuilder();
        if (content != null) {
            sb.append(content);
        }
        if (hashtags != null && !hashtags.isEmpty()) {
            sb.append(' ').append(String.join(" ", hashtags));
        }
        return sb.toString();
    }

}

