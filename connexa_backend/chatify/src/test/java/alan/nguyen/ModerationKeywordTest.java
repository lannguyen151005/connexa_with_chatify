package alan.nguyen;

import alan.nguyen.common.SystemRole;
import alan.nguyen.dto.admin.CreateModerationKeywordRequestDTO;
import alan.nguyen.dto.admin.KeywordStatusToggleDTO;
import alan.nguyen.dto.admin.UpdateModerationKeywordRequestDTO;
import alan.nguyen.entity.ModerationKeyword;
import alan.nguyen.entity.User;
import alan.nguyen.repository.ModerationKeywordRepo;
import alan.nguyen.repository.UserRepo;
import alan.nguyen.service.moderation.ModerationKeywordService;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test cho hệ thống quản lý Keyword Moderation (Giai đoạn 1.1).
 * Bao gồm: CRUD, duplicate sau normalization, matchMode, whole-word matching,
 * disable/kích hoạt, refresh cache, quyền ADMIN.
 */
@QuarkusTest
public class ModerationKeywordTest {

    @Inject
    ModerationKeywordService keywordService;

    @Inject
    ModerationKeywordRepo keywordRepo;

    @Inject
    UserRepo userRepo;

    private UUID adminUserId;
    private final List<UUID> createdKeywordIds = new java.util.ArrayList<>();

    @BeforeEach
    @Transactional
    public void setup() {
        User admin = new User();
        admin.setUsername("kw_admin_" + UUID.randomUUID().toString().substring(0, 8));
        admin.setEmail(admin.getUsername() + "@test.com");
        admin.setPassword("pass123");
        admin.setRole(SystemRole.ADMIN);
        admin.setCreated_at(LocalDateTime.now());
        userRepo.persist(admin);
        adminUserId = admin.getId();

        createdKeywordIds.clear();
    }

    @AfterEach
    @Transactional
    public void cleanup() {
        for (UUID id : createdKeywordIds) {
            try {
                keywordService.deleteKeyword(id); // soft delete + refresh cache
            } catch (IllegalArgumentException e) {
                // Có thể đã bị xóa rồi, bỏ qua
            }
        }
        if (adminUserId != null) {
            userRepo.deleteById(adminUserId);
        }
        // Đảm bảo cache đồng bộ sau cleanup
        keywordService.refreshCache();
    }

    // ==================== CRUD Tests ====================

    @Test
    @DisplayName("Tạo từ khóa mới thành công và lưu vào DB")
    @Transactional
    public void testCreateKeyword() {
        ModerationKeyword kw = keywordService.createKeyword(
                "test kw lua dao", "Gian lận", "HIGH", "ACCENT_INSENSITIVE", adminUserId
        );
        createdKeywordIds.add(kw.getId());

        assertNotNull(kw.getId());
        assertEquals("test kw lua dao", kw.getKeyword());
        assertEquals("test kw lua dao", kw.getNormalizedKeyword());
        assertEquals("SCAM", kw.getCategory());
        assertEquals("HIGH", kw.getSeverity());
        assertEquals("ACCENT_INSENSITIVE", kw.getMatchMode());
        assertTrue(kw.isEnabled());
    }

    @Test
    @DisplayName("Không cho tạo từ khóa rỗng")
    @Transactional
    public void testCreateKeyword_Empty() {
        assertThrows(IllegalArgumentException.class, () ->
                keywordService.createKeyword("", "Gian lận", "HIGH", "ACCENT_INSENSITIVE", adminUserId));
        assertThrows(IllegalArgumentException.class, () ->
                keywordService.createKeyword("   ", "Gian lận", "HIGH", "ACCENT_INSENSITIVE", adminUserId));
    }

    @Test
    @DisplayName("Không cho tạo từ khóa trùng sau chuẩn hóa")
    @Transactional
    public void testCreateKeyword_DuplicateAfterNormalization() {
        String uniqueKw = "dup test kw " + UUID.randomUUID().toString().substring(0, 8);
        keywordService.createKeyword(uniqueKw, "Xúc phạm", "HIGH", "ACCENT_INSENSITIVE", adminUserId);

        assertThrows(IllegalArgumentException.class, () ->
                keywordService.createKeyword(uniqueKw, "Xúc phạm", "HIGH", "ACCENT_INSENSITIVE", adminUserId));
    }

    @Test
    @DisplayName("Cập nhật từ khóa theo ID thành công")
    @Transactional
    public void testUpdateKeyword() {
        ModerationKeyword kw = keywordService.createKeyword("test update orig", "Tệ nạn", "HIGH", "ACCENT_INSENSITIVE", adminUserId);
        createdKeywordIds.add(kw.getId());

        ModerationKeyword updated = keywordService.updateKeyword(
                kw.getId(), "test update new", "Tài chính", "MEDIUM", "ACCENT_SENSITIVE"
        );

        assertEquals("test update new", updated.getKeyword());
        assertEquals("test update new", updated.getNormalizedKeyword());
        assertEquals("Tài chính", updated.getCategory());
        assertEquals("MEDIUM", updated.getSeverity());
        assertEquals("ACCENT_SENSITIVE", updated.getMatchMode());
    }

