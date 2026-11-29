package com.vetclinic.chat.intent;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

// Nhận ra khi khách chê hoặc sửa câu trả lời trước để chatbot xin lỗi và trả lời lại
public final class CorrectionDetector {

    private CorrectionDetector() {
    }

    private static Pattern p(String regex) {
        return Pattern.compile(regex);
    }

    private static final String NO = "(khong|ko|k|hong|hok|kh)";
    private static final String ME = "(minh|toi|em|tui|to|anh|chi)";

    // Các mẫu so trên chữ đã bỏ dấu và bỏ dấu câu
    private static final List<Pattern> NORMALIZED = List.of(
            // Bắt các câu kiểu "sai rồi", "nhầm rồi", "hiểu sai"
            p("\\b(sai roi|sai bet|sai het( roi)?|tra loi sai|noi sai|ban sai|bot sai)\\b"),
            p("\\b(nham roi|nham lan roi|hieu nham|hieu sai|hieu lam)\\b"),
            p("\\b(lac de|lac chu de|tra loi lac|lac mach)\\b"),
            // Bắt các câu kiểu "ý mình là", "mình hỏi là"
            p("\\by (cua )?" + ME + " (la|muon noi|muon hoi|hoi la|noi la)\\b"),
            // Bắt các câu kiểu "không phải cái đó", "không phải vậy" ở bất kỳ vị trí nào
            p("\\b" + NO + " phai (cai|dieu|cau|y|thu) (do|nay|minh|toi|em)\\b"),
            p("\\b" + NO + " phai (vay|the|nhu vay|nhu the)\\b"),
            // Bắt "không phải", "không đúng" khi đứng đầu tin và theo sau là từ đệm
            p("^" + NO + " (phai|dung)( (roi|dau|a|ak|nha|nhe|ban|ban oi|bot|ad|ma|nhe ban))*$"),
            p("^" + NO + " phai( (roi|dau|a|nha|nhe|ban|ban oi))* (y (" + ME + "|la)|cai (do|nay|kia)|"
                    + ME + " (hoi|muon hoi|muon noi|can|noi))\\b"),
            // Bắt các câu kiểu "trả lời chưa đúng", "không đúng ý"
            p("\\b(tra loi|noi) (" + NO + "|chua) dung\\b"),
            p("\\b(" + NO + "|chua) dung (y|cau hoi|dieu) (" + ME + "|can|hoi)\\b")
    );

    // Bắt "không phải" hoặc "không đúng" đứng đầu tin và theo sau là dấu câu
    private static final Pattern LEADING_NEGATION_WITH_PUNCT =
            p("^\\s*" + NO + " (phai|dung)( (roi|dau|a|nha|nhe|ban))*\\s*[,.!;:…-]");

    public static boolean isCorrection(String message) {
        String text = TextNormalizer.normalize(message);
        if (text.isEmpty()) {
            return false;
        }
        for (Pattern pattern : NORMALIZED) {
            if (pattern.matcher(text).find()) {
                return true;
            }
        }
        return LEADING_NEGATION_WITH_PUNCT.matcher(stripMarks(message)).find();
    }

    // Bỏ dấu tiếng Việt, chuyển chữ thường, giữ dấu câu
    private static String stripMarks(String input) {
        if (input == null) {
            return "";
        }
        return Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ");
    }
}
