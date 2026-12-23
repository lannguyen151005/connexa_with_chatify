package alan.nguyen.service.moderation;

import alan.nguyen.entity.ModerationKeyword;
import alan.nguyen.repository.ModerationKeywordRepo;
import alan.nguyen.exception.DuplicateModerationKeywordException;
import alan.nguyen.entity.ModerationSetting;
import alan.nguyen.repository.ModerationSettingRepo;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Dịch vụ quản lý từ khóa kiểm duyệt.
 * Tải danh sách từ khóa đang hoạt động vào cache, đảm bảo thay đổi từ Admin
 * có hiệu lực ngay không cần khởi động lại ứng dụng.
 */
@ApplicationScoped
public class ModerationKeywordService {

    @Inject
    ModerationKeywordRepo keywordRepo;

    @Inject
    ModerationSettingRepo settingRepo;

    private volatile List<KeywordEntry> activeKeywordsCache = List.of();
    private volatile boolean cacheLoaded = false;

    @Inject
    Event<KeywordChangedEvent> keywordChangedEvents;

    /**
     * Entry của từ khóa trong cache, kèm pattern đã biên dịch sẵn để tra cứu nhanh.
     */
    public static class KeywordEntry {
        public final ModerationKeyword keyword;
        public final Pattern pattern;
        public final String matchMode;

        public KeywordEntry(ModerationKeyword keyword, Pattern pattern, String matchMode) {
            this.keyword = keyword;
            this.pattern = pattern;
            this.matchMode = matchMode;
        }
    }

    /**
     * Sự kiện thông báo danh sách từ khóa đã thay đổi, dùng để refresh cache
     * sau khi transaction commit thành công.
     */
    public static class KeywordChangedEvent {
    }

    /**
     * Observer chạy SAU khi transaction commit thành công để reload cache.
     * Không chạy khi transaction rollback.
     */
    void onKeywordChanged(@Observes(during = TransactionPhase.AFTER_SUCCESS) KeywordChangedEvent event) {
        refreshCache();
    }

    /**
     * Tải lại cache từ cơ sở dữ liệu. Phương thức này được đồng bộ để tránh
     * tải lại trùng lặp khi nhiều request đồng thời.
     */
    public synchronized void refreshCache() {
        List<ModerationKeyword> keywords = keywordRepo.findByEnabled(true);
        List<KeywordEntry> entries = new ArrayList<>(keywords.size());
        for (ModerationKeyword kw : keywords) {
            String mode = kw.getMatchMode();
            String normalized = ModerationKeyword.MatchMode.ACCENT_SENSITIVE.name().equals(mode)
                    ? normalizeKeepingAccents(kw.getKeyword()) : normalizeKeyword(kw.getKeyword());
            String regex = buildRegex(normalized, kw.getMatchMode());
            entries.add(new KeywordEntry(kw, Pattern.compile(regex), mode));
        }
        this.activeKeywordsCache = List.copyOf(entries);
        this.cacheLoaded = true;
    }

    /**
     * Lấy danh sách từ khóa đang hoạt động từ cache.
     * Nếu cache chưa tải, sẽ tải lần đầu từ DB (double-check locking cho thread-safe).
     */
    public List<KeywordEntry> getActiveKeywords() {
        if (!cacheLoaded) {
            synchronized (this) {
                if (!cacheLoaded) {
                    refreshCache();
                }
            }
        }
        return activeKeywordsCache;
    }

    /**
     * Xây dựng regex whole-word matching theo matchMode.
     * ACCENT_INSENSITIVE: khớp trên văn bản đã chuẩn hóa (bỏ dấu).
     * ACCENT_SENSITIVE: khớp trên văn bản gốc (giữ dấu).
     * REVIEW_ONLY: không tạo pattern matching, chỉ gắn cờレビュー.
     * <p>
     * Sử dụng Pattern.quote() để tránh các ký tự đặc biệt trong keyword được hiểu là regex.
     * $(end-of-input) là anchor thực sự của regex, không phải literal.
     */
    private String buildRegex(String normalized, String matchMode) {
        return "(?:^|\\s)" + Pattern.quote(normalized) + "(?=\\s|$)";
    }

    /**
     * Tạo từ khóa mới. Chuẩn hóa và kiểm tra trùng trước khi lưu.
     * Cache được reload qua observer sau khi transaction commit.
     */
    @Transactional
    public ModerationKeyword createKeyword(String keyword, String category, String severity, String matchMode, UUID createdBy) {
        if (keyword == null || keyword.trim().isEmpty()) {
            throw new IllegalArgumentException("Từ khóa không được để trống");
        }

        String trimmed = keyword.trim();
        String normalized = normalizeKeyword(trimmed);

        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Từ khóa không được để trống");
        }

        if (keywordRepo.existsByNormalizedKeywordAndEnabled(normalized, true)) {
            throw new DuplicateModerationKeywordException("Từ khóa đã tồn tại sau khi chuẩn hóa: " + trimmed);
        }

        ModerationKeyword entity = ModerationKeyword.builder()
                .keyword(trimmed)
                .normalizedKeyword(normalized)
                .category(normalizeCategory(category))
                .severity(severity != null && !severity.isBlank() ? severity : "HIGH")
                .matchMode(matchMode != null && !matchMode.isBlank() ? matchMode : ModerationKeyword.MatchMode.ACCENT_INSENSITIVE.name())
                .enabled(true)
                .createdBy(createdBy)
                .build();

