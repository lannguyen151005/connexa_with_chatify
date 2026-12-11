-- Thêm cột match_mode vào bảng moderation_keywords
ALTER TABLE moderation_keywords ADD COLUMN IF NOT EXISTS match_mode VARCHAR(30) NOT NULL DEFAULT 'ACCENT_INSENSITIVE';

-- Cập nhật các hàng đã tồn tại (nếu có)
UPDATE moderation_keywords SET match_mode = 'ACCENT_INSENSITIVE' WHERE match_mode IS NULL;