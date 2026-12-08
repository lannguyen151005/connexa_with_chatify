package alan.nguyen.service.moderation;

import alan.nguyen.dto.moderation.PostModerationResult;
import jakarta.enterprise.context.ApplicationScoped;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bộ lọc tiền kiểm cục bộ (Tầng 1) phát hiện nhanh từ ngữ thô tục, cờ bạc và lừa đảo tiếng Việt
 * (hỗ trợ có dấu, không dấu và ký tự lách luật) mà không phụ thuộc xác suất của LLM.
 */
@ApplicationScoped
public class ModerationKeywordFilter {

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    private static final Pattern NON_WORD_SPACES = Pattern.compile("[^\\p{L}\\p{N}]+");

    // 1. Khớp chính xác có dấu tiếng Việt (tránh nhầm từ bình thường như "lớn", "các", "có bác")
    private static final Pattern ACCENTED_HARASSMENT_PATTERN = Pattern.compile(
            "(?:^|\\s)(địt(?:\\s+mẹ(?:\\s+mày)?|\\s+con\\s+mẹ|\\s+cụ)?|đụ(?:\\s+má|\\s+mẹ)?|lồn|cặc|buồi|đĩ|điếm|vãi\\s+lồn|chó\\s+đẻ|óc\\s+chó|súc\\s+vật)(?=\\s|$)"
    );

    private static final Pattern ACCENTED_GAMBLING_PATTERN = Pattern.compile(
            "(?:^|\\s)(cờ\\s+bạc|cá\\s+độ|cá\\s+cược|tài\\s+xỉu|xóc\\s+đĩa|lô\\s+đề|nổ\\s+hũ|bắn\\s+cá\\s+đổi\\s+thưởng)(?=\\s|$)"
    );

    // 2. Khớp tiếng Việt không dấu & viết tắt rõ ràng (loại trừ từ có thể trùng nghĩa thường như "cac", "lon", "vl", "co bac")
    private static final Pattern UNACCENTED_HARASSMENT_PATTERN = Pattern.compile(
            "(?:^|\\s)(dit(?:\\s+me(?:\\s+may)?|\\s+con\\s+me|\\s+cu|\\s+bo)?|du\\s+(?:ma|me)|dmm|dcm|dkm|dm\\s+(?:may|tui\\s+bay|chung\\s+may)|vai\\s+lon|vailon|vcl|vkl|clmm|clgt|mat\\s+lon|xam\\s+lon|thang\\s+lon|cai\\s+lon|con\\s+cac|cai\\s+cac|dau\\s+buoi|oc\\s+cho|cho\\s+de|suc\\s+vat|con\\s+di|thang\\s+cho|con\\s+cho\\s+chet|ditmemay|duma)(?=\\s|$)"
    );

    private static final Pattern UNACCENTED_GAMBLING_PATTERN = Pattern.compile(
            "(?:^|\\s)(co\\s+bac\\s+(?:truc\\s+tuyen|online)|choi\\s+co\\s+bac|danh\\s+bac|song\\s+bac|ca\\s+do\\s+bong\\s+da|ca\\s+cuoc\\s+bong\\s+da|tai\\s+xiu\\s+online|choi\\s+tai\\s+xiu|xoc\\s+dia\\s+online|lo\\s+de\\s+online|danh\\s+lo\\s+de|ghi\\s+lo\\s+de|nha\\s+cai\\s+uy\\s+tin|no\\s+hu\\s+doi\\s+thuong|ban\\s+ca\\s+doi\\s+thuong|keo\\s+nha\\s+cai)(?=\\s|$)"
    );

    private static final Pattern UNACCENTED_SCAM_PATTERN = Pattern.compile(
            "(?:^|\\s)(cam\\s+ket\\s+loi\\s+nhuan|chuyen\\s+khoan\\s+truoc\\s+de\\s+nhan|coc\\s+tien\\s+truoc|viec\\s+nhe\\s+luong\\s+cao|ban\\s+tai\\s+khoan\\s+ngan\\s+hang|the\\s+atm\\s+khong\\s+chinh\\s+chu)(?=\\s|$)"
    );

