package com.vetclinic.chat.intent;

// Giao diện nhận diện ý định của tin nhắn
public interface IntentClassifier {

    Intent classify(String message);

    // Phân loại, allowRemote bằng false thì không gọi dịch vụ ngoài
    default Intent classify(String message, boolean allowRemote) {
        return classify(message);
    }
}
