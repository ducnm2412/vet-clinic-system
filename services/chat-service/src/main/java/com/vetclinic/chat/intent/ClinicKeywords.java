package com.vetclinic.chat.intent;

import java.util.regex.Pattern;

// Từ khoá cho biết câu hỏi nói về phòng khám hoặc thú cưng, để không chặn nhầm câu đúng chủ đề
public final class ClinicKeywords {

    private static final Pattern PATTERN = Pattern.compile(
            "\\b(dich vu|san pham|dat lich|dat hen|lich kham|phong kham|thu cung|thu y|bac si|tiem phong|tam spa|sieu am|meo)\\b");

    private ClinicKeywords() {
    }

    public static boolean mentions(String message) {
        return PATTERN.matcher(TextNormalizer.normalize(message)).find();
    }
}
