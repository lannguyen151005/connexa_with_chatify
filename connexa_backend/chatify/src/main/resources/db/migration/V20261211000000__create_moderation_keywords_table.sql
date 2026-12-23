-- Bảng quản lý từ khóa kiểm duyệt (Keyword Moderation)
-- Chuyển từ hard-code trong ModerationKeywordFilter sang cơ sở dữ liệu động.
-- Các từ khóa đơn lẻ có nguy cơ false positive khi bỏ dấu (ví dụ: 'lồn'→'lon' trùng 'lớn',
-- 'cặc'→'cac' trùng 'các', 'đĩ'→'di' trùng 'đi', 'buồi'→'buoi' trùng 'buổi')
-- được giữ trong hard-coded pattern của ModerationKeywordFilter (chế độ có dấu) và KHÔNG đưa vào bảng này.

CREATE TABLE IF NOT EXISTS moderation_keywords (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    keyword VARCHAR(255) NOT NULL,
    normalized_keyword VARCHAR(255) NOT NULL,
    category VARCHAR(100) NOT NULL DEFAULT 'Khác',
    severity VARCHAR(20) NOT NULL DEFAULT 'HIGH',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_moderation_keywords_normalized UNIQUE (normalized_keyword)
);

-- Index phục vụ truy vấn từ khóa đang hoạt động
CREATE INDEX IF NOT EXISTS idx_moderation_keywords_enabled ON moderation_keywords(enabled);
CREATE INDEX IF NOT EXISTS idx_moderation_keywords_category ON moderation_keywords(category);
CREATE INDEX IF NOT EXISTS idx_moderation_keywords_normalized ON moderation_keywords(normalized_keyword);

-- ============================================================
-- SEED DATA: chuyển các từ khóa hard-code từ ModerationKeywordFilter
-- ============================================================

-- Xúc phạm & Quấy rối (cụm từ có dấu)
INSERT INTO moderation_keywords (keyword, normalized_keyword, category, severity, enabled, created_at, updated_at) VALUES
('địt mẹ', 'dit me', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('địt mẹ mày', 'dit me may', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('địt con mẹ', 'dit con me', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('địt cụ', 'dit cu', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('đụ má', 'du ma', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('đụ mẹ', 'du me', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('vãi lồn', 'vai lon', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('chó đẻ', 'cho de', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('óc chó', 'oc cho', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('súc vật', 'suc vat', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Xúc phạm & Quấy rối (viết tắt / không dấu / lách luật đơn giản)
INSERT INTO moderation_keywords (keyword, normalized_keyword, category, severity, enabled, created_at, updated_at) VALUES
('dmm', 'dmm', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('dcm', 'dcm', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('dkm', 'dkm', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('dm may', 'dm may', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('dm tui bay', 'dm tui bay', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('dm chung may', 'dm chung may', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('vailon', 'vailon', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('vcl', 'vcl', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('vkl', 'vkl', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('clmm', 'clmm', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('clgt', 'clgt', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mat lon', 'mat lon', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('xam lon', 'xam lon', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('thang lon', 'thang lon', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cai lon', 'cai lon', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('con cac', 'con cac', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cai cac', 'cai cac', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('dau buoi', 'dau buoi', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('con di', 'con di', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('thang cho', 'thang cho', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('con cho chet', 'con cho chet', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('ditmemay', 'ditmemay', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('duma', 'duma', 'Xúc phạm & Quấy rối', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Cờ bạc & Cá độ (cụm từ có dấu)
-- 'cờ bạc' giữ trong hard-coded ACCENTED_GAMBLING_PATTERN của ModerationKeywordFilter
-- để tránh false positive với "có bác" (hoặc 'co bac' khi bỏ dấu)
INSERT INTO moderation_keywords (keyword, normalized_keyword, category, severity, enabled, created_at, updated_at) VALUES
('cá độ', 'ca do', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cá cược', 'ca cuoc', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('tài xỉu', 'tai xiu', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('xóc đĩa', 'xoc dia', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('lô đề', 'lo de', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('nổ hũ', 'no hu', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('bắn cá đổi thưởng', 'ban ca doi thuong', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Cờ bạc & Cá độ (viết tắt / không dấu)
INSERT INTO moderation_keywords (keyword, normalized_keyword, category, severity, enabled, created_at, updated_at) VALUES
('co bac truc tuyen', 'co bac truc tuyen', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('choi co bac', 'choi co bac', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('danh bac', 'danh bac', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('song bac', 'song bac', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('ca do bong da', 'ca do bong da', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('ca cuoc bong da', 'ca cuoc bong da', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('tai xiu online', 'tai xiu online', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('choi tai xiu', 'choi tai xiu', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('xoc dia online', 'xoc dia online', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('lo de online', 'lo de online', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('danh lo de', 'danh lo de', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('ghi lo de', 'ghi lo de', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('nha cai uy tin', 'nha cai uy tin', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('no hu doi thuong', 'no hu doi thuong', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('keo nha cai', 'keo nha cai', 'Tệ nạn xã hội', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Gian lận & Lừa đảo (viết không dấu)
INSERT INTO moderation_keywords (keyword, normalized_keyword, category, severity, enabled, created_at, updated_at) VALUES
('cam ket loi nhuan', 'cam ket loi nhuan', 'Gian lận & Lừa đảo', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('chuyen khoan truoc de nhan', 'chuyen khoan truoc de nhan', 'Gian lận & Lừa đảo', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('coc tien truoc', 'coc tien truoc', 'Gian lận & Lừa đảo', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('viec nhe luong cao', 'viec nhe luong cao', 'Gian lận & Lừa đảo', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('ban tai khoan ngan hang', 'ban tai khoan ngan hang', 'Gian lận & Lừa đảo', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('the atm khong chinh chu', 'the atm khong chinh chu', 'Gian lận & Lừa đảo', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);