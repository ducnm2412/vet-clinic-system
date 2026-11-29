package com.vetclinic.chat.intent;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;

// Bộ phân loại ML, trả nhãn ML khi đủ tin cậy, ngược lại trả OTHER
public class MlIntentClassifier implements IntentClassifier {

    private final MlIntentModel model;
    private final double threshold;

    // thresholdOverride null thì dùng ngưỡng trong file mô hình
    public MlIntentClassifier(MlIntentModel model, Double thresholdOverride) {
        this.model = model;
        this.threshold = thresholdOverride != null ? thresholdOverride : model.threshold();
    }

    // Nạp mô hình ML từ resource
    public static MlIntentClassifier load(Resource resource, ObjectMapper mapper, Double thresholdOverride)
            throws IOException {
        try (InputStream in = resource.getInputStream()) {
            return new MlIntentClassifier(MlIntentModel.load(in, mapper), thresholdOverride);
        }
    }

    public MlIntentModel.Prediction predict(String message) {
        return model.predict(message);
    }

    public double threshold() {
        return threshold;
    }

    public boolean isConfident(MlIntentModel.Prediction prediction) {
        return prediction.confidence() >= threshold;
    }

    @Override
    public Intent classify(String message) {
        MlIntentModel.Prediction prediction = predict(message);
        return isConfident(prediction) ? prediction.intent() : Intent.OTHER;
    }
}
