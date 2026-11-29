package com.vetclinic.chat.exception;

// Ném ra khi chưa cấu hình GEMINI_API_KEY nên không trả lời được câu cần AI
public class ChatDisabledException extends RuntimeException {
    public ChatDisabledException() {
        super("Chatbot chưa được bật.");
    }
}