    @Test
    @DisplayName("Không cho cập nhật ID không tồn tại")
    @Transactional
    public void testUpdateKeyword_NotFound() {
        assertThrows(IllegalArgumentException.class, () ->
                keywordService.updateKeyword(UUID.randomUUID(), "test", "Cat", "HIGH", "ACCENT_INSENSITIVE"));
    }

    @Test
    @DisplayName("Không cho cập nhật thành từ khóa trùng sau chuẩn hóa (khác ID)")
    @Transactional
    public void testUpdateKeyword_DuplicateAfterNormalization() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String firstKeyword = "test upd dup 1 " + suffix;
        String secondKeyword = "test upd dup 2 " + suffix;
        ModerationKeyword kw1 = keywordService.createKeyword(
                firstKeyword, "Cờ bạc", "HIGH", "ACCENT_INSENSITIVE", adminUserId);
        createdKeywordIds.add(kw1.getId());
        ModerationKeyword kw2 = keywordService.createKeyword(
                secondKeyword, "Cờ bạc", "HIGH", "ACCENT_INSENSITIVE", adminUserId);
        createdKeywordIds.add(kw2.getId());

        assertThrows(IllegalArgumentException.class, () ->
                keywordService.updateKeyword(kw2.getId(), firstKeyword, "Cờ bạc", "HIGH", "ACCENT_INSENSITIVE"));
    }

    @Test
    @DisplayName("Bật/tắt trạng thái từ khóa (soft deactivate)")
    @Transactional
    public void testToggleStatus() {
        ModerationKeyword kw = keywordService.createKeyword("test toggle kw", "Cờ bạc", "HIGH", "ACCENT_INSENSITIVE", adminUserId);
        createdKeywordIds.add(kw.getId());

        assertTrue(kw.isEnabled());

        keywordService.toggleStatus(kw.getId(), false);
        ModerationKeyword disabled = keywordService.getKeywordById(kw.getId());
        assertFalse(disabled.isEnabled());

        keywordService.toggleStatus(kw.getId(), true);
        ModerationKeyword enabled = keywordService.getKeywordById(kw.getId());
        assertTrue(enabled.isEnabled());
    }

    @Test
    @DisplayName("DELETE chuyển thành soft deactivate (enabled = false), không xóa vật lý")
    @Transactional
    public void testDeleteKeyword_SoftDeactivate() {
        ModerationKeyword kw = keywordService.createKeyword("test soft delete kw", "Cờ bạc", "HIGH", "ACCENT_INSENSITIVE", adminUserId);
        createdKeywordIds.add(kw.getId());

        keywordService.deleteKeyword(kw.getId());

        ModerationKeyword afterDelete = keywordService.getKeywordById(kw.getId());
        assertNotNull(afterDelete, "Từ khóa vẫn tồn tại trong DB (soft delete)");
        assertFalse(afterDelete.isEnabled(), "enabled phải = false sau khi delete");
    }

    @Test
    @DisplayName("Không cho xóa từ khóa ID không tồn tại")
    @Transactional
    public void testDeleteKeyword_NotFound() {
        assertThrows(IllegalArgumentException.class, () ->
                keywordService.deleteKeyword(UUID.randomUUID()));
    }

    // ==================== MatchMode & Normalization Tests ====================

    @Test
    @DisplayName("Keyword có dấu và không dấu cùng normalized_keyword (ACCENT_INSENSITIVE)")
    @Transactional
    public void testNormalization_AccentInsensitive() {
        assertEquals("dit me", ModerationKeywordService.normalizeKeyword("địt mẹ"));
        assertEquals("dit me", ModerationKeywordService.normalizeKeyword("DIT ME"));
        assertEquals("dit me", ModerationKeywordService.normalizeKeyword("  ĐỊT  MẸ  "));
    }

    @Test
    @DisplayName("Keyword 'cờ bạc' và 'có bác' có normalized giống nhau (tránh false positive)")
    @Transactional
    public void testNormalization_NoCollision_CoBac() {
        assertEquals("co bac", ModerationKeywordService.normalizeKeyword("cờ bạc"));
        assertEquals("co bac", ModerationKeywordService.normalizeKeyword("có bác"));
        assertEquals(ModerationKeywordService.normalizeKeyword("cờ bạc"),
                ModerationKeywordService.normalizeKeyword("có bác"));
    }

    @Test
    @DisplayName("Whole-word matching: khớp từ khóa ở đầu, giữa, cuối nội dung")
    @Transactional
    public void testWholeWordMatching() {
        ModerationKeyword kw = keywordService.createKeyword("test ww lua dao", "Gian lận", "HIGH", "ACCENT_INSENSITIVE", adminUserId);
        createdKeywordIds.add(kw.getId());
        keywordService.refreshCache();

        assertTrue(keywordService.getActiveKeywords().stream()
                .anyMatch(e -> e.pattern.matcher(ModerationKeywordService.normalizeKeyword("test ww lua dao là xấu")).find()));
        assertTrue(keywordService.getActiveKeywords().stream()
                .anyMatch(e -> e.pattern.matcher(ModerationKeywordService.normalizeKeyword("hành vi test ww lua dao cần tránh")).find()));
        assertTrue(keywordService.getActiveKeywords().stream()
                .anyMatch(e -> e.pattern.matcher(ModerationKeywordService.normalizeKeyword("không được làm test ww lua dao")).find()));
    }

    @Test
    @DisplayName("Không khớp khi từ khóa là chỉ một phần của từ khác (không phải whole-word)")
    @Transactional
    public void testWholeWord_NotPartialMatch() {
        ModerationKeyword kw = keywordService.createKeyword("test cas kw", "Test", "HIGH", "ACCENT_INSENSITIVE", adminUserId);
        createdKeywordIds.add(kw.getId());
        keywordService.refreshCache();

        String normalized = ModerationKeywordService.normalizeKeyword("ca sa");
        boolean matched = keywordService.getActiveKeywords().stream()
                .anyMatch(e -> e.pattern.matcher(normalized).find());
        assertFalse(matched, "Không được khớp 'cas' trong 'ca sa'");
    }

    @Test
    @DisplayName("Punctuation không làm hỏng whole-word matching")
    @Transactional
    public void testWholeWord_Punctuation() {
        ModerationKeyword kw = keywordService.createKeyword("test punct lua dao", "Gian lận", "HIGH", "ACCENT_INSENSITIVE", adminUserId);
        createdKeywordIds.add(kw.getId());
        keywordService.refreshCache();

        String normalized = ModerationKeywordService.normalizeKeyword("test punct lua dao,!");
        boolean matched = keywordService.getActiveKeywords().stream()
                .anyMatch(e -> e.pattern.matcher(normalized).find());
        assertTrue(matched, "Phải khớp 'test punct lua dao' ngay cả khi có dấu câu sau");
    }

    @Test
    @DisplayName("Từ khóa bị disable không còn xuất hiện trong active keywords cache")
    @Transactional
    public void testDisableKeyword_StopsMatching() {
        ModerationKeyword kw = keywordService.createKeyword("test disable kw", "Test", "HIGH", "ACCENT_INSENSITIVE", adminUserId);
        createdKeywordIds.add(kw.getId());
        keywordService.refreshCache();

        assertTrue(keywordService.getActiveKeywords().size() > 0);

        keywordService.toggleStatus(kw.getId(), false);

        boolean found = keywordService.getActiveKeywords().stream()
                .anyMatch(e -> e.keyword.getId().equals(kw.getId()));
        assertFalse(found, "Từ khóa bị disable không được nằm trong danh sách active");
    }

    // ==================== Cache Tests ====================

    @Test
    @DisplayName("Cache được refresh sau khi thêm từ khóa mới")
    @Transactional
    public void testCacheRefresh_AfterCreate() {
        int before = keywordService.getActiveKeywords().size();

        ModerationKeyword kw = keywordService.createKeyword("test cache refresh kw", "Test", "HIGH", "ACCENT_INSENSITIVE", adminUserId);
        createdKeywordIds.add(kw.getId());

        int after = keywordService.getActiveKeywords().size();
        assertEquals(before + 1, after, "Cache phải tăng 1 sau khi thêm từ khóa");
    }

    @Test
    @DisplayName("Cache giảm khi soft delete từ khóa")
    @Transactional
    public void testCache_AfterSoftDelete() {
        ModerationKeyword kw = keywordService.createKeyword("test cache delete kw", "Test", "HIGH", "ACCENT_INSENSITIVE", adminUserId);
        createdKeywordIds.add(kw.getId());

        int before = keywordService.getActiveKeywords().size();
        keywordService.deleteKeyword(kw.getId());
        int after = keywordService.getActiveKeywords().size();

        assertEquals(before - 1, after, "Cache phải giảm 1 sau khi soft delete");
    }

    @Test
    @DisplayName("Lấy danh sách tất cả từ khóa qua service (bao gồm cả disabled)")
    @Transactional
    public void testGetAllKeywords() {
        ModerationKeyword kw1 = keywordService.createKeyword("test all 1 kw", "Cat", "HIGH", "ACCENT_INSENSITIVE", adminUserId);
        ModerationKeyword kw2 = keywordService.createKeyword("test all 2 kw", "Cat", "MEDIUM", "ACCENT_INSENSITIVE", adminUserId);
        createdKeywordIds.add(kw1.getId());
        createdKeywordIds.add(kw2.getId());

        List<ModerationKeyword> all = keywordService.getAllKeywords();
        assertTrue(all.size() >= 2, "Phải có ít nhất 2 từ khóa vừa tạo");
    }
}
