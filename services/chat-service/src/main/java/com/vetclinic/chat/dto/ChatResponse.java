package com.vetclinic.chat.dto;

// Câu trả lời của chatbot, source cho biết từ câu soạn sẵn, Gemini hay câu dự phòng
public record ChatResponse(String reply, String source) {

    public static final String RULE = "rule";
    public static final String AI = "ai";
    public static final String FALLBACK = "fallback";
}