    // 3. Khớp từ lách luật chèn dấu chấm/sao/gạch giữa các chữ cái (vd: d.i.t, d*t, đ!t, d.m.m, v.c.l)
    private static final Pattern OBFUSCATED_PROFANITY_PATTERN = Pattern.compile(
            "(?:^|\\s)(?:d[!*._-]+i[!*._-]+t|d[!*_]+t|d[!*._-]+m[!*._-]+m|v[!*._-]+c[!*._-]+l|l[!*_]+n|c[!*_]+c)(?=\\s|$)"
    );

    public Optional<PostModerationResult> check(String content, List<String> hashtags) {
        if ((content == null || content.isBlank()) && (hashtags == null || hashtags.isEmpty())) {
            return Optional.empty();
        }

        String combined = buildCombinedText(content, hashtags);

        // Pass 1: Khớp trực tiếp tiếng Việt có dấu
        String accentedNormalized = normalizeWordsKeepingAccents(combined);
        if (matches(ACCENTED_HARASSMENT_PATTERN, accentedNormalized)) {
            return Optional.of(new PostModerationResult(
                    true,
                    "HARASSMENT",
                    0.98,
                    "Phát hiện ngôn từ thô tục hoặc xúc phạm vi phạm tiêu chuẩn cộng đồng."
            ));
        }
        if (matches(ACCENTED_GAMBLING_PATTERN, accentedNormalized)) {
            return Optional.of(new PostModerationResult(
                    true,
                    "OTHER",
                    0.98,
                    "Phát hiện nội dung liên quan đến cờ bạc, cá độ hoặc trò chơi đổi thưởng trái phép."
            ));
        }

        // Pass 2: Khớp từ lách luật ký tự đặc biệt (trước khi bỏ dấu câu)
        String rawLowerSpaced = combined.toLowerCase(Locale.ROOT)
                .replace('đ', 'd');
        rawLowerSpaced = COMBINING_MARKS.matcher(Normalizer.normalize(rawLowerSpaced, Normalizer.Form.NFD))
                .replaceAll("")
                .replaceAll("\\s+", " ")
                .trim();
        if (matches(OBFUSCATED_PROFANITY_PATTERN, rawLowerSpaced)) {
            return Optional.of(new PostModerationResult(
                    true,
                    "HARASSMENT",
                    0.98,
                    "Phát hiện từ ngữ thô tục sử dụng ký tự lách luật."
            ));
        }

        // Pass 3: Khớp tiếng Việt không dấu & từ lóng
        String unaccentedNormalized = stripAccentsToWords(combined);
        if (matches(UNACCENTED_HARASSMENT_PATTERN, unaccentedNormalized)) {
            return Optional.of(new PostModerationResult(
                    true,
                    "HARASSMENT",
                    0.98,
                    "Phát hiện ngôn từ chửi thề hoặc thô tục (không dấu/viết tắt) vi phạm tiêu chuẩn cộng đồng."
            ));
        }
        if (matches(UNACCENTED_GAMBLING_PATTERN, unaccentedNormalized)) {
            return Optional.of(new PostModerationResult(
                    true,
                    "OTHER",
                    0.98,
                    "Phát hiện nội dung quảng bá cờ bạc hoặc cá độ trực tuyến."
            ));
        }
        if (matches(UNACCENTED_SCAM_PATTERN, unaccentedNormalized)) {
            return Optional.of(new PostModerationResult(
                    true,
                    "SCAM",
                    0.98,
                    "Phát hiện cụm từ có dấu hiệu lừa đảo hoặc giao dịch bất hợp pháp."
            ));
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

    private String normalizeWordsKeepingAccents(String input) {
        String lower = Normalizer.normalize(input, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        return NON_WORD_SPACES.matcher(lower).replaceAll(" ").trim();
    }

    String stripAccentsToWords(String input) {
        String lower = input.toLowerCase(Locale.ROOT).replace('đ', 'd');
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        String noAccents = COMBINING_MARKS.matcher(decomposed).replaceAll("");
        return NON_WORD_SPACES.matcher(noAccents).replaceAll(" ").trim();
    }

    private boolean matches(Pattern pattern, String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        Matcher matcher = pattern.matcher(text);
        return matcher.find();
    }
}

