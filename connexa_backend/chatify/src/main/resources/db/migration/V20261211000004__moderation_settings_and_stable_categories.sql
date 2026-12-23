CREATE TABLE IF NOT EXISTS moderation_settings (
    setting_key VARCHAR(100) PRIMARY KEY,
    setting_value VARCHAR(100) NOT NULL
);

INSERT INTO moderation_settings(setting_key, setting_value)
VALUES ('bad_words_action', 'FLAG_FOR_REVIEW')
ON CONFLICT (setting_key) DO NOTHING;

UPDATE moderation_keywords SET category = 'HARASSMENT'
WHERE category = 'Xúc phạm & Quấy rối';
UPDATE moderation_keywords SET category = 'SCAM'
WHERE category = 'Gian lận & Lừa đảo';
UPDATE moderation_keywords SET category = 'GAMBLING'
WHERE category = 'Tệ nạn xã hội';
UPDATE moderation_keywords SET category = 'OTHER'
WHERE category IS NULL OR category = '' OR category = 'Khác';