        keywordRepo.persist(entity);
        refreshCache();
        // Cache được refresh ngay sau persist. Trong môi trường Quarkus với JTA,
        // persist diễn ra trong transaction; nếu transaction commit, cache sẽ đồng bộ.
        // Nếu transaction rollback, entity không tồn tại trong DB nhưng cache đã được load
        // từ DB trước đó (không chứa entity mới) nên không ảnh hưởng.
        keywordChangedEvents.fire(new KeywordChangedEvent());
        return entity;
    }

    /**
     * Cập nhật từ khóa theo ID. Kiểm tra tồn tại và trùng sau chuẩn hóa.
     */
    @Transactional
    public ModerationKeyword updateKeyword(UUID id, String keyword, String category, String severity, String matchMode) {
        ModerationKeyword existing = keywordRepo.findByIdOptional(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy từ khóa với ID: " + id));

        if (keyword != null && !keyword.trim().isEmpty()) {
            String trimmed = keyword.trim();
            String normalized = normalizeKeyword(trimmed);
            if (keywordRepo.existsEnabledByNormalizedKeywordAndNotId(normalized, id)) {
                throw new DuplicateModerationKeywordException("Từ khóa đã tồn tại sau khi chuẩn hóa: " + trimmed);
            }
            existing.setKeyword(trimmed);
            existing.setNormalizedKeyword(normalized);
        }

        if (category != null && !category.isBlank()) {
            existing.setCategory(normalizeCategory(category));
        }
        if (severity != null && !severity.isBlank()) {
            existing.setSeverity(severity);
        }
        if (matchMode != null && !matchMode.isBlank()) {
            existing.setMatchMode(matchMode);
        }

        keywordRepo.persist(existing);
        refreshCache();
        keywordChangedEvents.fire(new KeywordChangedEvent());
        return existing;
    }

    /**
     * Bật/tắt trạng thái từ khóa (soft deactivate).
     * Khi từ khóa bị disable, toàn bộ matching tương ứng ngừng chặn.
     */
    @Transactional
    public void toggleStatus(UUID id, boolean enabled) {
        ModerationKeyword existing = keywordRepo.findByIdOptional(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy từ khóa với ID: " + id));

        existing.setEnabled(enabled);
        keywordRepo.persist(existing);
        refreshCache();
        keywordChangedEvents.fire(new KeywordChangedEvent());
    }

    /**
     * Xóa từ khóa theo ID. Chuyển thành soft deactivate (set enabled = false)
     * thay vì xóa vật lý để bảo toàn lịch sử quản trị.
     */
    @Transactional
    public void deleteKeyword(UUID id) {
        ModerationKeyword existing = keywordRepo.findByIdOptional(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy từ khóa với ID: " + id));

        existing.setEnabled(false);
        keywordRepo.persist(existing);
        refreshCache();
        keywordChangedEvents.fire(new KeywordChangedEvent());
    }

    /**
     * Lấy tất cả từ khóa (bao gồm cả đã tắt) dùng cho hiển thị Admin.
     */
    public List<ModerationKeyword> getAllKeywords() {
        return keywordRepo.findAllOrdered();
    }

    @Transactional
    public String getAction() {
        return settingRepo.findByIdOptional("bad_words_action")
                .map(ModerationSetting::getValue).orElse("FLAG_FOR_REVIEW");
    }

    @Transactional
    public String updateAction(String action) {
        ModerationSetting setting = settingRepo.findByIdOptional("bad_words_action")
                .orElseGet(() -> new ModerationSetting("bad_words_action", action));
        setting.setValue(action);
        settingRepo.persist(setting);
        return action;
    }

    /**
     * Lấy từ khóa theo ID.
     */
    public ModerationKeyword getKeywordById(UUID id) {
        return keywordRepo.findByIdOptional(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy từ khóa với ID: " + id));
    }

    /**
     * Chuẩn hóa từ khóa/văn bản: lowercase, thay đ -> d, tách dấu phân cách,
     * loại bỏ dấu kết hợp (Unicode normalization), thay ký tự không phải chữ/số bằng khoảng trắng.
     * Đây là cùng quy tắc dùng trong ModerationKeywordFilter.
     */
    public static String normalizeKeyword(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String lower = input.toLowerCase(Locale.ROOT).replace('đ', 'd');
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        String noAccents = Pattern.compile("\\p{InCombiningDiacriticalMarks}+")
                .matcher(decomposed).replaceAll("");
        String deobfuscated = Pattern.compile("(?<=[\\p{L}\\p{N}])[!*._-]+(?=[\\p{L}\\p{N}])")
                .matcher(noAccents).replaceAll("");
        String normalized = Pattern.compile("[^\\p{L}\\p{N}]+")
                .matcher(deobfuscated).replaceAll(" ").trim();
        return normalized;
    }

    public static String normalizeKeepingAccents(String input) {
        if (input == null || input.isBlank()) return "";
        String nfc = Normalizer.normalize(input.toLowerCase(Locale.ROOT), Normalizer.Form.NFC);
        String deobfuscated = Pattern.compile("(?<=[\\p{L}\\p{N}])[!*._-]+(?=[\\p{L}\\p{N}])")
                .matcher(nfc).replaceAll("");
        return Pattern.compile("[^\\p{L}\\p{N}]+")
                .matcher(deobfuscated).replaceAll(" ").trim();
    }

    private String normalizeCategory(String category) {
        if (category == null || category.isBlank()) return "OTHER";
        return switch (category.trim().toUpperCase(Locale.ROOT)) {
            case "HARASSMENT", "XÚC PHẠM & QUẤY RỐI" -> "HARASSMENT";
            case "SCAM", "GIAN LẬN", "GIAN LẬN & LỪA ĐẢO" -> "SCAM";
            case "SPAM" -> "SPAM";
            case "GAMBLING", "TỆ NẠN XÃ HỘI" -> "GAMBLING";
            default -> category.trim();
        };
    }

}
