package com.vetclinic.chat.exception;

// Ném ra khi mọi model Gemini đều lỗi, timeout hoặc hết quota
public class GeminiUnavailableException extends RuntimeException {
    public GeminiUnavailableException(String message) {
        super(message);
    }
}
