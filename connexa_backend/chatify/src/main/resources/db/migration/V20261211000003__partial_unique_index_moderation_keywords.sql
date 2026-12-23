-- Thay đổi unique constraint thành partial unique index chỉ áp dụng cho từ khóa đang hoạt động (enabled = true)
-- Điều này cho phép từ khóa bị disable không chặn việc thêm từ khóa mới có normalized_keyword trùng

-- Xóa unique constraint cũ (áp dụng cho tất cả hàng, kể cả disabled)
ALTER TABLE moderation_keywords DROP CONSTRAINT IF EXISTS uq_moderation_keywords_normalized;

-- Tạo partial unique index: chỉ đảm bảo tính duy nhất cho normalized_keyword khi enabled = true
CREATE UNIQUE INDEX IF NOT EXISTS uq_moderation_keywords_normalized_enabled
    ON moderation_keywords(normalized_keyword)
    WHERE enabled = true;