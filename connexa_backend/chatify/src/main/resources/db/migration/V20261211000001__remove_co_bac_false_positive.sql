-- Xóa từ khóa 'cờ bạc' đã được seed sai (gây false positive với "có bác")
-- 'cờ bạc' được giữ trong ACCENTED_GAMBLING_PATTERN của ModerationKeywordFilter
DELETE FROM moderation_keywords WHERE normalized_keyword = 'co bac';