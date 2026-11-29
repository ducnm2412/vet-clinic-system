package com.vetclinic.chat.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "app.chat")
public record ChatProperties(
        @DefaultValue("20") int maxHistoryMessages,
        @DefaultValue("1000") int maxMessageChars,
        @DefaultValue("4") int maxToolRounds,
        // Tổng thời gian tối đa cho một câu trả lời, quá hạn thì trả câu dự phòng
        @DefaultValue("45") int replyTimeoutSeconds,
        @DefaultValue Gemini gemini,
        @DefaultValue RateLimit rateLimit,
        @DefaultValue IntentSettings intent
) {

    // Cách nhận diện ý định: chỉ luật, chỉ ML hoặc kết hợp
    public enum IntentMode {
        RULES, ML, HYBRID
    }

    // Cấu hình bộ phân loại ý định: chế độ, file mô hình, ngưỡng tin cậy và tầng phụ A2
    public record IntentSettings(
            @DefaultValue("hybrid") IntentMode mode,
            @DefaultValue("classpath:ml/intent-model.json") String modelPath,
            Double threshold,
            @DefaultValue A2 a2
    ) {
    }

    // Cấu hình tầng phụ A2 (embedding Gemini): bật tắt, điều kiện gọi, trần ngày, timeout, cache và ngắt mạch
    public record A2(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("classpath:ml/intent-model-a2.json") String modelPath,
            @DefaultValue("0.6") double triggerBelow,
            @DefaultValue("3") int minWords,
            @DefaultValue("900") int dailyCap,
            @DefaultValue("500") int connectTimeoutMs,
            @DefaultValue("1200") int timeoutMs,
            @DefaultValue("2000") int cacheSize,
            @DefaultValue("1") int rateLimitPauseMinutes,
            @DefaultValue("3") int failureThreshold,
            @DefaultValue("60") int circuitOpenSeconds
    ) {

        // Cấu hình A2 ở trạng thái tắt, dùng cho test
        public static A2 disabled() {
            return new A2(false, "", 0.6, 3, 900, 500, 1200, 2000, 15, 3, 60);
        }

        // Cấu hình A2 mặc định giống application.yml, đang bật
        public static A2 defaults() {
            return new A2(true, "classpath:ml/intent-model-a2.json", 0.6, 3, 900, 500, 1200, 2000, 15, 3, 60);
        }
    }

    public record Gemini(
            @DefaultValue("") String apiKey,
            @DefaultValue("https://generativelanguage.googleapis.com/v1beta") String baseUrl,
            @DefaultValue("gemini-3.5-flash-lite") String model,
            @DefaultValue List<String> fallbackModels,
            // Thời gian chờ đọc tối đa của một lần gọi model
            @DefaultValue("15") int timeoutSeconds,
            // Quá số giây này chưa có kết quả thì chạy thêm model dự phòng song song
            @DefaultValue("3") int hedgeSeconds,
            // Hạn chót cho một lượt generateContent, tính cả mọi model thử
            @DefaultValue("25") int totalTimeoutSeconds
    ) {

        // Chưa có API key thì phần AI của chatbot tắt
        public boolean enabled() {
            return apiKey != null && !apiKey.isBlank();
        }

        // Danh sách model: model chính trước, rồi model dự phòng, bỏ trùng và bỏ rỗng
        public List<String> allModels() {
            List<String> models = new ArrayList<>();
            if (model != null && !model.isBlank()) {
                models.add(model.trim());
            }
            for (String fallback : fallbackModels) {
                if (fallback != null && !fallback.isBlank() && !models.contains(fallback.trim())) {
                    models.add(fallback.trim());
                }
            }
            return models;
        }
    }

    public record RateLimit(
            @DefaultValue("10") int windowMinutes,
            @DefaultValue("20") int guestPerWindow,
            @DefaultValue("60") int userPerWindow,
            @DefaultValue("3000") int dailyCap
    ) {
    }
}
