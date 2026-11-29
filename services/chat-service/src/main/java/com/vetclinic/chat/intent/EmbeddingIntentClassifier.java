package com.vetclinic.chat.intent;

import com.vetclinic.chat.gemini.GeminiEmbeddingClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

// Tầng phụ A2: lấy embedding từ Gemini rồi phân loại, lỗi hoặc bỏ qua thì trả rỗng
public class EmbeddingIntentClassifier {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingIntentClassifier.class);

    private final EmbeddingIntentModel model;
    private final GeminiEmbeddingClient client;
    private final int minWords;

    // minWords là số từ tối thiểu để gọi A2
    public EmbeddingIntentClassifier(EmbeddingIntentModel model, GeminiEmbeddingClient client, int minWords) {
        this.model = model;
        this.client = client;
        this.minWords = minWords;
    }

    public EmbeddingIntentModel model() {
        return model;
    }

    public double threshold() {
        return model.threshold();
    }

    public boolean isConfident(MlIntentModel.Prediction prediction) {
        return model.isConfident(prediction);
    }

    // Kiểm tra câu có đủ điều kiện gọi A2 không
    public boolean accepts(String message) {
        String normalized = TextNormalizer.normalize(message);
        return !normalized.isEmpty() && normalized.split(" ").length >= minWords;
    }

    public Optional<MlIntentModel.Prediction> predict(String message) {
        try {
            if (!accepts(message)) {
                return Optional.empty();
            }
            // Gửi văn bản gốc như lúc huấn luyện, không gửi bản bỏ dấu
            GeminiEmbeddingClient.Result result = client.embed(message.trim());
            if (!result.hasVector()) {
                log.debug("A2 bỏ qua: {}", result.status());
                return Optional.empty();
            }
            return Optional.of(model.predict(result.values()));
        } catch (RuntimeException e) {
            log.warn("A2 lỗi khi phân loại, dùng logic cũ: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }
}
